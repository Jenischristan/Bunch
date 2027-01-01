-- Sign-up bootstrap (private.handle_new_user).
--
-- Creating an auth user must produce a coherent profile and settings row, link
-- pre-saved contacts, and leave device management to the app: the Android client
-- registers its own per-install device key, so a placeholder device here would show
-- up in Manage devices and make the first real sign-in look like a new device.
--
-- The phone number is auth-authoritative: the display string the client collects is
-- kept only when its digits match the verified auth phone.

begin;
create extension if not exists pgtap with schema extensions;

select plan(15);

-- A pre-saved contact waiting to be linked to whoever signs up with that number.
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a8000000-0000-4000-8000-0000000000aa', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '9190000800aa', now(), '{"username":"signup_saver","full_name":"Contact Saver"}'::jsonb, now(), now());
insert into public.contacts (id, owner_id, display_name, username, phone)
values ('c8000000-0000-4000-8000-000000000001', 'a8000000-0000-4000-8000-0000000000aa',
        'Future Friend', null, '+91 90000 80001');

-- Account 1: client metadata phone matches the verified auth phone (with formatting).
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a8000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000080001', now(),
   '{"username":"signup_alice","full_name":"Alice Signup","first_name":"Alice","last_name":"Signup","phone":"+91 90000 80001","dob":"1990-03-04","bio":"Hi","recovery_salt":"salt123","recovery_hash":"hash123"}'::jsonb,
   now(), now());

select is(
  (select phone from public.profiles where id = 'a8000000-0000-4000-8000-000000000001'),
  '+91 90000 80001', 'A matching display phone keeps its client formatting'
);
select is(
  (select full_name from public.profiles where id = 'a8000000-0000-4000-8000-000000000001'),
  'Alice Signup', 'The full name is copied from metadata'
);
select is(
  (select dob from public.profiles where id = 'a8000000-0000-4000-8000-000000000001')::text,
  '1990-03-04', 'The date of birth is copied from metadata'
);
select is(
  (select count(*) from public.user_settings where user_id = 'a8000000-0000-4000-8000-000000000001'),
  1::bigint, 'A settings row is created for the new account'
);
select is(
  (select count(*) from public.user_devices where user_id = 'a8000000-0000-4000-8000-000000000001'),
  0::bigint, 'Sign-up creates no placeholder device'
);
select is(
  (select contact_id from public.contacts where id = 'c8000000-0000-4000-8000-000000000001'),
  'a8000000-0000-4000-8000-000000000001'::uuid,
  'A pre-saved contact matches the new account by phone digits'
);
select is(
  (select count(*) from private.recovery_codes where user_id = 'a8000000-0000-4000-8000-000000000001'),
  1::bigint, 'A recovery code row is stored when metadata carries a salt and hash'
);

-- Account 2: the client claims a different phone than the verified one.
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a8000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000080002', now(),
   '{"username":"signup_bob","full_name":"Bob Signup","phone":"+1 555 000 0000"}'::jsonb, now(), now());

select is(
  (select phone from public.profiles where id = 'a8000000-0000-4000-8000-000000000002'),
  '+919000080002', 'A spoofed metadata phone is ignored in favour of the verified auth phone'
);
select is(
  (select count(*) from public.contacts where contact_id = 'a8000000-0000-4000-8000-000000000002'),
  0::bigint, 'A spoofed metadata phone does not link other accounts contacts'
);

-- Account 3: no username, no names, no phone in metadata.
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a8000000-0000-4000-8000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000080003', now(), '{"username":"signup_alice"}'::jsonb, now(), now());

select isnt(
  (select username from public.profiles where id = 'a8000000-0000-4000-8000-000000000003'),
  'signup_alice', 'A colliding username at sign-up is suffixed'
);
select is(
  (select full_name from public.profiles where id = 'a8000000-0000-4000-8000-000000000003'),
  'User', 'A missing name falls back to a neutral display name'
);
select is(
  (select phone from public.profiles where id = 'a8000000-0000-4000-8000-000000000003'),
  '+919000080003', 'Without metadata the display phone is derived from the auth phone'
);
select is(
  (select first_name from public.profiles where id = 'a8000000-0000-4000-8000-000000000003'),
  '', 'Missing first and last names stay empty'
);

-- Account 4: invalid username characters are replaced with a generated one.
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a8000000-0000-4000-8000-000000000004', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000080004', now(), '{"username":"Not A Valid Username!","first_name":"Dana","last_name":"Generated"}'::jsonb, now(), now());

select ok(
  (select username ~ '^[a-z0-9_]{3,20}$' from public.profiles where id = 'a8000000-0000-4000-8000-000000000004'),
  'An invalid sign-up username is replaced with a valid generated one'
);
select is(
  (select full_name from public.profiles where id = 'a8000000-0000-4000-8000-000000000004'),
  'Dana Generated', 'A full name is built from first and last name when absent'
);

select * from finish();
rollback;
