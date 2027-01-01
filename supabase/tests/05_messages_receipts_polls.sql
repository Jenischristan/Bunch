-- Message lifecycle: delivery receipts, read/unread state, pins, polls and
-- per-recipient "delete for me" tombstones.

begin;
create extension if not exists pgtap with schema extensions;

select plan(29);

select is(
  (select file_size_limit from storage.buckets where id = 'chat-attachments'),
  104857600::bigint,
  'Chat attachments allow files up to 100 MiB, including the reported 60 MB case'
);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a5000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000050001', now(), '{"username":"msg_alice","full_name":"Alice Msg","first_name":"Alice","last_name":"Msg"}'::jsonb, now(), now()),
  ('a5000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000050002', now(), '{"username":"msg_bob","full_name":"Bob Msg","first_name":"Bob","last_name":"Msg"}'::jsonb, now(), now()),
  ('a5000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000050003', now(), '{"username":"msg_carol","full_name":"Carol Msg","first_name":"Carol","last_name":"Msg"}'::jsonb, now(), now()),
  ('a5000000-0000-4000-8000-000000000004', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000050004', now(), '{"username":"msg_dave","full_name":"Dave Msg","first_name":"Dave","last_name":"Msg"}'::jsonb, now(), now());

-- Alice <-> Bob direct chat, Alice <-> Bob <-> Carol group, plus a Dave who is in neither.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a5000000-0000-4000-8000-000000000002', 'f5000000-0000-4000-8000-000000000001');
select public.create_group_chat('f5000000-0000-4000-8000-000000000002', 'Trippers',
  array['a5000000-0000-4000-8000-000000000002', 'a5000000-0000-4000-8000-000000000003']::uuid[]);
reset role;

-- Three messages from Alice in the direct chat, one in the group.
insert into public.messages (id, chat_id, sender_id, body, status, created_at) values
  ('b5000000-0000-4000-8000-000000000001', 'f5000000-0000-4000-8000-000000000001', 'a5000000-0000-4000-8000-000000000001',
   'First', 'sent', now() - interval '3 minutes'),
  ('b5000000-0000-4000-8000-000000000002', 'f5000000-0000-4000-8000-000000000001', 'a5000000-0000-4000-8000-000000000001',
   'Second', 'sent', now() - interval '2 minutes'),
  ('b5000000-0000-4000-8000-000000000003', 'f5000000-0000-4000-8000-000000000001', 'a5000000-0000-4000-8000-000000000001',
   'Third', 'sent', now() - interval '1 minute'),
  ('b5000000-0000-4000-8000-000000000010', 'f5000000-0000-4000-8000-000000000002', 'a5000000-0000-4000-8000-000000000001',
   'Group hello', 'sent', now() - interval '1 minute');

-- ---------------------------------------------------------------------------
-- Delivery ticks
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_delivered('f5000000-0000-4000-8000-000000000001');
reset role;
select is(
  (select count(*) from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and status = 'delivered'),
  3::bigint, 'mark_chat_delivered moves sent messages to delivered'
);

-- ---------------------------------------------------------------------------
-- Read receipts respect the receipts setting and wait for every other member
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_read('f5000000-0000-4000-8000-000000000001');
reset role;
select is(
  (select count(*) from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and status = 'read'),
  3::bigint, 'mark_chat_read marks the other members messages read in a direct chat'
);
select isnt(
  (select last_read_at from public.chat_members
    where chat_id = 'f5000000-0000-4000-8000-000000000001' and user_id = 'a5000000-0000-4000-8000-000000000002'),
  null, 'mark_chat_read stores last_read_at'
);

-- In the group, Bob reading is not enough: Carol has not read yet.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_read('f5000000-0000-4000-8000-000000000002');
reset role;
select is(
  (select status from public.messages where id = 'b5000000-0000-4000-8000-000000000010'),
  'sent', 'A group receipt waits until every other member has read'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000003","role":"authenticated"}';
select public.mark_chat_read('f5000000-0000-4000-8000-000000000002');
reset role;
select is(
  (select status from public.messages where id = 'b5000000-0000-4000-8000-000000000010'),
  'read', 'The group receipt completes once the last member reads'
);

-- With receipts turned off nothing is marked read, but last_read_at still moves.
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b5000000-0000-4000-8000-000000000004', 'f5000000-0000-4000-8000-000000000001',
        'a5000000-0000-4000-8000-000000000001', 'After receipt change', 'sent', now() - interval '10 seconds');
update public.user_settings set receipts = false where user_id = 'a5000000-0000-4000-8000-000000000002';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_read('f5000000-0000-4000-8000-000000000001');
reset role;
select is(
  (select status from public.messages where id = 'b5000000-0000-4000-8000-000000000004'),
  'sent', 'receipts = false stops read receipts from being written'
);
select is(
  (select count(*) from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and status = 'read'),
  3::bigint, 'Existing read receipts are left untouched when receipts is off'
);

update public.user_settings set receipts = true where user_id = 'a5000000-0000-4000-8000-000000000002';

-- ---------------------------------------------------------------------------
-- mark_chat_unread
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_read('f5000000-0000-4000-8000-000000000001');
select public.mark_chat_unread('f5000000-0000-4000-8000-000000000001', 1);
reset role;
select is(
  (select count(*) from public.messages
     where chat_id = 'f5000000-0000-4000-8000-000000000001'
       and created_at > (select last_read_at from public.chat_members
                         where chat_id = 'f5000000-0000-4000-8000-000000000001'
                           and user_id = 'a5000000-0000-4000-8000-000000000002')),
  1::bigint, 'mark_chat_unread with count 1 leaves exactly one message unread'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_chat_unread('f5000000-0000-4000-8000-000000000001', 50);
reset role;
select isnt(
  (select last_read_at from public.chat_members
    where chat_id = 'f5000000-0000-4000-8000-000000000001' and user_id = 'a5000000-0000-4000-8000-000000000002'),
  null, 'A count larger than the history keeps last_read_at set instead of nulling it'
);
select is(
  (select count(*) from public.messages
     where chat_id = 'f5000000-0000-4000-8000-000000000001'
       and created_at > (select last_read_at from public.chat_members
                         where chat_id = 'f5000000-0000-4000-8000-000000000001'
                           and user_id = 'a5000000-0000-4000-8000-000000000002')),
  4::bigint, 'Every message is unread when the count exceeds the history'
);

-- Non-members are rejected.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000004","role":"authenticated"}';
select throws_ok(
  $$select public.mark_chat_read('f5000000-0000-4000-8000-000000000001')$$,
  '42501', 'Not a member of this chat', 'A non-member cannot mark a chat read'
);
select throws_ok(
  $$select public.mark_chat_unread('f5000000-0000-4000-8000-000000000001', 1)$$,
  '42501', 'Not a member of this chat', 'A non-member cannot mark a chat unread'
);
reset role;

-- ---------------------------------------------------------------------------
-- mark_all_chats_read
-- ---------------------------------------------------------------------------
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b5000000-0000-4000-8000-000000000005', 'f5000000-0000-4000-8000-000000000001',
        'a5000000-0000-4000-8000-000000000001', 'Unread for Bob', 'sent', now() - interval '2 seconds');

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.mark_all_chats_read();
reset role;

select is(
  (select status from public.messages where id = 'b5000000-0000-4000-8000-000000000005'),
  'read', 'mark_all_chats_read marks pending messages read'
);
select ok(
  not exists (select 1 from public.chat_members
              where user_id = 'a5000000-0000-4000-8000-000000000002' and last_read_at is null),
  'mark_all_chats_read stamps last_read_at on every membership'
);

-- ---------------------------------------------------------------------------
-- Pinned messages
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.toggle_pinned_message('b5000000-0000-4000-8000-000000000001', true);
select public.toggle_pinned_message('b5000000-0000-4000-8000-000000000002', true);
reset role;

select is(
  (select count(*) from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and pinned),
  1::bigint, 'Pinning a second message unpins the previous one'
);
select is(
  (select id from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and pinned),
  'b5000000-0000-4000-8000-000000000002'::uuid, 'The most recently pinned message is the pinned one'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.toggle_pinned_message('b5000000-0000-4000-8000-000000000002', false);
reset role;
select is(
  (select count(*) from public.messages where chat_id = 'f5000000-0000-4000-8000-000000000001' and pinned),
  0::bigint, 'Unpinning clears the pin'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000004","role":"authenticated"}';
select throws_ok(
  $$select public.toggle_pinned_message('b5000000-0000-4000-8000-000000000001', true)$$,
  '42501', 'Not allowed', 'A non-member cannot pin a message'
);
reset role;

-- ---------------------------------------------------------------------------
-- Polls
-- ---------------------------------------------------------------------------
insert into public.messages (id, chat_id, sender_id, body, kind, status, poll) values
  ('b5000000-0000-4000-8000-000000000020', 'f5000000-0000-4000-8000-000000000001',
   'a5000000-0000-4000-8000-000000000001', 'Poll: Lunch?', 'poll', 'sent',
   jsonb_build_object(
     'question', 'Lunch?',
     'options', jsonb_build_array(
       jsonb_build_object('id', 'p1', 'text', 'Pizza', 'voters', '[]'::jsonb),
       jsonb_build_object('id', 'p2', 'text', 'Salad', 'voters', '[]'::jsonb)
     ),
     'allowRevote', true,
     'allowMultiple', false
   ));

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  public.vote_poll('b5000000-0000-4000-8000-000000000020', 'p1') -> 'options' -> 0 -> 'voters',
  '["a5000000-0000-4000-8000-000000000002"]'::jsonb, 'A first vote adds the voter'
);
select public.vote_poll('b5000000-0000-4000-8000-000000000020', 'p2');
reset role;
select is(
  (select poll -> 'options' -> 0 -> 'voters' from public.messages where id = 'b5000000-0000-4000-8000-000000000020'),
  '[]'::jsonb, 'A single-choice poll moves the vote off the old option'
);
select is(
  (select poll -> 'options' -> 1 -> 'voters' from public.messages where id = 'b5000000-0000-4000-8000-000000000020'),
  '["a5000000-0000-4000-8000-000000000002"]'::jsonb, 'The new option holds the vote'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.vote_poll('b5000000-0000-4000-8000-000000000020', 'p2');
reset role;
select is(
  (select poll -> 'options' -> 1 -> 'voters' from public.messages where id = 'b5000000-0000-4000-8000-000000000020'),
  '[]'::jsonb, 'Voting the same option again withdraws the vote'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
select throws_ok(
  $$select public.vote_poll('b5000000-0000-4000-8000-000000000020', 'nope')$$,
  null, 'Option not found', 'Voting for an unknown option fails'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000004","role":"authenticated"}';
select throws_ok(
  $$select public.vote_poll('b5000000-0000-4000-8000-000000000020', 'p1')$$,
  '42501', 'Not allowed', 'A non-member cannot vote in a poll'
);
reset role;

-- ---------------------------------------------------------------------------
-- Delete for me tombstones
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000002","role":"authenticated"}';
insert into public.deleted_messages (user_id, message_id)
values ('a5000000-0000-4000-8000-000000000002', 'b5000000-0000-4000-8000-000000000001');
select is(
  (select count(*) from public.deleted_messages where user_id = 'a5000000-0000-4000-8000-000000000002'),
  1::bigint, 'A member can record a delete-for-me tombstone for a message they can access'
);
select throws_ok(
  $$insert into public.deleted_messages (user_id, message_id)
    values ('a5000000-0000-4000-8000-000000000001', 'b5000000-0000-4000-8000-000000000001')$$,
  '42501', null, 'A member cannot record a tombstone in another account name'
);
reset role;

-- The message itself survives for the other participant.
select is(
  (select count(*) from public.messages where id = 'b5000000-0000-4000-8000-000000000001'),
  1::bigint, 'A delete-for-me tombstone does not delete the shared message'
);

-- Delete for everyone removes the row for every participant.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a5000000-0000-4000-8000-000000000001","role":"authenticated"}';
delete from public.messages where id = 'b5000000-0000-4000-8000-000000000003';
reset role;
select is(
  (select count(*) from public.messages where id = 'b5000000-0000-4000-8000-000000000003'),
  0::bigint, 'The sender can delete a message for everyone'
);

select * from finish();
rollback;
