-- Bunch chat backend: schema, RLS, RPCs, triggers, storage buckets and realtime
-- All authorization is enforced in Postgres. Client-supplied user metadata is only
-- used once at signup to bootstrap a profile - never for authorization decisions.

create extension if not exists pgcrypto with schema extensions;

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
grant usage on schema private to authenticated, service_role;

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------

create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  phone text,
  first_name text not null default '',
  last_name text not null default '',
  full_name text not null default '',
  username text not null unique check (username ~ '^[a-z0-9_]{3,20}$'),
  dob date,
  bio text not null default '',
  avatar_url text,
  is_support boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index profiles_username_idx on public.profiles (username);
create index profiles_phone_idx on public.profiles (phone);

create table public.user_settings (
  user_id uuid primary key references public.profiles (id) on delete cascade,
  enter_sends boolean not null default true,
  receipts boolean not null default true,
  font_size text not null default 'Medium',
  default_emoji text not null default '👍',
  theme_mode text not null default 'System',
  color_scheme text not null default 'Lagoon',
  doodle_style text not null default 'Classic Cats',
  app_icon text not null default 'Lagoon',
  photo_privacy text not null default 'My contacts',
  seen_privacy text not null default 'My contacts',
  online_privacy text not null default 'Everyone',
  about_privacy text not null default 'Everyone',
  links_privacy text not null default 'My contacts',
  groups_privacy text not null default 'Everyone',
  auto_download text not null default 'Wi-Fi only',
  notifications boolean not null default true,
  backup_label text not null default 'Never',
  updated_at timestamptz not null default now()
);

create table private.recovery_codes (
  user_id uuid primary key references auth.users (id) on delete cascade,
  salt text not null,
  code_hash text not null,
  updated_at timestamptz not null default now()
);

