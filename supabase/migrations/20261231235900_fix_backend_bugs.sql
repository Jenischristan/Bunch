-- Corrective migration fixing verified backend security, privacy, data-integrity,
-- contact-linking, poll-serialization, and push-dispatch bugs.

-- ---------------------------------------------------------------------------
-- 1. Privacy: fix inverted "My contacts" check in private.can_view_profile_field
--    Previously checked c.owner_id = v_me AND c.contact_id = p_owner, letting any
--    stranger unlock another user's "My contacts"-only fields simply by saving them.
-- ---------------------------------------------------------------------------
create or replace function private.can_view_profile_field(p_owner uuid, p_setting text)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_privacy text;
  v_me uuid := (select auth.uid());
begin
  if p_owner = v_me then
    return true;
  end if;

  select case p_setting
      when 'photo' then coalesce(s.photo_privacy, 'My contacts')
      when 'online' then coalesce(s.online_privacy, 'Everyone')
      when 'seen' then coalesce(s.seen_privacy, 'My contacts')
      when 'about' then coalesce(s.about_privacy, 'Everyone')
      else 'Everyone'
    end
  into v_privacy
  from public.user_settings s
  where s.user_id = p_owner;

  if v_privacy is null then
    v_privacy := case
      when p_setting = 'photo' then 'My contacts'
      when p_setting = 'seen' then 'My contacts'
      else 'Everyone'
    end;
  end if;
  if v_privacy = 'Nobody' then
    return false;
  end if;
  if v_privacy = 'Everyone' then
    return true;
  end if;

  -- 'My contacts': the profile owner must have saved the viewer as a contact.
  -- For online/seen, keep symmetric visibility for users who share a chat.
  return exists (
    select 1 from public.contacts c
    where c.owner_id = p_owner and c.contact_id = v_me
  ) or (
    p_setting in ('online', 'seen')
    and exists (
      select 1
      from public.chat_members mine
      join public.chat_members theirs on theirs.chat_id = mine.chat_id
      where mine.user_id = v_me and theirs.user_id = p_owner
    )
  );
end;
$$;

revoke all on function private.can_view_profile_field(uuid, text) from public, anon, authenticated;
grant execute on function private.can_view_profile_field(uuid, text) to authenticated;

