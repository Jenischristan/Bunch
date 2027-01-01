-- Profile edits, presence, devices, push tokens, support threads, recovery codes
-- and account deletion. Every call goes through the RPCs the Android client uses.

begin;
create extension if not exists pgtap with schema extensions;

select plan(47);

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at) values
  ('a6000000-0000-4000-8000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000060001', now(), '{"username":"acct_alice","full_name":"Alice Acct","first_name":"Alice","last_name":"Acct","dob":"1990-02-03"}'::jsonb, now(), now()),
  ('a6000000-0000-4000-8000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated',
   '919000060002', now(), '{"username":"acct_bob","full_name":"Bob Acct","first_name":"Bob","last_name":"Acct"}'::jsonb, now(), now());

-- Two browser sessions for Alice so device registration behaves like a real install.
insert into auth.sessions (id, user_id, created_at, updated_at) values
  ('d6000000-0000-4000-8000-00000000a001', 'a6000000-0000-4000-8000-000000000001', now(), now()),
  ('d6000000-0000-4000-8000-00000000a002', 'a6000000-0000-4000-8000-000000000001', now(), now());

-- Alice and Bob share a direct chat with one message from Alice.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.get_or_create_direct_chat('a6000000-0000-4000-8000-000000000002', 'f6000000-0000-4000-8000-000000000001');
insert into public.messages (id, chat_id, sender_id, body, status, created_at)
values ('b6000000-0000-4000-8000-000000000001', 'f6000000-0000-4000-8000-000000000001',
        'a6000000-0000-4000-8000-000000000001', 'Deliver me', 'sent', now() - interval '1 minute');
reset role;

-- ---------------------------------------------------------------------------
-- Profile updates
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","role":"authenticated"}';
select lives_ok(
  $$select public.update_my_profile('{"first_name":"Alicia","last_name":"Updated","full_name":"Alicia Updated","bio":"New bio","dob":"1988-07-09","avatar_url":"avatars/me.png"}'::jsonb)$$,
  'An account can update its own profile fields'
);
select throws_ok(
  $$select public.update_my_profile('{"username":"ab"}'::jsonb)$$,
  null, 'That username is taken', 'A username shorter than three characters is rejected'
);
select throws_ok(
  $$select public.update_my_profile('{"username":"acct_bob"}'::jsonb)$$,
  null, 'That username is taken', 'An already taken username is rejected'
);
select lives_ok(
  $$select public.update_my_profile('{"username":"acct_alice_new"}'::jsonb)$$,
  'A valid free username is accepted'
);
select lives_ok(
  $$select public.update_my_profile('{"phone":"+91 99999 99999"}'::jsonb)$$,
  'Phone is simply ignored by update_my_profile'
);
reset role;

