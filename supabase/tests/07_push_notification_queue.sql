-- Push notification outbox: who gets a job, who does not, and how jobs are claimed.
--
-- Messages inserted through the app trigger queue_push_notifications(), which fans a
-- job out to every other member's push-enabled device. Mute, hidden chats, the global
-- switch, blocks and system messages must all suppress it.

begin;
create extension if not exists pgtap with schema extensions;

select plan(27);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a7000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000070001', now(), '{"username":"push_alice","full_name":"Alice Push","first_name":"Alice","last_name":"Push"}'::jsonb, now(), now()),
  ('a7000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000070002', now(), '{"username":"push_bob","full_name":"Bob Push","first_name":"Bob","last_name":"Push"}'::jsonb, now(), now()),
  ('a7000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000070003', now(), '{"username":"push_carol","full_name":"Carol Push","first_name":"Carol","last_name":"Push"}'::jsonb, now(), now());

-- Each account registers one push-capable device; the sign-up "This phone" device has
-- no token, and the newly registered device is excluded from its own sign-in alert.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a7000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.register_device('alice-device-111111', 'Alice Phone', 'Android app', 'fcm-alice');
select public.get_or_create_direct_chat('a7000000-0000-4000-8000-000000000002', 'f7000000-0000-4000-8000-000000000001');
select public.create_group_chat('f7000000-0000-4000-8000-000000000002', 'Hikers',
  array['a7000000-0000-4000-8000-000000000002', 'a7000000-0000-4000-8000-000000000003']::uuid[]);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a7000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.register_device('bob-device-222222', 'Bob Phone', 'Android app', 'fcm-bob');
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a7000000-0000-4000-8000-000000000003","role":"authenticated"}';
select public.register_device('carol-device-333333', 'Carol Phone', 'Android app', 'fcm-carol');
reset role;

-- Start from an empty outbox: the local database may still hold jobs from manual use.
delete from public.push_notification_jobs;

select is(
  (select count(*) from public.push_notification_jobs),
  0::bigint, 'Registering devices and creating chats queues no push jobs'
);

-- ---------------------------------------------------------------------------
-- Direct and group fan-out
-- ---------------------------------------------------------------------------
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000001', 'f7000000-0000-4000-8000-000000000001',
        'a7000000-0000-4000-8000-000000000001', 'Hello Bob', 'sent');

select is(
  (select count(*) from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  1::bigint, 'A direct message queues one job for the recipient device'
);
select is(
  (select user_id from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  'a7000000-0000-4000-8000-000000000002'::uuid, 'The job targets the other member'
);
select is(
  (select title from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  'Alice Push', 'A direct push is titled with the sender name'
);
select is(
  (select body from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  'Hello Bob', 'A direct push carries the message text'
);
select is(
  (select device_key from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  'bob-device-222222', 'The job carries the recipient device key'
);
select is(
  (select fcm_token from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000001'),
  'fcm-bob', 'The job carries the recipient push token'
);
select is(
  (select count(*) from public.push_notification_jobs where user_id = 'a7000000-0000-4000-8000-000000000001'),
  0::bigint, 'The sender never gets a push for their own message'
);

insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000002', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Group hello', 'sent');

select is(
  (select count(*) from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000002'),
  2::bigint, 'A group message fans out to every other member device'
);
select is(
  (select title from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000002' limit 1),
  'Hikers', 'A group push is titled with the group name'
);
select is(
  (select body from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000002' limit 1),
  'Alice Push: Group hello', 'A group push prefixes the sender name'
);
select is(
  (select is_group from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000002' limit 1),
  true, 'Group pushes are flagged as group pushes'
);

-- ---------------------------------------------------------------------------
-- System messages never push
-- ---------------------------------------------------------------------------
insert into public.messages (id, chat_id, sender_id, body, kind, status)
values ('b7000000-0000-4000-8000-000000000003', 'f7000000-0000-4000-8000-000000000002',
        null, 'Alice Push renamed the group', 'system', 'delivered');

select is(
  (select count(*) from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000003'),
  0::bigint, 'System messages queue no push jobs'
);

-- ---------------------------------------------------------------------------
-- Mute, hidden chats and the global switch suppress pushes
-- ---------------------------------------------------------------------------
update public.chat_members set is_muted = true
where chat_id = 'f7000000-0000-4000-8000-000000000002' and user_id = 'a7000000-0000-4000-8000-000000000002';
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000004', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Muted group message', 'sent');

select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000004'
       and user_id = 'a7000000-0000-4000-8000-000000000002'),
  0::bigint, 'A muted chat produces no push for that member'
);
select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000004'
       and user_id = 'a7000000-0000-4000-8000-000000000003'),
  1::bigint, 'Muting is per member: the unmuted member still gets pushed'
);

update public.chat_members set is_muted = false
where chat_id = 'f7000000-0000-4000-8000-000000000002' and user_id = 'a7000000-0000-4000-8000-000000000002';
update public.chat_members set is_hidden = true
where chat_id = 'f7000000-0000-4000-8000-000000000002' and user_id = 'a7000000-0000-4000-8000-000000000003';
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000005', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Hidden group message', 'sent');

select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000005'
       and user_id = 'a7000000-0000-4000-8000-000000000003'),
  0::bigint, 'A hidden chat produces no push for that member'
);

update public.chat_members set is_hidden = false
where chat_id = 'f7000000-0000-4000-8000-000000000002' and user_id = 'a7000000-0000-4000-8000-000000000003';
update public.user_settings set notifications = false
where user_id = 'a7000000-0000-4000-8000-000000000003';
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000006', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Notifications off', 'sent');

select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000006'
       and user_id = 'a7000000-0000-4000-8000-000000000003'),
  0::bigint, 'Turning notifications off suppresses pushes for that member'
);
select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000006'
       and user_id = 'a7000000-0000-4000-8000-000000000002'),
  1::bigint, 'The other member still gets pushed'
);