-- ---------------------------------------------------------------------------
-- 2. Privacy: stop leaking raw phone & dob in visible_profiles_for_me and
--    lookup_profile; return '' for hidden bio and deterministic ordering.
-- ---------------------------------------------------------------------------
create or replace function private.can_view_personal_info(p_owner uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select p_owner = (select auth.uid())
    or exists (
      select 1 from public.contacts c
      where c.owner_id = p_owner and c.contact_id = (select auth.uid())
    );
$$;

revoke all on function private.can_view_personal_info(uuid) from public, anon, authenticated;
grant execute on function private.can_view_personal_info(uuid) to authenticated;

create or replace function private.visible_profiles_for_me()
returns table (
  id uuid,
  phone text,
  first_name text,
  last_name text,
  full_name text,
  username text,
  dob date,
  bio text,
  avatar_url text,
  created_at timestamptz,
  updated_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    p.id,
    case when private.can_view_personal_info(p.id) then p.phone else null end,
    p.first_name,
    p.last_name,
    p.full_name,
    p.username,
    case when private.can_view_personal_info(p.id) then p.dob else null end,
    case when private.can_view_bio(p.id) then p.bio else '' end,
    case when private.can_view_avatar(p.id) then p.avatar_url else null end,
    p.created_at,
    p.updated_at
  from public.profiles p
  where private.can_view_profile(p.id);
$$;

revoke all on function private.visible_profiles_for_me() from public, anon, authenticated;
grant execute on function private.visible_profiles_for_me() to authenticated;

create or replace function public.lookup_profile(p_query text)
returns table (
  id uuid,
  full_name text,
  username text,
  phone text,
  avatar_url text,
  bio text,
  dob date
)
language sql
stable
security definer
set search_path = ''
as $$
  with q as (
    select
      lower(ltrim(trim(coalesce(p_query, '')), '@')) as uname,
      regexp_replace(coalesce(p_query, ''), '\D', '', 'g') as digits
  )
  select
    p.id,
    p.full_name,
    p.username,
    case when private.can_view_personal_info(p.id) then p.phone else null end,
    case when private.can_view_avatar(p.id) then p.avatar_url else null end,
    case when private.can_view_bio(p.id) then p.bio else '' end,
    case when private.can_view_personal_info(p.id) then p.dob else null end
  from public.profiles p, q
  where p.username = q.uname
     or (
       length(q.digits) >= 10
       and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
     )
  order by (p.username = q.uname) desc, p.created_at asc
  limit 1;
$$;

revoke all on function public.lookup_profile(text) from public, anon, authenticated;
grant execute on function public.lookup_profile(text) to authenticated;

-- Remove raw public.profiles from supabase_realtime so unmasked rows never broadcast.
do $$
begin
  if exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'profiles'
  ) then
    alter publication supabase_realtime drop table public.profiles;
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- 3. Account/profile integrity: disallow direct phone spoofing in
--    update_my_profile, prefer verified auth phone in handle_new_user, and
--    auto-link any saved contacts whose phone matches the newly signed-up user.
-- ---------------------------------------------------------------------------
create or replace function public.update_my_profile(p_updates jsonb)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_username text;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if p_updates ? 'username' then
    v_username := lower(coalesce(p_updates ->> 'username', ''));
    if v_username !~ '^[a-z0-9_]{3,20}$'
       or exists (select 1 from public.profiles p where p.username = v_username and p.id <> v_me) then
      raise exception 'That username is taken';
    end if;
  end if;

  -- Note: phone updates must go through public.change_my_phone().
  update public.profiles p
  set
    first_name = case when p_updates ? 'first_name' then coalesce(p_updates ->> 'first_name', '') else p.first_name end,
    last_name = case when p_updates ? 'last_name' then coalesce(p_updates ->> 'last_name', '') else p.last_name end,
    full_name = case when p_updates ? 'full_name' then coalesce(nullif(p_updates ->> 'full_name', ''), p.full_name) else p.full_name end,
    username = case when p_updates ? 'username' then v_username else p.username end,
    dob = case when p_updates ? 'dob' then nullif(p_updates ->> 'dob', '')::date else p.dob end,
    bio = case when p_updates ? 'bio' then coalesce(p_updates ->> 'bio', '') else p.bio end,
    avatar_url = case when p_updates ? 'avatar_url' then nullif(p_updates ->> 'avatar_url', '') else p.avatar_url end
  where p.id = v_me;
end;
$$;

revoke all on function public.update_my_profile(jsonb) from public, anon, authenticated;
grant execute on function public.update_my_profile(jsonb) to authenticated;

create or replace function private.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_meta jsonb := coalesce(new.raw_user_meta_data, '{}'::jsonb);
  v_first text := coalesce(v_meta ->> 'first_name', '');
  v_last text := coalesce(v_meta ->> 'last_name', '');
  v_full text := coalesce(
    nullif(v_meta ->> 'full_name', ''),
    nullif(trim(v_first || ' ' || v_last), ''),
    'User'
  );
  v_base_username text := lower(coalesce(nullif(v_meta ->> 'username', ''), 'user_' || substr(replace(new.id::text, '-', ''), 1, 8)));
  v_username text;
  -- Prefer the authoritative auth.users.phone over client-supplied metadata.
  v_phone text := coalesce(
    case when new.phone is not null and new.phone <> '' then '+' || ltrim(new.phone, '+') else null end,
    nullif(v_meta ->> 'phone', '')
  );
  v_phone_digits text := regexp_replace(coalesce(v_phone, ''), '\D', '', 'g');
  v_dob date;
  v_recovery_salt text := nullif(v_meta ->> 'recovery_salt', '');
  v_recovery_hash text := nullif(v_meta ->> 'recovery_hash', '');
begin
  if v_base_username !~ '^[a-z0-9_]{3,20}$' then
    v_base_username := 'user_' || substr(replace(new.id::text, '-', ''), 1, 12);
  end if;
  v_username := v_base_username;
  if exists (select 1 from public.profiles p where p.username = v_username) then
    v_username := substr(v_base_username, 1, 14) || '_' || substr(replace(new.id::text, '-', ''), 1, 4);
  end if;
  begin
    v_dob := (v_meta ->> 'dob')::date;
  exception when others then
    v_dob := null;
  end;

  insert into public.profiles (id, phone, first_name, last_name, full_name, username, dob, bio, avatar_url)
  values (
    new.id,
    v_phone,
    v_first,
    v_last,
    v_full,
    v_username,
    v_dob,
    coalesce(v_meta ->> 'bio', ''),
    nullif(v_meta ->> 'avatar_url', '')
  );

  insert into public.user_settings (user_id) values (new.id);

  if v_recovery_salt is not null and v_recovery_hash is not null then
    insert into private.recovery_codes (user_id, salt, code_hash)
    values (new.id, v_recovery_salt, v_recovery_hash);
  end if;

  -- Link any pre-saved contacts that match this new user's exact normalized phone.
  if length(v_phone_digits) >= 10 then
    begin
      update public.contacts c
      set contact_id = new.id
      where c.contact_id is null
        and c.owner_id <> new.id
        and length(regexp_replace(coalesce(c.phone, ''), '\D', '', 'g')) >= 10
        and regexp_replace(coalesce(c.phone, ''), '\D', '', 'g') = v_phone_digits
        and not exists (
          select 1 from public.contacts dup
          where dup.owner_id = c.owner_id and dup.contact_id = new.id
        );
    exception when unique_violation then
      null;
    end;
  end if;

  insert into public.user_devices (user_id, device_key, name, subtitle)
  values (new.id, 'this_phone', 'This phone', 'Android app · active now')
  on conflict (user_id, device_key) do nothing;

  return new;
end;
$$;

revoke all on function private.handle_new_user() from public, anon, authenticated;

-- Keep shared conversation history intact when a user deletes their account;
-- messages.sender_id uses ON DELETE SET NULL so other participants retain context.
create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  delete from public.message_reactions where user_id = v_me;
  delete from public.deleted_messages where user_id = v_me;
  delete from public.chat_members where user_id = v_me;
  delete from public.chats c
  where not exists (select 1 from public.chat_members cm where cm.chat_id = c.id);
  delete from auth.users where id = v_me;
end;
$$;

revoke all on function public.delete_my_account() from public, anon, authenticated;
grant execute on function public.delete_my_account() to authenticated;

-- ---------------------------------------------------------------------------
-- 4. Recovery codes: use cryptographically random salt on rotate and redeem
--    instead of predictable phone-derived or reused salts.
-- ---------------------------------------------------------------------------
create or replace function public.redeem_recovery_code(
  p_phone text,
  p_code text,
  p_new_password text
)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid;
  v_row private.recovery_codes%rowtype;
  v_code text := upper(regexp_replace(coalesce(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
  v_hash text;
  v_new_code text;
  v_new_salt text;
begin
  if length(coalesce(p_new_password, '')) < 8 then
    raise exception 'Password needs 8 or more characters.';
  end if;
  select u.id into v_uid from auth.users u
  where u.phone = regexp_replace(coalesce(p_phone, ''), '\D', '', 'g');
  if v_uid is null then
    raise exception 'That recovery code doesn’t match.';
  end if;
  select * into v_row from private.recovery_codes where user_id = v_uid for update;
  if not found then
    raise exception 'That recovery code doesn’t match.';
  end if;
  v_hash := encode(extensions.digest(convert_to(v_row.salt || v_code, 'UTF8'), 'sha256'), 'hex');
  if v_hash <> v_row.code_hash then
    raise exception 'That recovery code doesn’t match.';
  end if;

  update auth.users
  set encrypted_password = extensions.crypt(p_new_password, extensions.gen_salt('bf')),
      updated_at = now()
  where id = v_uid;

  delete from auth.sessions where user_id = v_uid;

  v_new_code := private.generate_recovery_code();
  v_new_salt := encode(extensions.gen_random_bytes(16), 'hex');
  update private.recovery_codes
  set salt = v_new_salt,
      code_hash = encode(extensions.digest(convert_to(v_new_salt || v_new_code, 'UTF8'), 'sha256'), 'hex'),
      updated_at = now()
  where user_id = v_uid;

  return v_new_code;
end;
$$;

create or replace function public.rotate_recovery_code()
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_salt text;
  v_code text;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  v_salt := encode(extensions.gen_random_bytes(16), 'hex');
  v_code := private.generate_recovery_code();
  insert into private.recovery_codes (user_id, salt, code_hash)
  values (
    v_me,
    v_salt,
    encode(extensions.digest(convert_to(v_salt || v_code, 'UTF8'), 'sha256'), 'hex')
  )
  on conflict (user_id) do update
  set salt = excluded.salt, code_hash = excluded.code_hash, updated_at = now();
  return v_code;
end;
$$;

revoke all on function public.redeem_recovery_code(text, text, text) from public, anon, authenticated;
grant execute on function public.redeem_recovery_code(text, text, text) to anon, authenticated;
revoke all on function public.rotate_recovery_code() from public, anon, authenticated;
grant execute on function public.rotate_recovery_code() to authenticated;

-- ---------------------------------------------------------------------------
-- 5. Chats & messages:
--    - Prevent add_chat_members from turning a 1:1 direct chat into a group.
--    - Check can_access_message in toggle_pinned_message (respect cleared_at/deleted).
--    - Fix mark_chat_unread when p_count exceeds visible messages or chat cleared.
--    - Fix vote_poll key mismatch (camelCase allowRevote/allowMultiple vs snake_case).
--    - Revoke direct client writes to messages.status and chat_members.last_read_at.
-- ---------------------------------------------------------------------------
create or replace function public.add_chat_members(p_chat_id uuid, p_user_ids uuid[])
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_actor text;
  v_new_ids uuid[];
begin
  if v_me is null or not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can add members' using errcode = '42501';
  end if;
  if not exists (select 1 from public.chats c where c.id = p_chat_id and c.kind = 'group') then
    raise exception 'Members can only be added to group chats';
  end if;

  select array_agg(s.uid)
  into v_new_ids
  from (select distinct unnest(coalesce(p_user_ids, '{}'::uuid[])) as uid) s
  where s.uid is not null
    and s.uid <> v_me
    and exists (select 1 from public.profiles p where p.id = s.uid)
    and not exists (
      select 1 from public.chat_members cm
      where cm.chat_id = p_chat_id and cm.user_id = s.uid
    );
  if v_new_ids is null or cardinality(v_new_ids) = 0 then
    return;
  end if;

  insert into public.chat_members (chat_id, user_id, role)
  select p_chat_id, uid, 'member' from unnest(v_new_ids) as uid
  on conflict (chat_id, user_id) do nothing;

  select full_name into v_actor from public.profiles where id = v_me;
  v_actor := coalesce(nullif(v_actor, ''), 'Someone');

  insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
  select
    p_chat_id,
    null,
    v_actor || ' added ' || coalesce(nullif(p.full_name, ''), p.username, 'a member'),
    'system',
    'delivered',
    clock_timestamp() + (row_number() over () * interval '1 millisecond')
  from unnest(v_new_ids) as uid
  join public.profiles p on p.id = uid;
end;
$$;

revoke all on function public.add_chat_members(uuid, uuid[]) from public, anon, authenticated;
grant execute on function public.add_chat_members(uuid, uuid[]) to authenticated;

create or replace function public.toggle_pinned_message(p_message_id uuid, p_pinned boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_chat_id uuid;
begin
  if auth.uid() is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  select chat_id into v_chat_id from public.messages where id = p_message_id;
  if v_chat_id is null then
    raise exception 'Message not found';
  end if;
  if not private.can_access_message(p_message_id) then
    raise exception 'Not allowed' using errcode = '42501';
  end if;
  if p_pinned then
    update public.messages set pinned = false where chat_id = v_chat_id and pinned = true and id <> p_message_id;
  end if;
  update public.messages set pinned = p_pinned where id = p_message_id;
end;
$$;

revoke all on function public.toggle_pinned_message(uuid, boolean) from public, anon, authenticated;
grant execute on function public.toggle_pinned_message(uuid, boolean) to authenticated;

create or replace function public.mark_chat_unread(p_chat_id uuid, p_count int default 1)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_cleared timestamptz;
  v_target timestamptz;
begin
  if v_me is null or not private.is_chat_member(p_chat_id) then
    raise exception 'Not a member of this chat' using errcode = '42501';
  end if;

  select cm.cleared_at into v_cleared
  from public.chat_members cm
  where cm.chat_id = p_chat_id and cm.user_id = v_me;

  select m.created_at - interval '1 millisecond'
  into v_target
  from public.messages m
  where m.chat_id = p_chat_id
    and (v_cleared is null or m.created_at > v_cleared)
    and not exists (
      select 1 from public.deleted_messages dm
      where dm.user_id = v_me and dm.message_id = m.id
    )
  order by m.created_at desc
  offset greatest(coalesce(p_count, 1), 1) - 1
  limit 1;

  if v_target is null then
    -- Fall back to just before the oldest visible message instead of nulling last_read_at.
    select m.created_at - interval '1 millisecond'
    into v_target
    from public.messages m
    where m.chat_id = p_chat_id
      and (v_cleared is null or m.created_at > v_cleared)
      and not exists (
        select 1 from public.deleted_messages dm
        where dm.user_id = v_me and dm.message_id = m.id
      )
    order by m.created_at asc
    limit 1;
  end if;

  update public.chat_members
  set last_read_at = coalesce(v_target, v_cleared, last_read_at)
  where chat_id = p_chat_id and user_id = v_me;
end;
$$;

revoke all on function public.mark_chat_unread(uuid, int) from public, anon, authenticated;
grant execute on function public.mark_chat_unread(uuid, int) to authenticated;

-- Android client serializes camelCase keys (allowRevote, allowMultiple); accept
-- both camelCase and snake_case so server-side poll rules are always enforced.
create or replace function public.vote_poll(p_message_id uuid, p_option_id text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_me_text text := auth.uid()::text;
  v_msg public.messages%rowtype;
  v_poll jsonb;
  v_options jsonb;
  v_new_options jsonb := '[]'::jsonb;
  v_opt jsonb;
  v_voters jsonb;
  v_already_this boolean;
  v_already_any boolean;
  v_found boolean;
  v_allow_revote boolean;
  v_allow_multi boolean;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  select * into v_msg from public.messages where id = p_message_id for update;
  if not found then
    raise exception 'Message not found';
  end if;
  if not private.can_access_message(p_message_id) then
    raise exception 'Not allowed' using errcode = '42501';
  end if;
  if v_msg.kind <> 'poll' or v_msg.poll is null then
    raise exception 'Not a poll';
  end if;
  v_poll := v_msg.poll;
  v_options := v_poll -> 'options';
  v_allow_revote := coalesce(
    (v_poll ->> 'allowRevote')::boolean,
    (v_poll ->> 'allow_revote')::boolean,
    true
  );
  v_allow_multi := coalesce(
    (v_poll ->> 'allowMultiple')::boolean,
    (v_poll ->> 'allow_multiple')::boolean,
    false
  );

  select
    exists (select 1 from jsonb_array_elements(v_options) e where e ->> 'id' = p_option_id and (e -> 'voters') ? v_me_text),
    exists (select 1 from jsonb_array_elements(v_options) e where (e -> 'voters') ? v_me_text),
    exists (select 1 from jsonb_array_elements(v_options) e where e ->> 'id' = p_option_id)
  into v_already_this, v_already_any, v_found;

  if not v_found then
    raise exception 'Option not found';
  end if;
  if not v_allow_revote and v_already_this then
    raise exception 'Your vote is locked';
  end if;
  if not v_allow_revote and not v_allow_multi and v_already_any and not v_already_this then
    raise exception 'Revoting is turned off for this poll';
  end if;

  for v_opt in select value from jsonb_array_elements(v_options) loop
    v_voters := coalesce(v_opt -> 'voters', '[]'::jsonb);
    if v_opt ->> 'id' = p_option_id then
      if v_voters ? v_me_text then
        v_voters := v_voters - v_me_text;
      else
        v_voters := v_voters || jsonb_build_array(v_me_text);
      end if;
    elsif not v_allow_multi then
      v_voters := v_voters - v_me_text;
    end if;
    v_new_options := v_new_options || jsonb_build_array(jsonb_set(v_opt, '{voters}', v_voters, true));
  end loop;

  update public.messages
  set poll = jsonb_set(v_poll, '{options}', v_new_options, true)
  where id = p_message_id;

  return jsonb_set(v_poll, '{options}', v_new_options, true);
end;
$$;

revoke all on function public.vote_poll(uuid, text) from public, anon, authenticated;
grant execute on function public.vote_poll(uuid, text) to authenticated;

revoke update (status) on table public.messages from authenticated;
revoke update (last_read_at) on table public.chat_members from authenticated;

-- ---------------------------------------------------------------------------
-- 6. Security alerts RLS: require a non-null registered device key before
--    exposing device-scoped security alerts or verification prompts.
-- ---------------------------------------------------------------------------
drop policy if exists support_messages_select_own on public.support_messages;
create policy support_messages_select_own on public.support_messages
  for select to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') not in ('new_device_login', 'device_verification_prompt')
      or (
        coalesce(meta ->> 'kind', '') = 'new_device_login'
        and private.current_device_key() is not null
        and coalesce(meta ->> 'excluded_device_key', '') <> private.current_device_key()
      )
      or (
        coalesce(meta ->> 'kind', '') = 'device_verification_prompt'
        and private.current_device_key() is not null
        and coalesce(meta ->> 'device_key', '') = private.current_device_key()
      )
    )
  );

drop policy if exists support_messages_delete_own on public.support_messages;
create policy support_messages_delete_own on public.support_messages
  for delete to authenticated
  using (
    user_id = (select auth.uid())
    and (
      coalesce(meta ->> 'kind', '') not in ('new_device_login', 'device_verification_prompt')
      or (
        coalesce(meta ->> 'kind', '') = 'new_device_login'
        and private.current_device_key() is not null
        and coalesce(meta ->> 'excluded_device_key', '') <> private.current_device_key()
      )
      or (
        coalesce(meta ->> 'kind', '') = 'device_verification_prompt'
        and private.current_device_key() is not null
        and coalesce(meta ->> 'device_key', '') = private.current_device_key()
      )
    )
  );

-- ---------------------------------------------------------------------------
-- 7. Push notification pipeline:
--    - Remove dead c.kind = 'support' references.
--    - Skip system messages and deleted messages.
--    - Match user_blocks by profile_id OR case-insensitive name even when
--      sender_id is present (client blocks may omit profile_id).
--    - Allow 'processing' state + atomic claim_push_jobs() RPC (FOR UPDATE SKIP LOCKED).
--    - Fix unique key to include user_id.
--    - Guard dispatch_push_notifications() if pg_net is absent so message inserts
--      never fail on environments without pg_net.
--    - Revoke direct EXECUTE on trigger functions from public/anon/authenticated.
--    - Add missing FK indexes.
-- ---------------------------------------------------------------------------
alter table public.push_notification_jobs
  drop constraint if exists push_notification_jobs_status_check;
alter table public.push_notification_jobs
  add constraint push_notification_jobs_status_check
  check (status in ('pending', 'processing', 'sent', 'failed'));

alter table public.push_notification_jobs
  add column if not exists locked_at timestamptz;

alter table public.push_notification_jobs
  drop constraint if exists push_notification_jobs_message_id_device_key_key;

create unique index if not exists push_notification_jobs_message_user_device_unique
  on public.push_notification_jobs (message_id, user_id, device_key)
  where message_id is not null;

create index if not exists deleted_messages_message_id_idx
  on public.deleted_messages (message_id);
create index if not exists push_notification_jobs_user_id_idx
  on public.push_notification_jobs (user_id);
create index if not exists push_notification_jobs_support_message_id_idx
  on public.push_notification_jobs (support_message_id)
  where support_message_id is not null;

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
      when c.kind = 'group' then coalesce(nullif(c.name, ''), 'Group chat')
      else coalesce(nullif(sp.full_name, ''), 'New message')
    end as title,
    left(
      case
        when c.kind = 'group' and coalesce(sp.full_name, '') <> '' then
          sp.full_name || ': ' || coalesce(
            nullif(m.body, ''),
            case when m.file is not null then 'Sent an attachment' else 'New message' end
          )
        else coalesce(
          nullif(m.body, ''),
          case when m.file is not null then 'Sent an attachment' else 'New message' end
        )
      end,
      240
    ) as body,
    coalesce(sp.full_name, '') as sender_name,
    c.kind = 'group' as is_group,
    false as is_support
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
    and coalesce(m.kind, 'text') <> 'system'
    and not exists (
      select 1 from public.deleted_messages dm
      where dm.user_id = cm.user_id and dm.message_id = m.id
    )
    and not exists (
      select 1 from public.user_blocks b
      where b.owner_id = cm.user_id
        and (
          (b.profile_id is not null and b.profile_id = m.sender_id)
          or (coalesce(sp.full_name, '') <> '' and lower(b.name) = lower(sp.full_name))
          or (coalesce(sp.username, '') <> '' and lower(b.name) = lower(sp.username))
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
  if coalesce(new.kind, 'text') = 'system' then
    return new;
  end if;
  insert into public.push_notification_jobs
    (message_id, chat_id, user_id, device_key, fcm_token, title, body, sender_name, is_group, is_support)
  select
    r.message_id, r.chat_id, r.user_id, r.device_key, r.fcm_token,
    r.title, r.body, r.sender_name, r.is_group, r.is_support
  from public.push_recipients_for_message(new.id) r
  on conflict (message_id, user_id, device_key) where message_id is not null do nothing;
  return new;
end;
$$;

create or replace function public.claim_push_jobs(p_limit int default 100)
returns setof public.push_notification_jobs
language plpgsql
security definer
set search_path = ''
as $$
begin
  -- Reclaim jobs stuck in processing for over 5 minutes.
  update public.push_notification_jobs
  set status = 'pending', locked_at = null
  where status = 'processing'
    and locked_at < now() - interval '5 minutes';

  -- Prune old completed/failed rows so the outbox stays bounded.
  delete from public.push_notification_jobs
  where status in ('sent', 'failed')
    and coalesce(sent_at, created_at) < now() - interval '14 days';

  return query
  with picked as (
    select id
    from public.push_notification_jobs
    where status = 'pending'
    order by created_at asc
    limit greatest(1, least(coalesce(p_limit, 100), 200))
    for update skip locked
  )
  update public.push_notification_jobs j
  set status = 'processing', locked_at = now()
  from picked
  where j.id = picked.id
  returning j.*;
end;
$$;

revoke all on function public.claim_push_jobs(int) from public, anon, authenticated;
grant execute on function public.claim_push_jobs(int) to service_role;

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
  if to_regprocedure('net.http_post(text,jsonb,jsonb,jsonb,integer)') is null then
    return new;
  end if;

  begin
    perform net.http_post(
      url => v_url,
      headers => jsonb_build_object('Content-Type', 'application/json') ||
        case when v_key is not null then jsonb_build_object('Authorization', 'Bearer ' || v_key) else '{}'::jsonb end,
      body => jsonb_build_object('source', 'push_notification_jobs'),
      timeout_milliseconds => 10000
    );
  exception when others then
    null;
  end;
  return new;
end;
$$;

revoke all on function public.queue_push_notifications() from public, anon, authenticated;
revoke all on function public.queue_security_alert_push_notifications() from public, anon, authenticated;
revoke all on function public.dispatch_push_notifications() from public, anon, authenticated;
revoke all on function public.trust_device_from_support_yes() from public, anon, authenticated;
