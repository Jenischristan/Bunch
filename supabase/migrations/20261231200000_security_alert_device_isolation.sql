-- Isolate "new device login" security alerts from the device that triggered them.
-- register_device records the triggering device key as meta.excluded_device_key;
-- RLS hides and protects that alert from that device's auth session (including
-- Supabase Realtime INSERT events), while all pre-existing devices still receive it.

create or replace function private.current_device_key()
returns text
language sql
stable
security definer
set search_path = ''
as $$
  select d.device_key
  from public.user_devices d
  where d.user_id = auth.uid()
    and d.session_id = private.current_session_id()
  order by d.last_seen desc
  limit 1;
$$;

revoke all on function private.current_device_key() from public, anon;
grant execute on function private.current_device_key() to authenticated;

-- Recreate register_device so the security alert excludes the newly registered device.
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

  insert into public.user_devices (user_id, device_key, name, subtitle, last_seen, session_id, fcm_token)
  values (v_me, v_key, v_name, v_subtitle, now(), v_session, v_token)
  on conflict (user_id, device_key) do update
    set name = excluded.name,
        subtitle = excluded.subtitle,
        last_seen = now(),
        session_id = coalesce(excluded.session_id, public.user_devices.session_id),
        fcm_token = coalesce(excluded.fcm_token, public.user_devices.fcm_token);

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
        'device_subtitle', v_subtitle,
        'excluded_device_key', v_key
      )
    );
  end if;
end;
$$;

revoke all on function public.register_device(text, text, text, text) from public, anon;
grant execute on function public.register_device(text, text, text, text) to authenticated;

-- Protect existing alerts from the device that triggered them too.
update public.support_messages
   set meta = meta || jsonb_build_object('excluded_device_key', meta ->> 'device_key')
 where meta ->> 'kind' = 'new_device_login'
   and meta ? 'device_key'
   and not (meta ? 'excluded_device_key');

-- A security alert is only visible/deletable to sessions of pre-existing devices;
-- clients may not forge security alerts themselves.
drop policy if exists support_messages_select_own on public.support_messages;
create policy support_messages_select_own on public.support_messages
  for select to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') <> 'new_device_login'
      or coalesce(meta ->> 'excluded_device_key', '') <> coalesce(private.current_device_key(), '')
    )
  );

drop policy if exists support_messages_insert_own on public.support_messages;
create policy support_messages_insert_own on public.support_messages
  for insert to authenticated
  with check (
    user_id = (select auth.uid())
    and coalesce(meta ->> 'kind', '') <> 'new_device_login'
    and coalesce(meta ->> 'excluded_device_key', '') = ''
  );

drop policy if exists support_messages_delete_own on public.support_messages;
create policy support_messages_delete_own on public.support_messages
  for delete to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') <> 'new_device_login'
      or coalesce(meta ->> 'excluded_device_key', '') <> coalesce(private.current_device_key(), '')
    )
  );
