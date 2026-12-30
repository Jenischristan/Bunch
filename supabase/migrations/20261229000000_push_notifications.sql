-- Android push notifications: per-device FCM tokens and a mute-aware notification outbox.
-- The outbox is populated on message insert after checking each recipient's per-chat/per-group
-- mute flag, global notification setting, blocks and device token. An Edge Function drains it
-- through FCM HTTP v1; no client can read another user's tokens or jobs.

alter table public.user_devices add column if not exists fcm_token text;
create index if not exists user_devices_fcm_token_idx
  on public.user_devices (fcm_token) where fcm_token is not null;

-- Keep the 3-argument call used by existing clients working, with an optional token.
-- Drop the old 3-arg overload so PostgREST has a single unambiguous RPC signature.
drop function if exists public.register_device(text, text, text);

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
        'device_subtitle', v_subtitle
      )
    );
  end if;
end;
$$;

-- Called by FirebaseMessagingService.onNewToken to keep the device's token current.
create or replace function public.update_push_token(p_device_key text, p_fcm_token text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_key text := trim(coalesce(p_device_key, ''));
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if length(v_key) < 6 or length(v_key) > 128 then
    raise exception 'Invalid device key';
  end if;
  update public.user_devices
     set fcm_token = nullif(left(trim(coalesce(p_fcm_token, '')), 512), '')
   where user_id = v_me and device_key = v_key;
end;
$$;
revoke all on function public.update_push_token(text, text) from public, anon, authenticated;
grant execute on function public.update_push_token(text, text) to authenticated;

-- One pending push per recipient device per message.
create table if not exists public.push_notification_jobs (
  id uuid primary key default gen_random_uuid(),
  message_id uuid not null references public.messages (id) on delete cascade,
  chat_id uuid not null references public.chats (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  device_key text not null,
  fcm_token text not null,
  title text not null,
  body text not null,
  sender_name text not null default '',
  is_group boolean not null default false,
  is_support boolean not null default false,
  status text not null default 'pending' check (status in ('pending', 'sent', 'failed')),
  attempts int not null default 0,
  last_error text,
  created_at timestamptz not null default now(),
  sent_at timestamptz,
  unique (message_id, device_key)
);
create index if not exists push_notification_jobs_pending_idx
  on public.push_notification_jobs (created_at) where status = 'pending';
alter table public.push_notification_jobs enable row level security;
revoke all on table public.push_notification_jobs from anon, authenticated;
grant select, update on table public.push_notification_jobs to service_role;

-- Single source of truth for delivery eligibility: respects per-chat/per-group mute,
-- global notification switch, hidden/cleared chats, blocks and sender exclusion.
create or replace function public.push_recipients_for_message(p_message_id uuid)
returns table (
  message_id uuid,
  chat_id uuid,
  user_id uuid,
  device_key text,
  fcm_token text,
  title text,
  body text,
  sender_name text,
  is_group boolean,
  is_support boolean
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    m.id,
    c.id,
    cm.user_id,
    d.device_key,
    d.fcm_token,
    case
      when c.kind = 'support' then 'Bunch'
      when c.kind = 'group' then coalesce(nullif(c.name, ''), 'Group chat')
      else coalesce(nullif(sp.full_name, ''), 'New message')
    end as title,
    left(
      case
        when c.kind = 'group' and coalesce(sp.full_name, '') <> '' then
          sp.full_name || ': ' || coalesce(nullif(m.body, ''), 'Sent an attachment')
        else coalesce(nullif(m.body, ''), 'Sent an attachment')
      end,
      240
    ) as body,
    coalesce(sp.full_name, '') as sender_name,
    c.kind = 'group' as is_group,
    c.kind = 'support' as is_support
  from public.messages m
  join public.chats c on c.id = m.chat_id
  join public.chat_members cm
    on cm.chat_id = m.chat_id
   and cm.user_id <> coalesce(m.sender_id, '00000000-0000-0000-0000-000000000000'::uuid)
   and not coalesce(cm.is_muted, false)
   and not coalesce(cm.is_hidden, false)
   and (cm.cleared_at is null or cm.cleared_at < m.created_at)
  join public.user_settings us
    on us.user_id = cm.user_id
   and coalesce(us.notifications, true)
  join public.user_devices d
    on d.user_id = cm.user_id
   and d.fcm_token is not null
   and d.fcm_token <> ''
  left join public.profiles sp on sp.id = m.sender_id
  where m.id = p_message_id
    and not exists (
      select 1 from public.user_blocks b
       where b.owner_id = cm.user_id
         and (
           b.profile_id = m.sender_id
           or (m.sender_id is null and lower(b.name) = lower(coalesce(sp.full_name, '')))
         )
    );
$$;
revoke all on function public.push_recipients_for_message(uuid) from public, anon, authenticated;
grant execute on function public.push_recipients_for_message(uuid) to service_role;

create or replace function public.queue_push_notifications()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.push_notification_jobs
    (message_id, chat_id, user_id, device_key, fcm_token, title, body, sender_name, is_group, is_support)
  select
    r.message_id, r.chat_id, r.user_id, r.device_key, r.fcm_token,
    r.title, r.body, r.sender_name, r.is_group, r.is_support
  from public.push_recipients_for_message(new.id) r
  on conflict (message_id, device_key) do nothing;
  return new;
end;
$$;

drop trigger if exists messages_queue_push_notifications on public.messages;
create trigger messages_queue_push_notifications
  after insert on public.messages
  for each row execute function public.queue_push_notifications();

-- Automatically ask the send-push Edge Function to drain newly queued jobs via pg_net.
-- Local Supabase reaches Kong on http://kong:8000; on Supabase Cloud set
-- app.settings.functions_url (and app.settings.service_role_key if JWT verification is on).
create or replace function public.dispatch_push_notifications()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_url text := coalesce(
    nullif(current_setting('app.settings.functions_url', true), ''),
    'http://kong:8000/functions/v1/send-push'
  );
  v_key text := nullif(current_setting('app.settings.service_role_key', true), '');
begin
  perform net.http_post(
    url => v_url,
    headers => jsonb_build_object('Content-Type', 'application/json') ||
      case when v_key is not null then jsonb_build_object('Authorization', 'Bearer ' || v_key) else '{}'::jsonb end,
    body => jsonb_build_object('source', 'push_notification_jobs'),
    timeout_milliseconds => 10000
  );
  return new;
end;
$$;

drop trigger if exists push_jobs_dispatch on public.push_notification_jobs;
create trigger push_jobs_dispatch
  after insert on public.push_notification_jobs
  for each statement execute function public.dispatch_push_notifications();
