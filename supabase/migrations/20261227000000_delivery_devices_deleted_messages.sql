-- Per-recipient message deletion, delivery receipts, per-device identity,
-- self-chats, sign-out presence cleanup and new-device login warnings.

-- ---------------------------------------------------------------------------
-- 1. Allow a direct chat with yourself (saved messages / notes to self).
-- ---------------------------------------------------------------------------

create or replace function public.get_or_create_direct_chat(p_other_user_id uuid, p_id uuid default null)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_key text;
  v_id uuid;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if not exists (select 1 from public.profiles p where p.id = p_other_user_id) then
    raise exception 'Profile not found';
  end if;
  if p_other_user_id = v_me then
    v_key := 'self:' || v_me::text;
  else
    v_key := least(v_me::text, p_other_user_id::text) || ':' || greatest(v_me::text, p_other_user_id::text);
  end if;

  select c.id into v_id from public.chats c where c.direct_key = v_key and c.kind = 'direct';
  if v_id is null then
    insert into public.chats (id, kind, name, direct_key, created_by)
    values (
      coalesce(p_id, gen_random_uuid()),
      'direct',
      case when p_other_user_id = v_me then (select p.full_name from public.profiles p where p.id = v_me) else null end,
      v_key,
      v_me
    )
    on conflict (direct_key) do update set direct_key = excluded.direct_key
    returning id into v_id;
  end if;

  insert into public.chat_members (chat_id, user_id, role, is_hidden)
  values (v_id, v_me, 'admin', false)
  on conflict (chat_id, user_id) do update set is_hidden = false;

  if p_other_user_id <> v_me then
    insert into public.chat_members (chat_id, user_id, role, is_hidden)
    values (v_id, p_other_user_id, 'member', false)
    on conflict (chat_id, user_id) do update set is_hidden = false;
  end if;
  return v_id;
end;
$$;

-- ---------------------------------------------------------------------------
-- 2. "Delete for me": per-recipient message tombstones. Other members keep the
--    message (and its pinned flag) untouched.
-- ---------------------------------------------------------------------------

create table if not exists public.deleted_messages (
  user_id uuid not null references public.profiles (id) on delete cascade,
  message_id uuid not null references public.messages (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, message_id)
);

create index if not exists deleted_messages_user_idx on public.deleted_messages (user_id);

alter table public.deleted_messages enable row level security;
revoke all on table public.deleted_messages from anon, authenticated;
grant select, insert, update, delete on table public.deleted_messages to authenticated;

drop policy if exists deleted_messages_select_own on public.deleted_messages;
create policy deleted_messages_select_own on public.deleted_messages
  for select to authenticated
  using (user_id = (select auth.uid()) and (select private.can_access_message(message_id)));

drop policy if exists deleted_messages_insert_own on public.deleted_messages;
create policy deleted_messages_insert_own on public.deleted_messages
  for insert to authenticated
  with check (user_id = (select auth.uid()) and (select private.can_access_message(message_id)));

drop policy if exists deleted_messages_delete_own on public.deleted_messages;
create policy deleted_messages_delete_own on public.deleted_messages
  for delete to authenticated
  using (user_id = (select auth.uid()));

-- ---------------------------------------------------------------------------
-- 3. Per-install device identity and new-login warnings in the Bunch chat.
-- ---------------------------------------------------------------------------

-- Old accounts bootstrapped a shared "this_phone" key for every user; the app
-- now registers a stable per-install UUID with the real device model.
delete from public.user_devices where device_key = 'this_phone';