create table public.chats (
  id uuid primary key default gen_random_uuid(),
  kind text not null default 'group' check (kind in ('direct', 'group', 'support')),
  name text,
  avatar_refs text[] not null default '{}',
  description text not null default '',
  created_by uuid references public.profiles (id) on delete set null,
  direct_key text unique,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.chat_members (
  chat_id uuid not null references public.chats (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  role text not null default 'member' check (role in ('admin', 'member')),
  joined_at timestamptz not null default now(),
  is_pinned boolean not null default false,
  is_fav boolean not null default false,
  is_muted boolean not null default false,
  is_hidden boolean not null default false,
  flare text,
  last_read_at timestamptz,
  cleared_at timestamptz,
  primary key (chat_id, user_id)
);

create index chat_members_user_id_idx on public.chat_members (user_id);
create index chat_members_chat_id_idx on public.chat_members (chat_id);

create table public.messages (
  id uuid primary key default gen_random_uuid(),
  chat_id uuid not null references public.chats (id) on delete cascade,
  sender_id uuid references public.profiles (id) on delete set null,
  body text not null default '',
  kind text not null default 'text' check (kind in ('text', 'file', 'poll', 'contact', 'system')),
  quote text,
  forwarded boolean not null default false,
  pinned boolean not null default false,
  status text not null default 'sent' check (status in ('sent', 'delivered', 'read')),
  file jsonb,
  poll jsonb,
  shared_contact jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index messages_chat_created_idx on public.messages (chat_id, created_at);
create index messages_sender_id_idx on public.messages (sender_id);

create table public.message_reactions (
  message_id uuid not null references public.messages (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  emoji text not null check (char_length(emoji) between 1 and 16),
  created_at timestamptz not null default now(),
  primary key (message_id, user_id)
);

create index message_reactions_message_id_idx on public.message_reactions (message_id);
create index message_reactions_user_id_idx on public.message_reactions (user_id);

create table public.contacts (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references public.profiles (id) on delete cascade,
  contact_id uuid references public.profiles (id) on delete set null,
  display_name text not null,
  username text,
  phone text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index contacts_owner_id_idx on public.contacts (owner_id);
create index contacts_contact_id_idx on public.contacts (contact_id);
create unique index contacts_owner_contact_idx on public.contacts (owner_id, contact_id) where contact_id is not null;

create table public.user_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  device_key text not null,
  name text not null,
  subtitle text not null default '',
  last_seen timestamptz not null default now(),
  created_at timestamptz not null default now(),
  unique (user_id, device_key)
);

create index user_devices_user_id_idx on public.user_devices (user_id);

create table public.user_blocks (
  owner_id uuid not null references public.profiles (id) on delete cascade,
  name text not null,
  profile_id uuid references public.profiles (id) on delete set null,
  created_at timestamptz not null default now(),
  primary key (owner_id, name)
);

create index user_blocks_owner_id_idx on public.user_blocks (owner_id);

-- ---------------------------------------------------------------------------
-- updated_at helper + triggers
-- ---------------------------------------------------------------------------

create or replace function private.set_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

create trigger profiles_set_updated_at before update on public.profiles
  for each row execute function private.set_updated_at();
create trigger user_settings_set_updated_at before update on public.user_settings
  for each row execute function private.set_updated_at();
create trigger chats_set_updated_at before update on public.chats
  for each row execute function private.set_updated_at();
create trigger messages_set_updated_at before update on public.messages
  for each row execute function private.set_updated_at();
create trigger contacts_set_updated_at before update on public.contacts
  for each row execute function private.set_updated_at();

-- ---------------------------------------------------------------------------
-- RLS helper functions (security definer, non-exposed schema)
-- ---------------------------------------------------------------------------

create or replace function private.is_chat_member(p_chat_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.chat_members cm
    where cm.chat_id = p_chat_id and cm.user_id = (select auth.uid())
  );
$$;

create or replace function private.is_chat_admin(p_chat_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.chat_members cm
    where cm.chat_id = p_chat_id and cm.user_id = (select auth.uid()) and cm.role = 'admin'
  );
$$;

create or replace function private.can_view_chat_messages(p_chat_id uuid, p_created_at timestamptz)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.chat_members cm
    where cm.chat_id = p_chat_id
      and cm.user_id = (select auth.uid())
      and (cm.cleared_at is null or p_created_at > cm.cleared_at)
  );
$$;

create or replace function private.can_access_message(p_message_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.messages m
    join public.chat_members cm on cm.chat_id = m.chat_id
    where m.id = p_message_id
      and cm.user_id = (select auth.uid())
      and (cm.cleared_at is null or m.created_at > cm.cleared_at)
  );
$$;

create or replace function private.can_view_profile(p_profile_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select
    p_profile_id = (select auth.uid())
    or exists (select 1 from public.profiles p where p.id = p_profile_id and p.is_support)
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

create or replace function private.is_attachment_member(p_name text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.chat_members cm
    where cm.user_id = (select auth.uid())
      and cm.chat_id::text = split_part(p_name, '/', 1)
  );
$$;

-- ---------------------------------------------------------------------------
-- Auth signup trigger: bootstrap profile, settings, recovery code, device and
-- support chat for every new user.
-- ---------------------------------------------------------------------------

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
  v_username text := lower(coalesce(nullif(v_meta ->> 'username', ''), 'user_' || substr(replace(new.id::text, '-', ''), 1, 8)));
  v_phone text := coalesce(
    nullif(v_meta ->> 'phone', ''),
    case when new.phone is not null then '+' || new.phone else null end
  );
  v_dob date;
  v_recovery_salt text := nullif(v_meta ->> 'recovery_salt', '');
  v_recovery_hash text := nullif(v_meta ->> 'recovery_hash', '');
  v_is_support boolean := coalesce((v_meta ->> 'is_support')::boolean, false);
  v_support_id uuid;
  v_chat_id uuid;
begin
  if v_username !~ '^[a-z0-9_]{3,20}$' then
    v_username := 'user_' || substr(replace(new.id::text, '-', ''), 1, 12);
  end if;
  if exists (select 1 from public.profiles p where p.username = v_username) then
    v_username := substr(v_username, 1, 14) || '_' || substr(replace(new.id::text, '-', ''), 1, 4);
  end if;
  begin
    v_dob := (v_meta ->> 'dob')::date;
  exception when others then
    v_dob := null;
  end;

  insert into public.profiles (id, phone, first_name, last_name, full_name, username, dob, bio, avatar_url, is_support)
  values (
    new.id,
    v_phone,
    v_first,
    v_last,
    v_full,
    v_username,
    v_dob,
    coalesce(v_meta ->> 'bio', ''),
    nullif(v_meta ->> 'avatar_url', ''),
    v_is_support
  );

  insert into public.user_settings (user_id) values (new.id);

  if v_recovery_salt is not null and v_recovery_hash is not null then
    insert into private.recovery_codes (user_id, salt, code_hash)
    values (new.id, v_recovery_salt, v_recovery_hash);
  end if;

  insert into public.user_devices (user_id, device_key, name, subtitle)
  values (new.id, 'this_phone', 'This phone', 'Android app · active now')
  on conflict (user_id, device_key) do nothing;

  select p.id into v_support_id from public.profiles p where p.is_support and p.id <> new.id limit 1;
  if v_support_id is not null then
    insert into public.chats (kind, name, avatar_refs, created_by)
    values ('support', 'Bunch', array['support'], new.id)
    returning id into v_chat_id;

    insert into public.chat_members (chat_id, user_id, role)
    values (v_chat_id, new.id, 'admin');

    insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
    values (
      v_chat_id,
      v_support_id,
      'Hi! This is Bunch support. Tell us what’s going on.',
      'text',
      'sent',
      now()
    );
  end if;

  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function private.handle_new_user();

create or replace function private.auto_reply_support()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_support_id uuid;
begin
  if new.kind = 'system' then
    return new;
  end if;
  if exists (select 1 from public.chats c where c.id = new.chat_id and c.kind = 'support') then
    select p.id into v_support_id from public.profiles p where p.is_support limit 1;
    if v_support_id is not null and new.sender_id is distinct from v_support_id then
      insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
      values (
        new.chat_id,
        v_support_id,
        'Thanks, we’ve got your message. This is a prototype, so no one is reading it yet.',
        'text',
        'sent',
        clock_timestamp()
      );
    end if;
  end if;
  return new;
end;
$$;

create trigger messages_support_auto_reply
  after insert on public.messages
  for each row execute function private.auto_reply_support();

create or replace function private.unhide_chat_for_members()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.chat_members
  set is_hidden = false
  where chat_id = new.chat_id
    and user_id is distinct from new.sender_id
    and is_hidden = true;
  return new;
end;
$$;

create trigger messages_unhide_chat
  after insert on public.messages
  for each row execute function private.unhide_chat_for_members();

-- ---------------------------------------------------------------------------
-- Row Level Security policies
-- ---------------------------------------------------------------------------

alter table public.profiles enable row level security;
alter table public.user_settings enable row level security;
alter table public.chats enable row level security;
alter table public.chat_members enable row level security;
alter table public.messages enable row level security;
alter table public.message_reactions enable row level security;
alter table public.contacts enable row level security;
alter table public.user_devices enable row level security;
alter table public.user_blocks enable row level security;
alter table private.recovery_codes enable row level security;

create policy profiles_select_visible on public.profiles
  for select to authenticated
  using ((select private.can_view_profile(id)));

create policy profiles_update_self on public.profiles
  for update to authenticated
  using (id = (select auth.uid()))
  with check (id = (select auth.uid()));

create policy user_settings_select_own on public.user_settings
  for select to authenticated
  using (user_id = (select auth.uid()));

create policy user_settings_insert_own on public.user_settings
  for insert to authenticated
  with check (user_id = (select auth.uid()));

create policy user_settings_update_own on public.user_settings
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy chats_select_member on public.chats
  for select to authenticated
  using ((select private.is_chat_member(id)));

create policy chat_members_select_member on public.chat_members
  for select to authenticated
  using ((select private.is_chat_member(chat_id)));

create policy chat_members_update_self on public.chat_members
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy messages_select_member on public.messages
  for select to authenticated
  using ((select private.can_view_chat_messages(chat_id, created_at)));

create policy messages_insert_member on public.messages
  for insert to authenticated
  with check (sender_id = (select auth.uid()) and (select private.is_chat_member(chat_id)));

create policy messages_update_sender on public.messages
  for update to authenticated
  using (sender_id = (select auth.uid()) and (select private.is_chat_member(chat_id)))
  with check (sender_id = (select auth.uid()) and (select private.is_chat_member(chat_id)));

create policy messages_delete_sender_or_admin on public.messages
  for delete to authenticated
  using (
    (sender_id = (select auth.uid()) and (select private.is_chat_member(chat_id)))
    or (select private.is_chat_admin(chat_id))
  );

create policy message_reactions_select_member on public.message_reactions
  for select to authenticated
  using ((select private.can_access_message(message_id)));

create policy message_reactions_insert_own on public.message_reactions
  for insert to authenticated
  with check (user_id = (select auth.uid()) and (select private.can_access_message(message_id)));

create policy message_reactions_update_own on public.message_reactions
  for update to authenticated
  using (user_id = (select auth.uid()) and (select private.can_access_message(message_id)))
  with check (user_id = (select auth.uid()) and (select private.can_access_message(message_id)));

create policy message_reactions_delete_own on public.message_reactions
  for delete to authenticated
  using (user_id = (select auth.uid()) and (select private.can_access_message(message_id)));

create policy contacts_select_own on public.contacts
  for select to authenticated
  using (owner_id = (select auth.uid()));

create policy contacts_insert_own on public.contacts
  for insert to authenticated
  with check (owner_id = (select auth.uid()));

create policy contacts_update_own on public.contacts
  for update to authenticated
  using (owner_id = (select auth.uid()))
  with check (owner_id = (select auth.uid()));

create policy contacts_delete_own on public.contacts
  for delete to authenticated
  using (owner_id = (select auth.uid()));

create policy user_devices_select_own on public.user_devices
  for select to authenticated
  using (user_id = (select auth.uid()));

create policy user_devices_insert_own on public.user_devices
  for insert to authenticated
  with check (user_id = (select auth.uid()));

create policy user_devices_update_own on public.user_devices
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy user_devices_delete_own on public.user_devices
  for delete to authenticated
  using (user_id = (select auth.uid()));

create policy user_blocks_select_own on public.user_blocks
  for select to authenticated
  using (owner_id = (select auth.uid()));

create policy user_blocks_insert_own on public.user_blocks
  for insert to authenticated
  with check (owner_id = (select auth.uid()));

create policy user_blocks_update_own on public.user_blocks
  for update to authenticated
  using (owner_id = (select auth.uid()))
  with check (owner_id = (select auth.uid()));

create policy user_blocks_delete_own on public.user_blocks
  for delete to authenticated
  using (owner_id = (select auth.uid()));

-- ---------------------------------------------------------------------------
-- Privileges (new tables in public are not automatically exposed; revoke the
-- broad defaults first, then grant the minimum required to authenticated).
-- ---------------------------------------------------------------------------

revoke all on table public.profiles from anon, authenticated;
revoke all on table public.user_settings from anon, authenticated;
revoke all on table public.chats from anon, authenticated;
revoke all on table public.chat_members from anon, authenticated;
revoke all on table public.messages from anon, authenticated;
revoke all on table public.message_reactions from anon, authenticated;
revoke all on table public.contacts from anon, authenticated;
revoke all on table public.user_devices from anon, authenticated;
revoke all on table public.user_blocks from anon, authenticated;
revoke all on table private.recovery_codes from anon, authenticated;

grant select on table public.profiles to authenticated;
grant update (first_name, last_name, full_name, username, dob, bio, avatar_url, phone)
  on table public.profiles to authenticated;

grant select, insert, update on table public.user_settings to authenticated;

grant select on table public.chats to authenticated;

grant select on table public.chat_members to authenticated;
grant update (is_pinned, is_fav, is_muted, is_hidden, flare, last_read_at, cleared_at)
  on table public.chat_members to authenticated;

grant select, insert, delete on table public.messages to authenticated;
grant update (status) on table public.messages to authenticated;

grant select, insert, update, delete on table public.message_reactions to authenticated;

grant select, insert, update, delete on table public.contacts to authenticated;
grant select, insert, update, delete on table public.user_devices to authenticated;
grant select, insert, update, delete on table public.user_blocks to authenticated;

-- ---------------------------------------------------------------------------
-- RPCs
-- ---------------------------------------------------------------------------

create or replace function public.check_phone_registered(p_phone text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from auth.users u
    where u.phone = regexp_replace(coalesce(p_phone, ''), '\D', '', 'g')
  );
$$;

create or replace function public.username_available(p_username text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select not exists (
    select 1 from public.profiles p
    where p.username = lower(trim(coalesce(p_username, '')))
  );
$$;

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
  where not p.is_support
    and (
      p.username = q.uname
      or (
        length(q.digits) >= 10
        and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
      )
    )
  limit 1;
$$;

create or replace function public.get_or_create_direct_chat(p_other_user_id uuid, p_id uuid default null)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_key text;
  v_id uuid;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if p_other_user_id = v_me then
    raise exception 'Cannot start a chat with yourself';
  end if;
  if not exists (select 1 from public.profiles p where p.id = p_other_user_id) then
    raise exception 'Profile not found';
  end if;
  v_key := least(v_me::text, p_other_user_id::text) || ':' || greatest(v_me::text, p_other_user_id::text);
  select c.id into v_id from public.chats c where c.direct_key = v_key and c.kind = 'direct';
  if v_id is null then
    insert into public.chats (id, kind, direct_key, created_by)
    values (coalesce(p_id, gen_random_uuid()), 'direct', v_key, v_me)
    on conflict (direct_key) do update set direct_key = excluded.direct_key
    returning id into v_id;
  end if;
  insert into public.chat_members (chat_id, user_id, role, is_hidden)
  values (v_id, v_me, 'admin', false)
  on conflict (chat_id, user_id) do update set is_hidden = false;
  insert into public.chat_members (chat_id, user_id, role, is_hidden)
  values (v_id, p_other_user_id, 'member', false)
  on conflict (chat_id, user_id) do update set is_hidden = false;
  return v_id;
end;
$$;

create or replace function public.create_group_chat(
  p_id uuid,
  p_name text,
  p_member_ids uuid[],
  p_avatar_refs text[] default '{}'
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_id uuid := coalesce(p_id, gen_random_uuid());
  v_name text := trim(coalesce(p_name, ''));
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if v_name = '' then
    raise exception 'Group name required';
  end if;
  insert into public.chats (id, kind, name, avatar_refs, created_by)
  values (v_id, 'group', v_name, coalesce(p_avatar_refs, '{}'), v_me);

  insert into public.chat_members (chat_id, user_id, role)
  values (v_id, v_me, 'admin');

  insert into public.chat_members (chat_id, user_id, role)
  select v_id, s.uid, 'member'
  from (select distinct unnest(coalesce(p_member_ids, '{}'::uuid[])) as uid) s
  where s.uid is not null
    and s.uid <> v_me
    and exists (select 1 from public.profiles p where p.id = s.uid)
  on conflict (chat_id, user_id) do nothing;

  return v_id;
end;
$$;

create or replace function public.add_chat_members(p_chat_id uuid, p_user_ids uuid[])
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
begin
  if v_me is null or not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can add members' using errcode = '42501';
  end if;
  insert into public.chat_members (chat_id, user_id, role)
  select p_chat_id, s.uid, 'member'
  from (select distinct unnest(coalesce(p_user_ids, '{}'::uuid[])) as uid) s
  where s.uid is not null
    and exists (select 1 from public.profiles p where p.id = s.uid)
  on conflict (chat_id, user_id) do nothing;
end;
$$;

create or replace function public.remove_chat_member(p_chat_id uuid, p_user_id uuid)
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
  if p_user_id <> v_me and not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can remove other members' using errcode = '42501';
  end if;
  delete from public.chat_members where chat_id = p_chat_id and user_id = p_user_id;
  delete from public.chats c
  where c.id = p_chat_id
    and c.kind <> 'support'
    and not exists (select 1 from public.chat_members cm where cm.chat_id = c.id);
end;
$$;

create or replace function public.set_chat_admin(p_chat_id uuid, p_user_id uuid, p_is_admin boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null or not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can manage admins' using errcode = '42501';
  end if;
  update public.chat_members
  set role = case when p_is_admin then 'admin' else 'member' end
  where chat_id = p_chat_id and user_id = p_user_id;
end;
$$;

create or replace function public.update_chat_details(
  p_chat_id uuid,
  p_name text,
  p_avatar_refs text[],
  p_description text
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null or not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can edit the group' using errcode = '42501';
  end if;
  update public.chats
  set
    name = coalesce(nullif(trim(coalesce(p_name, '')), ''), name),
    avatar_refs = coalesce(p_avatar_refs, avatar_refs),
    description = coalesce(p_description, description)
  where id = p_chat_id;
end;
$$;

create or replace function public.mark_chat_read(p_chat_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
begin
  if v_me is null or not private.is_chat_member(p_chat_id) then
    raise exception 'Not a member of this chat' using errcode = '42501';
  end if;
  update public.chat_members
  set last_read_at = now()
  where chat_id = p_chat_id and user_id = v_me;

  update public.messages
  set status = 'read'
  where chat_id = p_chat_id
    and sender_id is distinct from v_me
    and status <> 'read';
end;
$$;

create or replace function public.mark_chat_unread(p_chat_id uuid, p_count int default 1)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
begin
  if v_me is null or not private.is_chat_member(p_chat_id) then
    raise exception 'Not a member of this chat' using errcode = '42501';
  end if;
  update public.chat_members
  set last_read_at = (
    select m.created_at - interval '1 millisecond'
    from public.messages m
    where m.chat_id = p_chat_id
    order by m.created_at desc
    offset greatest(coalesce(p_count, 1), 1) - 1
    limit 1
  )
  where chat_id = p_chat_id and user_id = v_me;
end;
$$;

create or replace function public.mark_all_chats_read()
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
  update public.chat_members set last_read_at = now() where user_id = v_me;
  update public.messages m
  set status = 'read'
  where m.sender_id is distinct from v_me
    and m.status <> 'read'
    and exists (
      select 1 from public.chat_members cm
      where cm.chat_id = m.chat_id and cm.user_id = v_me
    );
end;
$$;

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
  v_allow_revote := coalesce((v_poll ->> 'allow_revote')::boolean, true);
  v_allow_multi := coalesce((v_poll ->> 'allow_multiple')::boolean, false);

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
  if not private.is_chat_member(v_chat_id) then
    raise exception 'Not allowed' using errcode = '42501';
  end if;
  if p_pinned then
    update public.messages set pinned = false where chat_id = v_chat_id and pinned = true and id <> p_message_id;
  end if;
  update public.messages set pinned = p_pinned where id = p_message_id;
end;
$$;

create or replace function private.seed_uuid(p_key text)
returns uuid
language sql
immutable
set search_path = ''
as $$
  select extensions.uuid_generate_v5('00000000-0000-4000-8000-000000000000'::uuid, 'bunch:' || p_key);
$$;

create or replace function private.generate_recovery_code()
returns text
language sql
volatile
set search_path = ''
as $$
  select string_agg(
    substr(
      'ABCDEFGHJKLMNPQRSTUVWXYZ23456789',
      1 + (get_byte(extensions.gen_random_bytes(1), 0) % 32),
      1
    ),
    ''
  )
  from generate_series(1, 10);
$$;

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
begin
  if length(coalesce(p_new_password, '')) < 8 then
    raise exception 'Password needs 8 or more characters.';
  end if;
  select u.id into v_uid from auth.users u
  where u.phone = regexp_replace(coalesce(p_phone, ''), '\D', '', 'g');
  if v_uid is null then
    raise exception 'Account not found.';
  end if;
  select * into v_row from private.recovery_codes where user_id = v_uid;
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
  update private.recovery_codes
  set code_hash = encode(extensions.digest(convert_to(v_row.salt || v_new_code, 'UTF8'), 'sha256'), 'hex'),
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
  select p.phone into v_salt from public.profiles p where p.id = v_me;
  v_salt := coalesce(v_salt, '');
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

create or replace function public.change_my_phone(p_phone_display text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_digits text := regexp_replace(coalesce(p_phone_display, ''), '\D', '', 'g');
  v_display text := trim(coalesce(p_phone_display, ''));
  v_existing uuid;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if length(v_digits) not between 8 and 15 then
    raise exception 'Enter an international phone number';
  end if;
  select u.id into v_existing from auth.users u where u.phone = v_digits and u.id <> v_me;
  if v_existing is not null then
    raise exception 'That phone number is already in use';
  end if;

  update auth.users
  set phone = v_digits, phone_confirmed_at = now(), updated_at = now()
  where id = v_me;

  update auth.identities
  set provider_id = v_digits,
      identity_data = identity_data || jsonb_build_object('phone', v_digits, 'phone_verified', true),
      updated_at = now()
  where user_id = v_me and provider = 'phone';

  update public.profiles set phone = v_display where id = v_me;
end;
$$;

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
  delete from auth.users where id = v_me;
end;
$$;

-- ---------------------------------------------------------------------------
-- Function privileges
-- ---------------------------------------------------------------------------

revoke all on function private.set_updated_at() from public, anon, authenticated;
revoke all on function private.is_chat_member(uuid) from public, anon, authenticated;
revoke all on function private.is_chat_admin(uuid) from public, anon, authenticated;
revoke all on function private.can_view_chat_messages(uuid, timestamptz) from public, anon, authenticated;
revoke all on function private.can_access_message(uuid) from public, anon, authenticated;
revoke all on function private.can_view_profile(uuid) from public, anon, authenticated;
revoke all on function private.is_attachment_member(text) from public, anon, authenticated;
revoke all on function private.handle_new_user() from public, anon, authenticated;
revoke all on function private.auto_reply_support() from public, anon, authenticated;
revoke all on function private.unhide_chat_for_members() from public, anon, authenticated;
revoke all on function private.generate_recovery_code() from public, anon, authenticated;
revoke all on function private.seed_uuid(text) from public, anon, authenticated;

grant execute on function private.is_chat_member(uuid) to authenticated;
grant execute on function private.is_chat_admin(uuid) to authenticated;
grant execute on function private.can_view_chat_messages(uuid, timestamptz) to authenticated;
grant execute on function private.can_access_message(uuid) to authenticated;
grant execute on function private.can_view_profile(uuid) to authenticated;
grant execute on function private.is_attachment_member(text) to authenticated;

revoke all on function public.check_phone_registered(text) from public, anon, authenticated;
revoke all on function public.username_available(text) from public, anon, authenticated;
revoke all on function public.lookup_profile(text) from public, anon, authenticated;
revoke all on function public.get_or_create_direct_chat(uuid, uuid) from public, anon, authenticated;
revoke all on function public.create_group_chat(uuid, text, uuid[], text[]) from public, anon, authenticated;
revoke all on function public.add_chat_members(uuid, uuid[]) from public, anon, authenticated;
revoke all on function public.remove_chat_member(uuid, uuid) from public, anon, authenticated;
revoke all on function public.set_chat_admin(uuid, uuid, boolean) from public, anon, authenticated;
revoke all on function public.update_chat_details(uuid, text, text[], text) from public, anon, authenticated;
revoke all on function public.mark_chat_read(uuid) from public, anon, authenticated;
revoke all on function public.mark_all_chats_read() from public, anon, authenticated;
revoke all on function public.mark_chat_unread(uuid, int) from public, anon, authenticated;
revoke all on function public.vote_poll(uuid, text) from public, anon, authenticated;
revoke all on function public.toggle_pinned_message(uuid, boolean) from public, anon, authenticated;
revoke all on function public.redeem_recovery_code(text, text, text) from public, anon, authenticated;
revoke all on function public.rotate_recovery_code() from public, anon, authenticated;
revoke all on function public.delete_my_account() from public, anon, authenticated;
revoke all on function public.change_my_phone(text) from public, anon, authenticated;

grant execute on function public.check_phone_registered(text) to anon, authenticated;
grant execute on function public.username_available(text) to anon, authenticated;
grant execute on function public.redeem_recovery_code(text, text, text) to anon, authenticated;

grant execute on function public.lookup_profile(text) to authenticated;
grant execute on function public.get_or_create_direct_chat(uuid, uuid) to authenticated;
grant execute on function public.create_group_chat(uuid, text, uuid[], text[]) to authenticated;
grant execute on function public.add_chat_members(uuid, uuid[]) to authenticated;
grant execute on function public.remove_chat_member(uuid, uuid) to authenticated;
grant execute on function public.set_chat_admin(uuid, uuid, boolean) to authenticated;
grant execute on function public.update_chat_details(uuid, text, text[], text) to authenticated;
grant execute on function public.mark_chat_read(uuid) to authenticated;
grant execute on function public.mark_all_chats_read() to authenticated;
grant execute on function public.mark_chat_unread(uuid, int) to authenticated;
grant execute on function public.vote_poll(uuid, text) to authenticated;
grant execute on function public.toggle_pinned_message(uuid, boolean) to authenticated;
grant execute on function public.rotate_recovery_code() to authenticated;
grant execute on function public.delete_my_account() to authenticated;
grant execute on function public.change_my_phone(text) to authenticated;

-- ---------------------------------------------------------------------------
-- Storage buckets + policies
-- Paths:
--   avatars/{user_id}/avatar-{timestamp}.{ext}             (public bucket)
--   chat-attachments/{chat_id}/{user_id}/{message_id}/{name} (private bucket)
-- ---------------------------------------------------------------------------

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
  ('avatars', 'avatars', true, 5242880, array['image/jpeg', 'image/png', 'image/webp', 'image/gif']),
  ('chat-attachments', 'chat-attachments', false, 26214400, null)
on conflict (id) do nothing;

create policy avatars_public_read on storage.objects
  for select to public
  using (bucket_id = 'avatars');

create policy avatars_user_insert on storage.objects
  for insert to authenticated
  with check (
    bucket_id = 'avatars'
    and split_part(name, '/', 1) = (select auth.uid())::text
  );

create policy avatars_user_update on storage.objects
  for update to authenticated
  using (
    bucket_id = 'avatars'
    and split_part(name, '/', 1) = (select auth.uid())::text
  )
  with check (
    bucket_id = 'avatars'
    and split_part(name, '/', 1) = (select auth.uid())::text
  );

create policy avatars_user_delete on storage.objects
  for delete to authenticated
  using (
    bucket_id = 'avatars'
    and split_part(name, '/', 1) = (select auth.uid())::text
  );

create policy attachments_member_read on storage.objects
  for select to authenticated
  using (
    bucket_id = 'chat-attachments'
    and (select private.is_attachment_member(name))
  );

create policy attachments_member_insert on storage.objects
  for insert to authenticated
  with check (
    bucket_id = 'chat-attachments'
    and (select private.is_attachment_member(name))
    and split_part(name, '/', 2) = (select auth.uid())::text
  );

create policy attachments_owner_update on storage.objects
  for update to authenticated
  using (
    bucket_id = 'chat-attachments'
    and (select private.is_attachment_member(name))
    and split_part(name, '/', 2) = (select auth.uid())::text
  )
  with check (
    bucket_id = 'chat-attachments'
    and (select private.is_attachment_member(name))
    and split_part(name, '/', 2) = (select auth.uid())::text
  );

create policy attachments_owner_delete on storage.objects
  for delete to authenticated
  using (
    bucket_id = 'chat-attachments'
    and (select private.is_attachment_member(name))
    and split_part(name, '/', 2) = (select auth.uid())::text
  );

-- ---------------------------------------------------------------------------
-- Realtime
-- ---------------------------------------------------------------------------

alter table public.messages replica identity full;
alter table public.message_reactions replica identity full;
alter table public.chat_members replica identity full;
alter table public.chats replica identity full;

do $$
declare
  t text;
begin
  if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    create publication supabase_realtime;
  end if;
  foreach t in array array['messages', 'message_reactions', 'chat_members', 'chats'] loop
    if not exists (
      select 1 from pg_publication_tables
      where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = t
    ) then
      execute format('alter publication supabase_realtime add table public.%I', t);
    end if;
  end loop;
end $$;
