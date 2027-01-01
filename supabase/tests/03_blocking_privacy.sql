-- Blocking is asymmetric on purpose.
--
--   owner blocks someone  ->  the owner keeps full visibility of that account but stops
--                             receiving its messages, reactions, presence and pushes.
--   the blocked account   ->  loses sight of the blocker's identity (masked name, no
--                             avatar, bio, phone, dob or presence) and cannot find it.
--
-- private.is_blocked_by_owner(owner, viewer) is the single predicate every policy and
-- projection uses. These tests cover that predicate, the masking in visible_profiles
-- and lookup_profile, and the asymmetric visibility on both sides of the block.

begin;
create extension if not exists pgtap with schema extensions;

select plan(30);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a3000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000030001', now(),
   '{"username":"blk_alice","full_name":"Alice Blocker","first_name":"Alice","last_name":"Blocker","bio":"Alice bio","dob":"1991-03-04","avatar_url":"https://example.com/alice.png"}'::jsonb,
   now(), now()),
  ('a3000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000030002', now(),
   '{"username":"blk_bob","full_name":"Bob Blocked","first_name":"Bob","last_name":"Blocked","bio":"Bob bio","dob":"1992-05-06","avatar_url":"https://example.com/bob.png"}'::jsonb,
   now(), now()),
  ('a3000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000030003', now(),
   '{"username":"blk_carol","full_name":"Carol Legacy","first_name":"Carol","last_name":"Legacy"}'::jsonb, now(), now()),
  ('a3000000-0000-4000-8000-000000000004', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000030004', now(),
   '{"username":"blk_dave","full_name":"Dave Legacy","first_name":"Dave","last_name":"Legacy"}'::jsonb, now(), now());

-- Alice and Bob share a direct chat with one message each way; Alice saved Bob as a
-- contact so a leaked saved name would be caught.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a3000000-0000-4000-8000-000000000002', 'f3000000-0000-4000-8000-000000000001');
reset role;

insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b3000000-0000-4000-8000-000000000001', 'f3000000-0000-4000-8000-000000000001',
        'a3000000-0000-4000-8000-000000000002', 'Bob message to Alice', 'delivered', now() - interval '2 minutes');
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b3000000-0000-4000-8000-000000000002', 'f3000000-0000-4000-8000-000000000001',
        'a3000000-0000-4000-8000-000000000001', 'Alice message to Bob', 'read', now() - interval '1 minute');
insert into public.message_reactions (message_id, user_id, emoji)
values ('b3000000-0000-4000-8000-000000000002', 'a3000000-0000-4000-8000-000000000002', '🔥');
insert into public.contacts (id, owner_id, contact_id, display_name, username, phone)
values ('c3000000-0000-4000-8000-000000000001', 'a3000000-0000-4000-8000-000000000001',
        'a3000000-0000-4000-8000-000000000002', 'Bobby Saved', 'blk_bob', '919000030002');

insert into public.user_presence (user_id, is_online, last_seen) values
  ('a3000000-0000-4000-8000-000000000001', true, now()),
  ('a3000000-0000-4000-8000-000000000002', true, now());

-- Alice blocks Bob.
insert into public.user_blocks (owner_id, name, profile_id)
values ('a3000000-0000-4000-8000-000000000001', 'Bob Blocked', 'a3000000-0000-4000-8000-000000000002');

-- ---------------------------------------------------------------------------
-- The blocked account loses sight of the blocker
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000002","role":"authenticated"}';

