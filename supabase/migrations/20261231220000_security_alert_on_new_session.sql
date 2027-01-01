-- Treat a fresh auth session as a new sign-in even when the device key is already
-- known (e.g. sign out and sign back in on the same phone). The alert is still
-- excluded from the device that triggered it and delivered to pre-existing devices.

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

  if v_count > 0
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
  end if;
end;
$$;

revoke all on function public.register_device(text, text, text, text) from public, anon;
grant execute on function public.register_device(text, text, text, text) to authenticated;
