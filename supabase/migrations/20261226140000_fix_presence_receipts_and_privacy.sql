-- Fix intermittent profile-photo privacy, real read receipts and add online presence.

-- 1. Extend the field visibility helper so online/seen preferences are enforced too.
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
  -- 'My contacts': owner always sees own field, plus linked contacts.
  return p_owner = v_me
    or exists (
      select 1 from public.contacts c
      where c.owner_id = v_me and c.contact_id = p_owner
    );
end;
$$;

-- 2. Restore privacy enforcement on lookup_profile (regressed in 20261226130000).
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
  select p.id, p.full_name, p.username, p.phone,
         case when private.can_view_avatar(p.id) then p.avatar_url else null end,
         case when private.can_view_bio(p.id) then p.bio else null end,
         p.dob
  from public.profiles p, q
  where p.username = q.uname
     or (
       length(q.digits) >= 10
       and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
     )
  limit 1;
$$;

-- 3. Read receipts: mark a message 'read' once every other chat member has read it.
--    This gives the sender a double tick when the recipient opens the chat (1:1),
--    and avoids premature read receipts in groups. Respects user_settings.receipts.
create or replace function public.mark_chat_read(p_chat_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_receipts boolean;
begin
  if v_me is null or not private.is_chat_member(p_chat_id) then
    raise exception 'Not a member of this chat' using errcode = '42501';
  end if;
  update public.chat_members
  set last_read_at = now()
  where chat_id = p_chat_id and user_id = v_me;

  select coalesce(receipts, true) into v_receipts
  from public.user_settings where user_id = v_me;
  if not coalesce(v_receipts, true) then
    return;
  end if;

  update public.messages m
  set status = 'read'
  where m.chat_id = p_chat_id
    and m.sender_id is distinct from v_me
    and m.status <> 'read'
    and not exists (
      select 1 from public.chat_members cm
      where cm.chat_id = m.chat_id
        and cm.user_id <> m.sender_id
        and coalesce(cm.last_read_at, '-infinity'::timestamptz) < m.created_at
    );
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
  v_receipts boolean;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  update public.chat_members set last_read_at = now() where user_id = v_me;

  select coalesce(receipts, true) into v_receipts
  from public.user_settings where user_id = v_me;
  if not coalesce(v_receipts, true) then
    return;
  end if;

  update public.messages m
  set status = 'read'
  where m.sender_id is distinct from v_me
    and m.status <> 'read'
    and exists (
      select 1 from public.chat_members cm
      where cm.chat_id = m.chat_id and cm.user_id = v_me
    )
    and not exists (
      select 1 from public.chat_members cm
      where cm.chat_id = m.chat_id
        and cm.user_id <> m.sender_id
        and coalesce(cm.last_read_at, '-infinity'::timestamptz) < m.created_at
    );
end;
$$;

-- 4. Online presence: lightweight heartbeat table with privacy-filtered RLS.
create table if not exists public.user_presence (
  user_id uuid primary key references public.profiles (id) on delete cascade,
  is_online boolean not null default false,
  last_seen timestamptz not null default now()
);

alter table public.user_presence enable row level security;
alter table public.user_presence replica identity full;

drop policy if exists user_presence_select_visible on public.user_presence;
create policy user_presence_select_visible on public.user_presence
  for select to authenticated
  using (
    user_id = (select auth.uid())
    or private.can_view_profile_field(user_id, 'online')
  );

create or replace function public.update_presence(p_online boolean)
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
  insert into public.user_presence (user_id, is_online, last_seen)
  values (v_me, coalesce(p_online, false), now())
  on conflict (user_id) do update
    set is_online = coalesce(p_online, false), last_seen = now();
  if coalesce(p_online, false) then
    update public.user_devices set last_seen = now() where user_id = v_me;
  end if;
end;
$$;

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public' and tablename = 'user_presence'
  ) then
    alter publication supabase_realtime add table public.user_presence;
  end if;
end $$;

grant select on public.user_presence to authenticated;
revoke all on function public.update_presence(boolean) from public, anon, authenticated;
grant execute on function public.update_presence(boolean) to authenticated;
revoke all on function public.lookup_profile(text) from public, anon, authenticated;
grant execute on function public.lookup_profile(text) to authenticated;
revoke all on function public.mark_chat_read(uuid) from public, anon, authenticated;
grant execute on function public.mark_chat_read(uuid) to authenticated;
revoke all on function public.mark_all_chats_read() from public, anon, authenticated;
grant execute on function public.mark_all_chats_read() to authenticated;