select is(
  (select full_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  'Bunch User', 'The blocker name is replaced with the neutral placeholder'
);
select is(
  (select first_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  '', 'The blocker first name is hidden'
);
select is(
  (select last_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  '', 'The blocker last name is hidden'
);
select is(
  (select username from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  '', 'The blocker username is hidden'
);
select is(
  (select bio from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  '', 'The blocker bio is hidden'
);
select ok(
  (select avatar_url from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001') is null,
  'The blocker avatar is hidden'
);
select ok(
  (select phone from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001') is null,
  'The blocker phone number is hidden'
);
select ok(
  (select dob from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001') is null,
  'The blocker date of birth is hidden'
);
select is(
  (select blocked_by from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  true, 'The row tells the client this account blocked the viewer'
);
select is_empty(
  $$select * from public.user_presence where user_id = 'a3000000-0000-4000-8000-000000000001'$$,
  'The blocked account cannot see the blocker presence, even though online_privacy is Everyone'
);
select is(
  (select count(*) from public.lookup_profile('blk_alice')),
  0::bigint, 'The blocked account cannot find the blocker through lookup_profile'
);
select is(
  (select count(*) from public.lookup_profile('+91 90000 30001')),
  0::bigint, 'The blocked account cannot find the blocker by phone number either'
);
select is(
  (select count(*) from public.user_blocks),
  0::bigint, 'The blocked account cannot read the block list that names it'
);
reset role;

-- ---------------------------------------------------------------------------
-- The blocker keeps full visibility of the blocked account
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000001","role":"authenticated"}';

select is(
  (select full_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000002'),
  'Bob Blocked', 'The blocker still sees the blocked account name'
);
select is(
  (select blocked_by from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000002'),
  false, 'The blocked account is not marked as having blocked the viewer'
);
select is(
  (select bio from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000002'),
  'Bob bio', 'The blocker keeps access to the blocked account profile fields'
);
select is(
  (select count(*) from public.user_blocks),
  1::bigint, 'The blocker reads its own block list'
);
reset role;

-- ---------------------------------------------------------------------------
-- The blocker stops receiving the blocked account's content
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000001","role":"authenticated"}';

select is(
  (select count(*) from public.messages where sender_id = 'a3000000-0000-4000-8000-000000000002'),
  0::bigint, 'Messages from the blocked account are hidden from the blocker'
);
select is(
  (select count(*) from public.messages where sender_id = 'a3000000-0000-4000-8000-000000000001'),
  1::bigint, 'The blocker keeps their own messages'
);
select is_empty(
  $$select * from public.message_reactions where user_id = 'a3000000-0000-4000-8000-000000000002'$$,
  'Reactions from the blocked account are hidden from the blocker'
);
select is_empty(
  $$select * from public.user_presence where user_id = 'a3000000-0000-4000-8000-000000000002'$$,
  'Presence of the blocked account is hidden from the blocker'
);
reset role;

-- ---------------------------------------------------------------------------
-- Blocks match by profile id, survive renames and fall back to legacy names
-- ---------------------------------------------------------------------------
update public.profiles set full_name = 'Robert Renamed'
where id = 'a3000000-0000-4000-8000-000000000002';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select full_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  'Bunch User', 'A block made by profile id survives the blocked account renaming itself'
);
reset role;

-- A legacy row with no profile id still blocks by exact name (case insensitive).
insert into public.user_blocks (owner_id, name, profile_id)
values ('a3000000-0000-4000-8000-000000000003', 'dave legacy', null);

select ok(
  private.is_blocked_by_owner('a3000000-0000-4000-8000-000000000003', 'a3000000-0000-4000-8000-000000000004'),
  'A legacy name-only block row resolves by full name, case insensitively'
);
select ok(
  not private.is_blocked_by_owner('a3000000-0000-4000-8000-000000000003', 'a3000000-0000-4000-8000-000000000003'),
  'An account never blocks itself'
);
select ok(
  not private.is_blocked_by_owner('a3000000-0000-4000-8000-000000000004', 'a3000000-0000-4000-8000-000000000003'),
  'Blocking is one-directional: the blocker is not blocked by its target'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000003","role":"authenticated"}';
select is(
  (select count(*) from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000004'),
  0::bigint, 'A stranger is not visible through visible_profiles without a link'
);
reset role;

-- ---------------------------------------------------------------------------
-- Unblocking restores visibility
-- ---------------------------------------------------------------------------
delete from public.user_blocks where owner_id = 'a3000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select full_name from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  'Alice Blocker', 'Removing the block restores the real name'
);
select is(
  (select blocked_by from public.visible_profiles where id = 'a3000000-0000-4000-8000-000000000001'),
  false, 'Removing the block clears the blocked_by flag'
);
select is(
  (select count(*) from public.user_presence where user_id = 'a3000000-0000-4000-8000-000000000001'),
  1::bigint, 'Removing the block restores presence visibility'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a3000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is(
  (select count(*) from public.messages where sender_id = 'a3000000-0000-4000-8000-000000000002'),
  1::bigint, 'Removing the block restores the blocked account messages'
);
reset role;

select * from finish();
rollback;