select is(
  (select full_name from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  'Alicia Updated', 'The full name is written'
);
select is(
  (select bio from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  'New bio', 'The bio is written'
);
select is(
  (select dob from public.profiles where id = 'a6000000-0000-4000-8000-000000000001')::text,
  '1988-07-09', 'The date of birth is written'
);
select is(
  (select avatar_url from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  'avatars/me.png', 'The avatar reference is written'
);
select is(
  (select username from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  'acct_alice_new', 'The username is written'
);
select is(
  (select phone from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  '+919000060001', 'update_my_profile cannot change the phone number'
);

-- ---------------------------------------------------------------------------
-- Presence and delivery on coming online
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000002","session_id":"d6000000-0000-4000-8000-00000000a0aa","role":"authenticated"}';
select public.update_presence(true, 'this_phone');
reset role;

select is(
  (select is_online from public.user_presence where user_id = 'a6000000-0000-4000-8000-000000000002'),
  true, 'update_presence(true) marks the account online'
);
select is(
  (select status from public.messages where id = 'b6000000-0000-4000-8000-000000000001'),
  'delivered', 'Coming online delivers pending messages for the recipient'
);

set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000002","session_id":"d6000000-0000-4000-8000-00000000a0aa","role":"authenticated"}';
select public.update_presence(false);
reset role;
select is(
  (select is_online from public.user_presence where user_id = 'a6000000-0000-4000-8000-000000000002'),
  false, 'update_presence(false) marks the account offline'
);

-- ---------------------------------------------------------------------------
-- Devices, sessions and push tokens
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","session_id":"d6000000-0000-4000-8000-00000000a001","role":"authenticated"}';
select throws_ok(
  $$select public.register_device('short', 'Pixel', 'Android app', 'token')$$,
  null, 'Invalid device key', 'A too short device key is rejected'
);
select lives_ok(
  $$select public.register_device('alice-device-aaaa1111', 'Pixel 9', 'Android app', 'fcm-token-alice-1')$$,
  'A device with a push token registers'
);
select lives_ok(
  $$select public.register_device('alice-device-aaaa1111', 'Pixel 9', 'Android app', 'fcm-token-alice-1')$$,
  'Re-registering the same device is idempotent'
);
reset role;

select is(
  (select count(*) from public.user_devices where user_id = 'a6000000-0000-4000-8000-000000000001'
     and device_key = 'alice-device-aaaa1111'),
  1::bigint, 'Re-registering does not duplicate the device row'
);
select is(
  (select session_id from public.user_devices where device_key = 'alice-device-aaaa1111'),
  'd6000000-0000-4000-8000-00000000a001'::uuid, 'The device binds to the authenticating session'
);
select is(
  (select fcm_token from public.user_devices where device_key = 'alice-device-aaaa1111'),
  'fcm-token-alice-1', 'The push token is stored'
);
select is(
  (select count(*) from public.support_messages
     where user_id = 'a6000000-0000-4000-8000-000000000001'
       and meta ->> 'kind' = 'new_device_login'),
  0::bigint, 'The first device on a fresh account raises no sign-in security alert'
);
select is(
  (select count(*) from public.support_messages
     where user_id = 'a6000000-0000-4000-8000-000000000001'
       and meta ->> 'kind' = 'device_verification_prompt'),
  0::bigint, 'The first device on a fresh account raises no trust prompt'
);

-- A second session registering its own device raises a second alert.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","session_id":"d6000000-0000-4000-8000-00000000a002","role":"authenticated"}';
select lives_ok(
  $$select public.register_device('alice-device-bbbb2222', 'Tablet', 'Android app', 'fcm-token-alice-2')$$,
  'A second session registers a second device'
);
select lives_ok(
  $$select public.update_push_token('alice-device-bbbb2222', 'fcm-token-rotated')$$,
  'The push token can be rotated'
);
reset role;

select is(
  (select fcm_token from public.user_devices where device_key = 'alice-device-bbbb2222'),
  'fcm-token-rotated', 'The rotated push token is stored'
);
select is(
  (select count(*) from public.support_messages
     where user_id = 'a6000000-0000-4000-8000-000000000001'
       and meta ->> 'kind' = 'new_device_login'),
  1::bigint, 'A second device from a new session raises a sign-in security alert'
);
select is(
  (select count(*) from public.support_messages
     where user_id = 'a6000000-0000-4000-8000-000000000001'
       and meta ->> 'kind' = 'device_verification_prompt'
       and meta ->> 'device_key' = 'alice-device-bbbb2222'),
  1::bigint, 'The second device also gets the trust-this-device prompt'
);

-- Removing a device revokes the session it was bound to.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","session_id":"d6000000-0000-4000-8000-00000000a001","role":"authenticated"}';
select lives_ok(
  $$select public.delete_device('alice-device-bbbb2222')$$,
  'A device can be removed'
);
reset role;

select is(
  (select count(*) from public.user_devices where device_key = 'alice-device-bbbb2222'),
  0::bigint, 'Removing a device deletes the device row'
);
select is(
  (select count(*) from auth.sessions where id = 'd6000000-0000-4000-8000-00000000a002'),
  0::bigint, 'Removing a device revokes its auth session'
);

-- ---------------------------------------------------------------------------
-- Support threads
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","role":"authenticated"}';
select lives_ok(
  $$insert into public.support_messages (id, user_id, thread, body)
    values ('d6000000-0000-4000-8000-000000000001', 'a6000000-0000-4000-8000-000000000001', 'support', 'Need help')$$,
  'A user can post to their own support thread'
);
select throws_ok(
  $$insert into public.support_messages (user_id, thread, body, meta)
    values ('a6000000-0000-4000-8000-000000000001', 'support', 'fake alert',
            '{"kind":"new_device_login"}'::jsonb)$$,
  '42501', null, 'A client cannot forge a system security alert in the support thread'
);
reset role;

set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000002","role":"authenticated"}';
select is(
  (select count(*) from public.support_messages where body = 'Need help'),
  0::bigint, 'Support messages are private to their owner'
);
reset role;

-- ---------------------------------------------------------------------------
-- Recovery codes
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000002","role":"authenticated"}';
select public.rotate_recovery_code() as recovery_code \gset
reset role;

select is(length(:'recovery_code'), 10, 'A recovery code is ten characters long');

set local role authenticated;
set local request.jwt.claims = '{"role":"authenticated"}';
select throws_ok(
  $$select public.redeem_recovery_code('+91 90000 60002', 'WRONGCODE1', 'password123')$$,
  'P0001', null, 'A wrong recovery code is rejected'
);
select lives_ok(
  format($$select public.redeem_recovery_code('+91 90000 60002', %L, 'password123')$$, :'recovery_code'),
  'The recovery code resets the password and issues a new code'
);
reset role;

select ok(
  (select encrypted_password is not null from auth.users where id = 'a6000000-0000-4000-8000-000000000002'),
  'Redeeming a recovery code stores the new password'
);

-- ---------------------------------------------------------------------------
-- Phone changes
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","role":"authenticated"}';
select throws_ok(
  $$select public.change_my_phone('123')$$,
  null, 'Enter an international phone number', 'A too short phone number is rejected'
);
select throws_ok(
  $$select public.change_my_phone('+91 90000 60002')$$,
  null, 'That phone number is already in use', 'A phone number owned by another account is rejected'
);
select lives_ok(
  $$select public.change_my_phone('+91 90000 60011')$$,
  'An account can change its phone number'
);
reset role;

select is(
  (select phone from public.profiles where id = 'a6000000-0000-4000-8000-000000000001'),
  '+91 90000 60011', 'The display phone on the profile is updated'
);
select is(
  (select phone from auth.users where id = 'a6000000-0000-4000-8000-000000000001'),
  '919000060011', 'The auth phone is stored as digits'
);

-- ---------------------------------------------------------------------------
-- Account deletion
-- ---------------------------------------------------------------------------
-- Alice owns a solo group; Bob has a direct chat with her.
set local role authenticated;
set local request.jwt.claims = '{"sub":"a6000000-0000-4000-8000-000000000001","role":"authenticated"}';
select public.create_group_chat('f6000000-0000-4000-8000-0000000000aa', 'Solo Group', array[]::uuid[]);
select lives_ok($$select public.delete_my_account()$$, 'An account can delete itself');
reset role;

select is(
  (select count(*) from auth.users where id = 'a6000000-0000-4000-8000-000000000001'),
  0::bigint, 'Deleting the account removes the auth user'
);
select is(
  (select count(*) from public.chat_members where user_id = 'a6000000-0000-4000-8000-000000000001'),
  0::bigint, 'Deleting the account removes every membership'
);
select is(
  (select count(*) from public.chats where id = 'f6000000-0000-4000-8000-0000000000aa'),
  0::bigint, 'A chat left with no members is deleted'
);
select is(
  (select count(*) from public.chats where id = 'f6000000-0000-4000-8000-000000000001'),
  1::bigint, 'A chat that still has another member survives'
);

select * from finish();
rollback;
