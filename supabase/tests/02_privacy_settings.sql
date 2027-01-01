-- Profile field privacy and the visible_profiles projection.
--
-- The app never reads public.profiles directly: authenticated clients read the
-- visible_profiles view, which masks phone, dob, bio and avatar per the owner's
-- privacy settings. These tests pin that behaviour down.

begin;
create extension if not exists pgtap with schema extensions;

select plan(31);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a2000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000020001', now(),
   '{"username":"priv_alice","full_name":"Alice Privacy","first_name":"Alice","last_name":"Privacy","bio":"Alice bio","dob":"1990-01-02","avatar_url":"https://example.com/alice.png"}'::jsonb,
   now(), now()),
  ('a2000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000020002', now(),
   '{"username":"priv_bob","full_name":"Bob Privacy","first_name":"Bob","last_name":"Privacy"}'::jsonb, now(), now()),
  ('a2000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000020003', now(),
   '{"username":"priv_carol","full_name":"Carol Privacy","first_name":"Carol","last_name":"Privacy"}'::jsonb, now(), now());

-- Alice and Bob share a direct chat; Carol is a stranger.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a2000000-0000-4000-8000-000000000002', 'f2000000-0000-4000-8000-000000000001');
reset role;

insert into public.user_presence (user_id, is_online, last_seen)
values ('a2000000-0000-4000-8000-000000000001', true, now());

-- ---------------------------------------------------------------------------
-- Default privacy (photo/privacy: photo + seen = My contacts, date of birth + phone = contacts only,
-- about + online = Everyone)
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is(
  (select full_name from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'Alice Privacy', 'An account always sees its own profile'
);
select is(
  (select bio from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'Alice bio', 'An account always sees its own bio'
);
select is(
  (select phone from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  '+919000020001', 'An account always sees its own phone'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select full_name from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'Alice Privacy', 'A chat partner sees the display name'
);
select ok(
  ((select phone from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')) is null,
  'A non-contact cannot see the phone number'
);
select ok(
  ((select dob from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')) is null,
  'A non-contact cannot see the date of birth'
);
select is(
  (select bio from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'Alice bio', 'About defaults to Everyone'
);
select ok(
  ((select avatar_url from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')) is null,
  'Photo defaults to My contacts, so a chat partner does not see the avatar'
);
select is(
  (select count(*) from public.user_presence where user_id = 'a2000000-0000-4000-8000-000000000001'),
  1::bigint, 'Online defaults to Everyone, so presence is visible'
);
reset role;

-- ---------------------------------------------------------------------------
-- A stranger with no shared chat and no contact link sees nothing at all
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000003","role":"authenticated"}';
select is(
  (select count(*) from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  0::bigint, 'A stranger cannot resolve a profile they have no relationship with'
);
reset role;

-- ---------------------------------------------------------------------------
-- about_privacy
-- ---------------------------------------------------------------------------
update public.user_settings set about_privacy = 'Nobody'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select bio from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  '', 'about_privacy Nobody masks the bio'
);
reset role;

-- ---------------------------------------------------------------------------
-- photo_privacy: Everyone, then My contacts once Alice saves Bob
-- ---------------------------------------------------------------------------
update public.user_settings set photo_privacy = 'Everyone'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select avatar_url from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'https://example.com/alice.png', 'photo_privacy Everyone exposes the avatar to any visible profile'
);
reset role;

update public.user_settings set photo_privacy = 'My contacts'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select ok(
  ((select avatar_url from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')) is null,
  'photo_privacy My contacts hides the avatar until the owner saves the viewer'
);
reset role;

insert into public.contacts (id, owner_id, contact_id, display_name, username, phone)
values ('c2000000-0000-4000-8000-000000000001', 'a2000000-0000-4000-8000-000000000001',
        'a2000000-0000-4000-8000-000000000002', 'Bobbie', 'priv_bob', '919000020002');

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select avatar_url from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  'https://example.com/alice.png', 'Saving the viewer as a contact unlocks My contacts visibility'
);
select is(
  (select phone from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001'),
  '+919000020001', 'A linked contact sees the phone number'
);
select is(
  (select dob from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')::text,
  '1990-01-02', 'A linked contact sees the date of birth'
);
reset role;

update public.user_settings set photo_privacy = 'Nobody'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select ok(
  ((select avatar_url from public.visible_profiles where id = 'a2000000-0000-4000-8000-000000000001')) is null,
  'photo_privacy Nobody overrides the contact link'
);
reset role;

-- ---------------------------------------------------------------------------
-- online_privacy
-- ---------------------------------------------------------------------------
update public.user_settings set online_privacy = 'Nobody'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is_empty(
  $$select * from public.user_presence where user_id = 'a2000000-0000-4000-8000-000000000001'$$,
  'online_privacy Nobody hides the presence row from a chat partner'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000001","role":"authenticated"}';
select is(
  (select count(*) from public.user_presence where user_id = 'a2000000-0000-4000-8000-000000000001'),
  1::bigint, 'An account always sees its own presence'
);
reset role;

update public.user_settings set online_privacy = 'My contacts'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select count(*) from public.user_presence where user_id = 'a2000000-0000-4000-8000-000000000001'),
  1::bigint, 'My contacts presence stays visible to a saved contact'
);
reset role;

-- ---------------------------------------------------------------------------
-- lookup_profile must never leak fields the caller may not see
-- ---------------------------------------------------------------------------
update public.user_settings set photo_privacy = 'Everyone', about_privacy = 'Everyone'
where user_id = 'a2000000-0000-4000-8000-000000000001';

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select phone from public.lookup_profile('priv_alice')),
  '+919000020001', 'A saved contact still resolves the profile phone through lookup_profile'
);
reset role;

delete from public.contacts where id = 'c2000000-0000-4000-8000-000000000001';
insert into public.contacts (id, owner_id, contact_id, display_name, username, phone)
values ('c2000000-0000-4000-8000-000000000002', 'a2000000-0000-4000-8000-000000000002',
        'a2000000-0000-4000-8000-000000000001', 'Alice', 'priv_alice', '919000020001');

set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select full_name from public.lookup_profile('priv_alice')),
  'Alice Privacy', 'lookup_profile resolves a username'
);
select ok(
  ((select phone from public.lookup_profile('priv_alice'))) is null,
  'lookup_profile does not leak the phone number to a non-contact'
);
select ok(
  ((select dob from public.lookup_profile('priv_alice'))) is null,
  'lookup_profile does not leak the date of birth to a non-contact'
);
select is(
  (select count(*) from public.lookup_profile('a_username_that_does_not_exist')),
  0::bigint, 'lookup_profile returns nothing for an unknown username'
);
select is(
  (select username from public.lookup_profile('+91 90000 20001')),
  'priv_alice', 'lookup_profile resolves an account by phone number for adding contacts'
);
select ok(
  (select phone from public.lookup_profile('+91 90000 20001')) is null,
  'Resolving by phone number still hides the protected phone and dob fields'
);
select is(
  public.username_available('priv_alice'), false, 'username_available reports a taken username'
);
select is(
  public.username_available('a_brand_new_name'), true, 'username_available accepts a free username'
);
select is(
  public.check_phone_registered('+91 90000 20001'), true, 'check_phone_registered finds a registered number'
);
reset role;

-- ---------------------------------------------------------------------------
-- The base profiles table is not exposed to client roles at all
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a2000000-0000-4000-8000-000000000002","role":"authenticated"}';
select throws_ok(
  $$select * from public.profiles$$,
  '42501', null,
  'authenticated cannot read public.profiles directly, only visible_profiles'
);
reset role;

select * from finish();
rollback;
