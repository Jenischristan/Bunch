-- Row level security: one account must never read or write another account's data.
--
-- Fixtures insert real auth.users rows so the on_auth_user_created trigger bootstraps
-- each account exactly like a real sign-up. Everything runs in one transaction and
-- is rolled back, so the local database is left untouched.
--
-- The direct chat is created with a fixed id so later assertions can address it as a
-- plain literal inside dollar-quoted SQL.

begin;
create extension if not exists pgtap with schema extensions;

select plan(25);

-- Alice and Bob share a direct chat; Carol is a stranger to both.
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a1000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000010001', now(), '{"username":"rls_alice","full_name":"Alice Rls","first_name":"Alice","last_name":"Rls"}'::jsonb, now(), now()),
  ('a1000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000010002', now(), '{"username":"rls_bob","full_name":"Bob Rls","first_name":"Bob","last_name":"Rls"}'::jsonb, now(), now()),
  ('a1000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000010003', now(), '{"username":"rls_carol","full_name":"Carol Rls","first_name":"Carol","last_name":"Rls"}'::jsonb, now(), now());

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a1000000-0000-4000-8000-000000000002', 'f1000000-0000-4000-8000-000000000001');
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values
  ('b1000000-0000-4000-8000-000000000001', 'f1000000-0000-4000-8000-000000000001',
   'a1000000-0000-4000-8000-000000000001', 'Alice says hi', 'read', now() - interval '2 minutes'),
  ('b1000000-0000-4000-8000-000000000002', 'f1000000-0000-4000-8000-000000000001',
   'a1000000-0000-4000-8000-000000000001', 'Second Alice line', 'read', now() - interval '1 minute');
reset role;
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b1000000-0000-4000-8000-000000000003', 'f1000000-0000-4000-8000-000000000001',
        'a1000000-0000-4000-8000-000000000002', 'Bob replies', 'sent', now() - interval '30 seconds');

-- ---------------------------------------------------------------------------
-- Chats and messages are visible to members only
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is((select count(*) from public.chats), 1::bigint, 'Alice sees the direct chat she belongs to');
select is((select count(*) from public.messages), 3::bigint, 'Alice sees every message in her chat');
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is((select count(*) from public.chats), 1::bigint, 'Bob sees the shared direct chat');
select is((select count(*) from public.messages), 3::bigint, 'Bob sees every message in the chat');
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000003","role":"authenticated"}';
select is_empty('select * from public.chats', 'Carol cannot see a chat she is not in');
select is_empty('select * from public.messages', 'Carol cannot read other members messages');
select is_empty(
  $$select * from public.chat_members where chat_id = 'f1000000-0000-4000-8000-000000000001'$$,
  'Carol cannot read the membership rows of that chat'
);
select is_empty(
  $$select * from public.message_reactions where message_id = 'b1000000-0000-4000-8000-000000000001'$$,
  'Carol sees no reactions attached to messages she cannot access'
);
reset role;

-- ---------------------------------------------------------------------------
-- Writes across accounts are rejected
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000003","role":"authenticated"}';
select throws_ok(
  $$insert into public.messages (chat_id, sender_id, body)
    values ('f1000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000003', 'spoof')$$,
  '42501', null,
  'Carol cannot post into a chat she is not a member of'
);
select lives_ok(
  $$select public.get_or_create_direct_chat('a1000000-0000-4000-8000-000000000002')$$,
  'Carol can open her own direct chat'
);
-- message bodies are immutable for every client role: edits only happen through the
-- SECURITY DEFINER RPCs (pin, poll vote, receipts).
select throws_ok(
  $$update public.messages set body = 'Carol spoofed' where id = 'b1000000-0000-4000-8000-000000000001'$$,
  '42501', null,
  'Clients cannot rewrite an existing message body'
);
delete from public.messages where id = 'b1000000-0000-4000-8000-000000000001';
reset role;

select is(
  (select body from public.messages where id = 'b1000000-0000-4000-8000-000000000001'),
  'Alice says hi',
  'Carol can neither edit nor delete another account message'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000002","role":"authenticated"}';
select throws_ok(
  $$insert into public.messages (chat_id, sender_id, body)
    values ('f1000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000001', 'as alice')$$,
  '42501', null,
  'A member cannot forge a message from another member'
);
select lives_ok(
  $$insert into public.messages (id, chat_id, sender_id, body)
    values ('b1000000-0000-4000-8000-000000000004', 'f1000000-0000-4000-8000-000000000001',
            'a1000000-0000-4000-8000-000000000002', 'Bob writes')$$,
  'A member can send a message as themselves'
);
reset role;

-- ---------------------------------------------------------------------------
-- Per-account tables are isolated by owner
-- ---------------------------------------------------------------------------
insert into public.contacts (id, owner_id, display_name, username, phone) values
  ('c1000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000001', 'Bobbie', 'rls_bob', '919000010002');
update public.user_settings set font_size = 'Large' where user_id = 'a1000000-0000-4000-8000-000000000001';
insert into public.user_blocks (owner_id, name, profile_id)
values ('a1000000-0000-4000-8000-000000000001', 'Carol Rls', 'a1000000-0000-4000-8000-000000000003');

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000003","role":"authenticated"}';
select is_empty('select * from public.contacts', 'Carol cannot see Alice contacts');
select is((select count(*) from public.user_settings), 1::bigint, 'Carol sees only her own settings row');
select is((select font_size from public.user_settings), 'Medium', 'Carol cannot read Alice font size');
select is_empty('select * from public.user_blocks', 'Carol cannot see Alice block list');
select is((select count(*) from public.user_devices), 0::bigint, 'Sign-up creates no device rows: the app registers its own per-install key');
select lives_ok(
  $$update public.user_settings set font_size = 'Small'$$,
  'Carol can update her own settings'
);
reset role;

select is(
  (select font_size from public.user_settings where user_id = 'a1000000-0000-4000-8000-000000000001'),
  'Large',
  'Carol update did not touch Alice settings'
);

-- ---------------------------------------------------------------------------
-- Clearing a chat hides history for that member only
-- ---------------------------------------------------------------------------
update public.chat_members
set cleared_at = now()
where chat_id = 'f1000000-0000-4000-8000-000000000001' and user_id = 'a1000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is_empty('select * from public.messages', 'Cleared chats hide messages older than cleared_at');
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is((select count(*) from public.messages), 4::bigint, 'Clearing is per member: Bob still sees the history');
reset role;

-- ---------------------------------------------------------------------------
-- Deleting a message is limited to its sender (or a group admin)
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a1000000-0000-4000-8000-000000000002","role":"authenticated"}';
delete from public.messages where id = 'b1000000-0000-4000-8000-000000000001';
delete from public.messages where id = 'b1000000-0000-4000-8000-000000000003';
reset role;

select is(
  (select count(*) from public.messages where id = 'b1000000-0000-4000-8000-000000000001'),
  1::bigint,
  'Bob cannot delete Alice message in a direct chat'
);
select is(
  (select count(*) from public.messages where id = 'b1000000-0000-4000-8000-000000000003'),
  0::bigint,
  'A sender can delete their own message'
);

select * from finish();
rollback;