update public.user_settings set notifications = true
where user_id = 'a7000000-0000-4000-8000-000000000003';

-- ---------------------------------------------------------------------------
-- Blocking suppresses pushes and cancels jobs already queued
-- ---------------------------------------------------------------------------
insert into public.user_blocks (owner_id, name, profile_id)
values ('a7000000-0000-4000-8000-000000000002', 'Alice Push', 'a7000000-0000-4000-8000-000000000001');
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000007', 'f7000000-0000-4000-8000-000000000001',
        'a7000000-0000-4000-8000-000000000001', 'Blocked sender', 'sent');

select is(
  (select count(*) from public.push_notification_jobs where message_id = 'b7000000-0000-4000-8000-000000000007'),
  0::bigint, 'A blocked sender does not queue pushes for the blocker'
);

-- A job queued before the block is cancelled when the block is inserted.
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000008', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Before the block', 'sent');
delete from public.user_blocks where owner_id = 'a7000000-0000-4000-8000-000000000002';
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000009', 'f7000000-0000-4000-8000-000000000001',
        'a7000000-0000-4000-8000-000000000001', 'Queued before block', 'sent');

select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000009'
       and user_id = 'a7000000-0000-4000-8000-000000000002'
       and status = 'pending'),
  1::bigint, 'Without a block the direct push is queued'
);

insert into public.user_blocks (owner_id, name, profile_id)
values ('a7000000-0000-4000-8000-000000000002', 'Alice Push', 'a7000000-0000-4000-8000-000000000001');

select is(
  (select status from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000009'
       and user_id = 'a7000000-0000-4000-8000-000000000002'),
  'failed', 'Blocking cancels a pending job for the blocked sender'
);
select is(
  (select last_error from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000009'
       and user_id = 'a7000000-0000-4000-8000-000000000002'),
  'recipient blocked sender', 'The cancelled job records why it was dropped'
);

-- ---------------------------------------------------------------------------
-- Job claiming is service_role only and never hands out the same job twice
-- ---------------------------------------------------------------------------
insert into public.messages (id, chat_id, sender_id, body, status)
values ('b7000000-0000-4000-8000-000000000010', 'f7000000-0000-4000-8000-000000000002',
        'a7000000-0000-4000-8000-000000000001', 'Claim me', 'sent');

set local role authenticated;
set local request.jwt.claims = '{"sub":"a7000000-0000-4000-8000-000000000002","role":"authenticated"}';
select throws_ok(
  $$select * from public.claim_push_jobs(10)$$,
  '42501', null, 'A client cannot claim push jobs'
);
reset role;

set local role service_role;
select is(
  (select count(*) from public.claim_push_jobs(100)
     where message_id = 'b7000000-0000-4000-8000-000000000010'),
  1::bigint, 'The dispatcher claims the pending job (Bob blocked the sender, so only Carol is queued)'
);
select is(
  (select count(*) from public.claim_push_jobs(100)
     where message_id = 'b7000000-0000-4000-8000-000000000010'),
  0::bigint, 'A claimed job is not handed out twice'
);
reset role;

select is(
  (select count(*) from public.push_notification_jobs
     where message_id = 'b7000000-0000-4000-8000-000000000010'
       and status = 'processing'),
  1::bigint, 'Claimed jobs are marked processing'
);

-- ---------------------------------------------------------------------------
-- The outbox is unique per message, recipient and device
-- ---------------------------------------------------------------------------
select throws_ok(
  $$insert into public.push_notification_jobs (message_id, chat_id, user_id, device_key, fcm_token, title, body)
    values ('b7000000-0000-4000-8000-000000000010', 'f7000000-0000-4000-8000-000000000002',
            'a7000000-0000-4000-8000-000000000003', 'carol-device-333333', 'fcm-carol', 'dup', 'dup')$$,
  '23505', null, 'The same message cannot be queued twice for the same device'
);

select * from finish();
rollback;
