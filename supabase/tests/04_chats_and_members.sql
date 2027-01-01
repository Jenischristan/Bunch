-- Chats, memberships and group administration RPCs.
--
-- These are the SECURITY DEFINER functions clients call instead of writing chat
-- rows directly. Each test asserts the visible outcome (rows, system messages,
-- raised errors) that the Android app relies on.

begin;
create extension if not exists pgtap with schema extensions;

select plan(39);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a4000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000040001', now(), '{"username":"chat_alice","full_name":"Alice Chats","first_name":"Alice","last_name":"Chats"}'::jsonb, now(), now()),
  ('a4000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000040002', now(), '{"username":"chat_bob","full_name":"Bob Chats","first_name":"Bob","last_name":"Chats"}'::jsonb, now(), now()),
  ('a4000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000040003', now(), '{"username":"chat_carol","full_name":"Carol Chats","first_name":"Carol","last_name":"Chats"}'::jsonb, now(), now()),
  ('a4000000-0000-4000-8000-000000000004', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000040004', now(), '{"username":"chat_dave","full_name":"Dave Chats","first_name":"Dave","last_name":"Chats"}'::jsonb, now(), now());

-- ---------------------------------------------------------------------------
-- Direct chats are unique per pair, whatever the caller
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is(
  public.get_or_create_direct_chat('a4000000-0000-4000-8000-000000000002', 'f4000000-0000-4000-8000-000000000001'),
  'f4000000-0000-4000-8000-000000000001'::uuid, 'get_or_create_direct_chat honours the requested id'
);
select is(
  public.get_or_create_direct_chat('a4000000-0000-4000-8000-000000000002'),
  'f4000000-0000-4000-8000-000000000001'::uuid, 'Calling it again returns the same chat'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  public.get_or_create_direct_chat('a4000000-0000-4000-8000-000000000001'),
  'f4000000-0000-4000-8000-000000000001'::uuid, 'The other participant opens the same direct chat'
);
select is(
  (select count(*) from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000001'),
  2::bigint, 'A direct chat has exactly two memberships'
);
reset role;

-- Self chat: a single membership named after the account.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a4000000-0000-4000-8000-000000000001', 'f4000000-0000-4000-8000-000000000002');
reset role;

select is(
  (select count(*) from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000002'),
  1::bigint, 'A self chat has a single membership'
);
select is(
  (select name from public.chats where id = 'f4000000-0000-4000-8000-000000000002'),
  'Alice Chats', 'A self chat is named after its owner'
);

-- Unauthenticated callers are rejected.
set local role authenticated;
set local request.jwt.claims = '{"role":"authenticated"}';
select throws_ok(
  $$select public.get_or_create_direct_chat('a4000000-0000-4000-8000-000000000002')$$,
  '42501', 'Not authenticated', 'An anonymous caller cannot create a chat'
);
reset role;
reset request.jwt.claims;

-- ---------------------------------------------------------------------------
-- Group creation
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is(
  public.create_group_chat('f4000000-0000-4000-8000-000000000003', 'Hikers',
    array['a4000000-0000-4000-8000-000000000002', 'a4000000-0000-4000-8000-000000000003']::uuid[]),
  'f4000000-0000-4000-8000-000000000003'::uuid, 'create_group_chat returns the new group id'
);
select throws_ok(
  $$select public.create_group_chat('f4000000-0000-4000-8000-0000000000ff', '   ', array['a4000000-0000-4000-8000-000000000002']::uuid[])$$,
  null, 'Group name required', 'A group needs a name'
);
reset role;

select is(
  (select kind from public.chats where id = 'f4000000-0000-4000-8000-000000000003'),
  'group', 'The chat is stored as a group'
);
select is(
  (select role from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'
     and user_id = 'a4000000-0000-4000-8000-000000000001'),
  'admin', 'The creator is the group admin'
);
select is(
  (select count(*) from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'),
  3::bigint, 'The creator and the two invited accounts are members'
);
select is(
  (select body from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003' and kind = 'system'
   order by created_at asc limit 1),
  'Alice Chats created the group', 'Group creation posts a system message'
);
select is(
  (select count(*) from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003' and kind = 'system'),
  3::bigint, 'One system notice per added member plus the creation notice'
);

-- ---------------------------------------------------------------------------
-- Adding members
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000002","role":"authenticated"}';
select throws_ok(
  $$select public.add_chat_members('f4000000-0000-4000-8000-000000000003', array['a4000000-0000-4000-8000-000000000004']::uuid[])$$,
  '42501', 'Only admins can add members', 'A non-admin member cannot add people to a group'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select lives_ok(
  $$select public.add_chat_members('f4000000-0000-4000-8000-000000000003', array['a4000000-0000-4000-8000-000000000004']::uuid[])$$,
  'An admin can add a member'
);
select throws_ok(
  $$select public.add_chat_members('f4000000-0000-4000-8000-000000000001', array['a4000000-0000-4000-8000-000000000004']::uuid[])$$,
  null, 'Members can only be added to group chats', 'A direct chat cannot be turned into a group'
);
reset role;

select ok(
  exists (select 1 from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'
          and user_id = 'a4000000-0000-4000-8000-000000000004'),
  'The new member has a membership row'
);
select ok(
  exists (select 1 from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003'
          and kind = 'system' and body = 'Alice Chats added Dave Chats'),
  'Adding a member posts a system message'
);

-- Re-adding an existing member is a no-op.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select lives_ok(
  $$select public.add_chat_members('f4000000-0000-4000-8000-000000000003', array['a4000000-0000-4000-8000-000000000004']::uuid[])$$,
  'Adding an existing member is harmless'
);
reset role;
select is(
  (select count(*) from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003'
     and body = 'Alice Chats added Dave Chats'),
  1::bigint, 'Re-adding an existing member does not duplicate the system message'
);

-- ---------------------------------------------------------------------------
-- Admin roles and group details
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000003","role":"authenticated"}';
select throws_ok(
  $$select public.set_chat_admin('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000003', true)$$,
  '42501', 'Only admins can manage admins', 'A member cannot promote themselves'
);
select throws_ok(
  $$select public.update_chat_details('f4000000-0000-4000-8000-000000000003', 'Hijacked', '{}'::text[], '')$$,
  '42501', 'Only admins can edit the group', 'A member cannot edit the group details'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
select lives_ok(
  $$select public.set_chat_admin('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000002', true)$$,
  'An admin can promote a member'
);
select lives_ok(
  $$select public.update_chat_details('f4000000-0000-4000-8000-000000000003', 'Renamed Hikers', array['pic.jpg'], 'Trail plans')$$,
  'An admin can edit the group details'
);
reset role;

select is(
  (select role from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'
     and user_id = 'a4000000-0000-4000-8000-000000000002'),
  'admin', 'The promoted member is now an admin'
);
select is(
  (select name from public.chats where id = 'f4000000-0000-4000-8000-000000000003'),
  'Renamed Hikers', 'The group name is updated'
);
select is(
  (select description from public.chats where id = 'f4000000-0000-4000-8000-000000000003'),
  'Trail plans', 'The group description is updated'
);
select is(
  (select avatar_refs from public.chats where id = 'f4000000-0000-4000-8000-000000000003'),
  array['pic.jpg']::text[], 'The group avatar refs are updated'
);

-- ---------------------------------------------------------------------------
-- Removing members and leaving
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000003","role":"authenticated"}';
select throws_ok(
  $$select public.remove_chat_member('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000004')$$,
  '42501', 'Only admins can remove other members', 'A plain member cannot remove someone else'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000002","role":"authenticated"}';
select lives_ok(
  $$select public.remove_chat_member('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000004')$$,
  'A promoted admin can remove a member'
);
reset role;

select ok(
  exists (select 1 from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003'
          and kind = 'system' and body = 'Bob Chats removed Dave Chats'),
  'Removing a member posts a system message'
);
select is(
  (select count(*) from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'),
  3::bigint, 'The removed member loses the membership row'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000004","role":"authenticated"}';
select is_empty('select * from public.chats', 'A removed member can no longer see the group');
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000003","role":"authenticated"}';
select lives_ok(
  $$select public.remove_chat_member('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000003')$$,
  'A member can leave a group on their own'
);
reset role;

select ok(
  exists (select 1 from public.messages where chat_id = 'f4000000-0000-4000-8000-000000000003'
          and kind = 'system' and body = 'Carol Chats left the group'),
  'Leaving a group posts a system message'
);

-- A group whose last member leaves is deleted.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000004","role":"authenticated"}';
select public.create_group_chat('f4000000-0000-4000-8000-000000000004', 'Solo', array[]::uuid[]);
select lives_ok(
  $$select public.remove_chat_member('f4000000-0000-4000-8000-000000000004', 'a4000000-0000-4000-8000-000000000004')$$,
  'The last member can leave a group'
);
reset role;

select is(
  (select count(*) from public.chats where id = 'f4000000-0000-4000-8000-000000000004'),
  0::bigint, 'A group with no members is deleted'
);

-- ---------------------------------------------------------------------------
-- A new message un-hides a hidden chat for the other members
-- ---------------------------------------------------------------------------
update public.chat_members set is_hidden = true
where chat_id = 'f4000000-0000-4000-8000-000000000003' and user_id = 'a4000000-0000-4000-8000-000000000002';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a4000000-0000-4000-8000-000000000001","role":"authenticated"}';
insert into public.messages (chat_id, sender_id, body)
values ('f4000000-0000-4000-8000-000000000003', 'a4000000-0000-4000-8000-000000000001', 'New trail');
reset role;

select is(
  (select is_hidden from public.chat_members where chat_id = 'f4000000-0000-4000-8000-000000000003'
     and user_id = 'a4000000-0000-4000-8000-000000000002'),
  false, 'A new message from another member un-hides the chat'
);

select * from finish();
rollback;