create or replace function public.register_device(p_device_key text, p_name text, p_subtitle text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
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

  insert into public.user_devices (user_id, device_key, name, subtitle, last_seen)
  values (v_me, v_key, v_name, v_subtitle, now())
  on conflict (user_id, device_key) do update
    set name = excluded.name,
        subtitle = excluded.subtitle,
        last_seen = now();

  -- Any brand-new device on an account that already has a device triggers a
  -- warning in the user's Bunch support conversation.
  if not v_existed and v_count > 0 then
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

revoke all on function public.register_device(text, text, text) from public, anon, authenticated;
grant execute on function public.register_device(text, text, text) to authenticated;

-- Stop inserting a hardcoded device for every new account; client registers its
-- own unique key on sign-in via register_device.
create or replace function private.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_meta jsonb := coalesce(new.raw_user_meta_data, '{}'::jsonb);
  v_first text := coalesce(v_meta ->> 'first_name', '');
  v_last text := coalesce(v_meta ->> 'last_name', '');
  v_full text := coalesce(
    nullif(v_meta ->> 'full_name', ''),
    nullif(trim(v_first || ' ' || v_last), ''),
    'User'
  );
  v_base_username text := lower(coalesce(nullif(v_meta ->> 'username', ''), 'user_' || substr(replace(new.id::text, '-', ''), 1, 8)));
  v_username text;
  v_phone text := coalesce(
    nullif(v_meta ->> 'phone', ''),
    case when new.phone is not null then '+' || new.phone else null end
  );
  v_dob date;
  v_recovery_salt text := nullif(v_meta ->> 'recovery_salt', '');
  v_recovery_hash text := nullif(v_meta ->> 'recovery_hash', '');
begin
  if v_base_username !~ '^[a-z0-9_]{3,20}$' then
    v_base_username := 'user_' || substr(replace(new.id::text, '-', ''), 1, 12);
  end if;
  v_username := v_base_username;
  if exists (select 1 from public.profiles p where p.username = v_username) then
    v_username := substr(v_base_username, 1, 14) || '_' || substr(replace(new.id::text, '-', ''), 1, 4);
  end if;
  begin
    v_dob := (v_meta ->> 'dob')::date;
  exception when others then
    v_dob := null;
  end;

  insert into public.profiles (id, phone, first_name, last_name, full_name, username, dob, bio, avatar_url)
  values (
    new.id,
    v_phone,
    v_first,
    v_last,
    v_full,
    v_username,
    v_dob,
    coalesce(v_meta ->> 'bio', ''),
    nullif(v_meta ->> 'avatar_url', '')
  );

  insert into public.user_settings (user_id) values (new.id);

  if v_recovery_salt is not null and v_recovery_hash is not null then
    insert into private.recovery_codes (user_id, salt, code_hash)
    values (new.id, v_recovery_salt, v_recovery_hash);
  end if;

  return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- 4. Presence + delivery receipts + guaranteed offline on session removal.
-- ---------------------------------------------------------------------------

-- Replace the old one-argument signature to avoid PostgREST RPC overload ambiguity.
drop function if exists public.update_presence(boolean);

create or replace function public.update_presence(p_online boolean, p_device_key text default null)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_receipts boolean;
  v_key text := nullif(trim(coalesce(p_device_key, '')), '');
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  insert into public.user_presence (user_id, is_online, last_seen)
  values (v_me, coalesce(p_online, false), now())
  on conflict (user_id) do update
    set is_online = coalesce(p_online, false), last_seen = now();

  if coalesce(p_online, false) then
    if v_key is not null then
      update public.user_devices set last_seen = now() where user_id = v_me and device_key = v_key;
    else
      update public.user_devices set last_seen = now() where user_id = v_me;
    end if;

    -- Receipts: when the recipient opens the app, messages that reached the
    -- server become delivered (double grey tick) even before the chat is opened.
    select coalesce(receipts, true) into v_receipts
    from public.user_settings where user_id = v_me;
    if coalesce(v_receipts, true) then
      update public.messages m
      set status = 'delivered'
      where m.sender_id is distinct from v_me
        and m.status = 'sent'
        and exists (
          select 1 from public.chat_members cm
          where cm.chat_id = m.chat_id and cm.user_id = v_me
        );
    end if;
  end if;
end;
$$;

create or replace function public.mark_chat_delivered(p_chat_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_receipts boolean;
begin
  if v_me is null or not private.is_chat_member(p_chat_id) then
    return;
  end if;
  select coalesce(receipts, true) into v_receipts
  from public.user_settings where user_id = v_me;
  if not coalesce(v_receipts, true) then
    return;
  end if;
  update public.messages m
  set status = 'delivered'
  where m.chat_id = p_chat_id
    and m.sender_id is distinct from v_me
    and m.status = 'sent';
end;
$$;

create or replace function private.handle_session_removed()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if not exists (select 1 from auth.sessions where user_id = old.user_id) then
    update public.user_presence
    set is_online = false, last_seen = now()
    where user_id = old.user_id;
  end if;
  return old;
end;
$$;

drop trigger if exists auth_sessions_clear_presence on auth.sessions;
create trigger auth_sessions_clear_presence
  after delete on auth.sessions
  for each row execute function private.handle_session_removed();

revoke all on function public.get_or_create_direct_chat(uuid, uuid) from public, anon, authenticated;
grant execute on function public.get_or_create_direct_chat(uuid, uuid) to authenticated;

revoke all on function public.update_presence(boolean, text) from public, anon, authenticated;
grant execute on function public.update_presence(boolean, text) to authenticated;

revoke all on function public.mark_chat_delivered(uuid) from public, anon, authenticated;
grant execute on function public.mark_chat_delivered(uuid) to authenticated;

revoke all on function private.handle_new_user() from public, anon, authenticated;
revoke all on function private.handle_session_removed() from public, anon, authenticated;
