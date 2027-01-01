-- Deliver new-device security alerts as push notifications to the account's
-- pre-existing devices only (never to the device that triggered the alert).
-- Security alerts live in public.support_messages; the existing message outbox
-- is extended to support support_message_id rows and reuses push_jobs_dispatch.

alter table public.push_notification_jobs
  alter column message_id drop not null,
  alter column chat_id drop not null,
  add column if not exists support_message_id uuid references public.support_messages (id) on delete cascade;

do $$
begin
  if not exists (select 1 from pg_constraint where conname = 'push_notification_jobs_target_check') then
    alter table public.push_notification_jobs
      add constraint push_notification_jobs_target_check
      check ((message_id is not null) <> (support_message_id is not null));
  end if;
end $$;

create unique index if not exists push_notification_jobs_support_unique
  on public.push_notification_jobs (support_message_id, device_key)
  where support_message_id is not null;

create or replace function public.queue_security_alert_push_notifications()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if coalesce(new.meta ->> 'kind', '') <> 'new_device_login' then
    return new;
  end if;

  insert into public.push_notification_jobs (
    support_message_id, user_id, device_key, fcm_token,
    title, body, sender_name, is_group, is_support
  )
  select
    new.id,
    new.user_id,
    d.device_key,
    d.fcm_token,
    'Bunch',
    left(new.body, 240),
    'Bunch',
    false,
    true
  from public.user_devices d
  where d.user_id = new.user_id
    and d.fcm_token is not null
    and d.fcm_token <> ''
    and d.device_key <> coalesce(new.meta ->> 'excluded_device_key', '');

  return new;
end;
$$;

drop trigger if exists support_messages_queue_security_alert_push on public.support_messages;
create trigger support_messages_queue_security_alert_push
  after insert on public.support_messages
  for each row execute function public.queue_security_alert_push_notifications();
