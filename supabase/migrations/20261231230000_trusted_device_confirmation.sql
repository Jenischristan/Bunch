-- Trusted-device confirmation: an untrusted device is prompted to reply YES in the
-- Bunch chat to mark itself trusted. Trusted devices can sign in repeatedly without
-- triggering security alerts; untrusted devices trigger an alert on every new sign-in.

alter table public.user_devices add column if not exists is_trusted boolean not null default false;
-- Devices already registered before this feature are known to the owner.
update public.user_devices set is_trusted = true where not is_trusted;

-- RLS: keep security alerts exclusive to pre-existing devices, and show the
-- verification prompt only to the device that needs to confirm.
drop policy if exists support_messages_select_own on public.support_messages;
create policy support_messages_select_own on public.support_messages
  for select to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') not in ('new_device_login', 'device_verification_prompt')
      or (
        coalesce(meta ->> 'kind', '') = 'new_device_login'
        and coalesce(meta ->> 'excluded_device_key', '') <> coalesce(private.current_device_key(), '')
      )
      or (
        coalesce(meta ->> 'kind', '') = 'device_verification_prompt'
        and coalesce(meta ->> 'device_key', '') = coalesce(private.current_device_key(), '')
      )
    )
  );

drop policy if exists support_messages_insert_own on public.support_messages;
create policy support_messages_insert_own on public.support_messages
  for insert to authenticated
  with check (
    user_id = (select auth.uid())
    and coalesce(meta ->> 'kind', '') not in ('new_device_login', 'device_verification_prompt', 'device_trusted')
  );

drop policy if exists support_messages_delete_own on public.support_messages;
create policy support_messages_delete_own on public.support_messages
  for delete to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') not in ('new_device_login', 'device_verification_prompt')
      or (
        coalesce(meta ->> 'kind', '') = 'new_device_login'
        and coalesce(meta ->> 'excluded_device_key', '') <> coalesce(private.current_device_key(), '')
      )
      or (
        coalesce(meta ->> 'kind', '') = 'device_verification_prompt'
        and coalesce(meta ->> 'device_key', '') = coalesce(private.current_device_key(), '')
      )
    )
  );

-- Replying YES in the Bunch support chat trusts the device that sent it.
create or replace function public.trust_device_from_support_yes()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_key text := private.current_device_key();
begin
  if new.thread <> 'support'
     or upper(btrim(new.body)) <> 'YES'
     or v_key is null
     or coalesce(new.meta ->> 'kind', '') <> '' then
    return new;
  end if;

  update public.user_devices
     set is_trusted = true
   where user_id = new.user_id
     and device_key = v_key;

  if found then
    delete from public.support_messages
     where user_id = new.user_id
       and meta ->> 'kind' = 'device_verification_prompt'
       and meta ->> 'device_key' = v_key;

    insert into public.support_messages (user_id, thread, body, meta)
    values (
      new.user_id,
      'support',
      'This device was confirmed as trusted.',
      jsonb_build_object('kind', 'device_trusted', 'device_key', v_key)
    );
  end if;
  return new;
end;
$$;

drop trigger if exists support_messages_trust_device_from_yes on public.support_messages;
create trigger support_messages_trust_device_from_yes
  after insert on public.support_messages
  for each row execute function public.trust_device_from_support_yes();

-- Recreate register_device: alert on every fresh sign-in from an untrusted device;
-- trusted devices never trigger alerts.
drop function if exists public.register_device(text, text, text, text);

create or replace function public.register_device(
  p_device_key text, p_name text, p_subtitle text, p_fcm_token text default null
)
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
  v_token text := nullif(left(trim(coalesce(p_fcm_token, '')), 512), '');
  v_count int;
  v_existed boolean;
  v_session_existed boolean;
  v_trusted boolean;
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
  select exists (
    select 1 from public.user_devices where user_id = v_me and session_id = v_session
  ) into v_session_existed;

  insert into public.user_devices (user_id, device_key, name, subtitle, last_seen, session_id, fcm_token)
  values (v_me, v_key, v_name, v_subtitle, now(), v_session, v_token)
  on conflict (user_id, device_key) do update
    set name = excluded.name,
        subtitle = excluded.subtitle,
        last_seen = now(),
        session_id = coalesce(excluded.session_id, public.user_devices.session_id),
        fcm_token = coalesce(excluded.fcm_token, public.user_devices.fcm_token);

  select is_trusted into v_trusted
    from public.user_devices
   where user_id = v_me and device_key = v_key;

  if v_count > 0
     and not coalesce(v_trusted, false)
     and (case when v_session is not null then not v_session_existed else not v_existed end)
     and not exists (
       select 1 from public.support_messages s
       where s.user_id = v_me
         and s.thread = 'support'
         and s.meta ->> 'kind' = 'new_device_login'
         and coalesce(s.meta ->> 'session_id', s.meta ->> 'device_key') = coalesce(v_session::text, v_key)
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
        'session_id', v_session::text,
        'device_name', v_name,
        'device_subtitle', v_subtitle,
        'excluded_device_key', v_key
      )
    );

    insert into public.support_messages (user_id, thread, body, meta)
    values (
      v_me,
      'support',
      'New sign-in detected on ' || v_name ||
      '. If this was you, reply YES in this Bunch chat to trust this device. Otherwise change your password and remove it from Manage devices.',
      jsonb_build_object(
        'kind', 'device_verification_prompt',
        'device_key', v_key,
        'session_id', v_session::text
      )
    );
  end if;
end;
$$;

revoke all on function public.register_device(text, text, text, text) from public, anon;
grant execute on function public.register_device(text, text, text, text) to authenticated;
