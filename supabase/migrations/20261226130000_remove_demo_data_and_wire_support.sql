-- Remove all demo users/chats/messages/contacts/devices and the fake support bot.
-- Add real, user-owned persistence for support conversations, feedback and reports.

-- ---------------------------------------------------------------------------
-- Stop bootstrapping a fake support chat and auto-replies for new accounts.
-- ---------------------------------------------------------------------------

drop trigger if exists messages_support_auto_reply on public.messages;
drop function if exists private.auto_reply_support();

create or replace function private.can_view_profile(p_profile_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select
    p_profile_id = (select auth.uid())
    or exists (
      select 1
      from public.chat_members mine
      join public.chat_members theirs on theirs.chat_id = mine.chat_id
      where mine.user_id = (select auth.uid()) and theirs.user_id = p_profile_id
    )
    or exists (
      select 1 from public.contacts c
      where c.owner_id = (select auth.uid()) and c.contact_id = p_profile_id
    );
$$;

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
  v_phone text := coalesce(
    nullif(v_meta ->> 'phone', ''),
    case when new.phone is not null then '+' || new.phone else null end
  );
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

  insert into public.user_devices (user_id, device_key, name, subtitle)
  values (new.id, 'this_phone', 'This phone', 'Android app · active now')
  on conflict (user_id, device_key) do nothing;

  return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- Chats are only direct or group; no synthetic support user/profile/chat.
-- ---------------------------------------------------------------------------

delete from public.chats where kind = 'support';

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
  select p.id, p.full_name, p.username, p.phone, p.avatar_url, p.bio, p.dob
  from public.profiles p, q
  where p.username = q.uname
     or (
       length(q.digits) >= 10
       and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
     )
  limit 1;
$$;

alter table public.chats drop constraint if exists chats_kind_check;
alter table public.chats add constraint chats_kind_check check (kind in ('direct', 'group'));
alter table public.profiles drop column if exists is_support;

-- ---------------------------------------------------------------------------
-- Real support / feedback / report persistence, owned by the signed-in user.
-- ---------------------------------------------------------------------------

create table public.support_messages (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  thread text not null default 'support' check (thread in ('support', 'feedback', 'report')),
  body text not null check (char_length(body) between 1 and 4000),
  meta jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create index support_messages_user_created_idx on public.support_messages (user_id, created_at);

alter table public.support_messages enable row level security;
revoke all on table public.support_messages from anon, authenticated;
grant select, insert, delete on table public.support_messages to authenticated;

create policy support_messages_select_own on public.support_messages
  for select to authenticated
  using (user_id = (select auth.uid()));

create policy support_messages_insert_own on public.support_messages
  for insert to authenticated
  with check (user_id = (select auth.uid()));

create policy support_messages_delete_own on public.support_messages
  for delete to authenticated
  using (user_id = (select auth.uid()));

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'support_messages'
  ) then
    alter publication supabase_realtime add table public.support_messages;
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- Wipe demo accounts and all demo-generated workspace rows.
-- ---------------------------------------------------------------------------

delete from auth.users
where id in (
  select private.seed_uuid('user:' || k)
  from unnest(array[
    'support', 'jenis', 'ananya', 'priya', 'mum', 'karthik', 'rohit', 'divya', 'arjun'
  ]) as k
);

-- Delete the caller's messages, reactions and memberships, and any chats that
-- become empty, before deleting auth.users (which cascades profiles/contacts/etc.).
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
  delete from public.messages where sender_id = v_me;
  delete from public.chat_members where user_id = v_me;
  delete from public.chats c
  where not exists (select 1 from public.chat_members cm where cm.chat_id = c.id);
  delete from auth.users where id = v_me;
end;
$$;

-- CREATE OR REPLACE resets ACLs on replaced functions; restore the least-privilege grants.
revoke all on function public.lookup_profile(text) from public, anon, authenticated;
grant execute on function public.lookup_profile(text) to authenticated;
revoke all on function public.delete_my_account() from public, anon, authenticated;
grant execute on function public.delete_my_account() to authenticated;

truncate table public.message_reactions, public.messages, public.chat_members,
  public.chats, public.contacts, public.user_devices, public.user_blocks,
  public.user_settings, public.support_messages, public.profiles
cascade;

drop function if exists private.seed_uuid(text);
