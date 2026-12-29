-- Fix delivery/read ticks, self-chat ticks, real device removal (session revocation),
-- duplicate sign-in alerts, and recovery-code/profile-photo onboarding interactions.

-- ---------------------------------------------------------------------------
-- 1. Track the auth session that owns each device so "Remove this device"
--    actually signs that device out.
-- ---------------------------------------------------------------------------

alter table public.user_devices add column if not exists session_id uuid;

create or replace function private.current_session_id()
returns uuid
language sql
stable
security definer
set search_path = ''
as $$
  select (nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'session_id')::uuid;
$$;

create or replace function public.register_device(p_device_key text, p_name text, p_subtitle text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_session uuid := private.current_session_id();
  v_key text := trim(coalesce(p_device_key, ''));
  v_name text := left(coalesce(nullif(trim(p_name), ''), 'Android device'), 60);
  v_subtitle text := left(coalesce(trim(p_subtitle), ''), 120);
  v_count int;
  v_existed boolean;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if length(v_key) < 6 or length(v_key) > 128 then
    raise exception 'Invalid device key';
  end if;

  select count(*) into v_count from public.user_devices where user_id = v_me;
  select exists (
    select 1 from public.user_devices where user_id = v_me and device_key = v_key
  ) into v_existed;

  insert into public.user_devices (user_id, device_key, name, subtitle, last_seen, session_id)
  values (v_me, v_key, v_name, v_subtitle, now(), v_session)
  on conflict (user_id, device_key) do update
    set name = excluded.name,
        subtitle = excluded.subtitle,
        last_seen = now(),
        session_id = coalesce(excluded.session_id, public.user_devices.session_id);

  -- Warn only for a genuinely new device on an account that already had one,
  -- and never repeat the same warning inside a short window.
  if not v_existed and v_count > 0
     and not exists (
       select 1 from public.support_messages s
       where s.user_id = v_me
         and s.thread = 'support'
         and s.meta ->> 'kind' = 'new_device_login'
         and s.meta ->> 'device_key' = v_key
         and s.created_at > now() - interval '10 minutes'
     ) then
    insert into public.support_messages (user_id, thread, body, meta)
    values (
      v_me,
      'support',
      'New sign-in detected on ' || v_name ||
      case when v_subtitle <> '' then ' (' || v_subtitle || ')' else '' end ||
      '. If this wasn’t you, change your password and remove the device from Manage devices.',
      jsonb_build_object(
        'kind', 'new_device_login',
        'device_key', v_key,
        'device_name', v_name,
        'device_subtitle', v_subtitle
      )
    );
  end if;
end;
$$;

-- Removing a device revokes that device's GoTrue session; otherwise the app on
-- the removed device would simply re-register itself on its next heartbeat.
create or replace function public.delete_device(p_device_key text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_current uuid := private.current_session_id();
  v_target uuid;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  select session_id into v_target
  from public.user_devices
  where user_id = v_me and device_key = p_device_key;
  if not found then
    return;
  end if;

  delete from public.user_devices
  where user_id = v_me and device_key = p_device_key;

  if v_target is not null then
    delete from auth.sessions where user_id = v_me and id = v_target;
  else
    -- Legacy rows without a session id: revoke every other session for safety.
    delete from auth.sessions
    where user_id = v_me
      and id is distinct from v_current;
  end if;
end;
$$;

revoke all on function public.register_device(text, text, text) from public, anon, authenticated;
grant execute on function public.register_device(text, text, text) to authenticated;
revoke all on function public.delete_device(text) from public, anon, authenticated;
grant execute on function public.delete_device(text) to authenticated;
revoke all on function private.current_session_id() from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- 2. Self-chat notes are immediately "read" (double blue tick) by their author.
-- ---------------------------------------------------------------------------

create or replace function private.mark_self_chat_read()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if new.sender_id is not null
     and exists (
       select 1 from public.chats c
       where c.id = new.chat_id
         and c.kind = 'direct'
         and c.direct_key = 'self:' || new.sender_id::text
     ) then
    update public.messages set status = 'read' where id = new.id;
  end if;
  return new;
end;
$$;

drop trigger if exists messages_mark_self_chat_read on public.messages;
create trigger messages_mark_self_chat_read
  after insert on public.messages
  for each row execute function private.mark_self_chat_read();

revoke all on function private.mark_self_chat_read() from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- 3. Symmetric online / last-seen visibility between two people in a chat,
--    even if only one of them saved the other as a contact.
-- ---------------------------------------------------------------------------

create or replace function private.can_view_profile_field(p_owner uuid, p_setting text)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_privacy text;
  v_me uuid := (select auth.uid());
begin
  if p_owner = v_me then
    return true;
  end if;

  select case p_setting
      when 'photo' then coalesce(s.photo_privacy, 'My contacts')
      when 'online' then coalesce(s.online_privacy, 'Everyone')
      when 'seen' then coalesce(s.seen_privacy, 'My contacts')
      when 'about' then coalesce(s.about_privacy, 'Everyone')
      else 'Everyone'
    end
  into v_privacy
  from public.user_settings s
  where s.user_id = p_owner;

  if v_privacy is null then
    v_privacy := case
      when p_setting = 'photo' then 'My contacts'
      when p_setting = 'seen' then 'My contacts'
      else 'Everyone'
    end;
  end if;
  if v_privacy = 'Nobody' then
    return false;
  end if;
  if v_privacy = 'Everyone' then
    return true;
  end if;
  -- 'My contacts': linked contacts, and for online/seen also shared chat
  -- members so presence in an active conversation is symmetric.
  return exists (
    select 1 from public.contacts c
    where c.owner_id = v_me and c.contact_id = p_owner
  ) or (
    p_setting in ('online', 'seen')
    and exists (
      select 1
      from public.chat_members mine
      join public.chat_members theirs on theirs.chat_id = mine.chat_id
      where mine.user_id = v_me and theirs.user_id = p_owner
    )
  );
end;
$$;

revoke all on function private.can_view_profile_field(uuid, text) from public, anon, authenticated;
grant execute on function private.can_view_profile_field(uuid, text) to authenticated;
