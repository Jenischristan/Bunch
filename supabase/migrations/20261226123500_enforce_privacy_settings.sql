-- Enforce photo_privacy and about_privacy for profile fields exposed to other
-- users. Callers can no longer read raw avatar_url/bio from public.profiles;
-- they read public.visible_profiles, which masks fields per the owner's settings.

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
      when 'about' then coalesce(s.about_privacy, 'Everyone')
      else 'Everyone'
    end
  into v_privacy
  from public.user_settings s
  where s.user_id = p_owner;

  if v_privacy is null then
    v_privacy := case when p_setting = 'photo' then 'My contacts' else 'Everyone' end;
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

create or replace function private.can_view_avatar(p_owner uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select private.can_view_profile_field(p_owner, 'photo');
$$;

create or replace function private.can_view_bio(p_owner uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select private.can_view_profile_field(p_owner, 'about');
$$;

revoke all on function private.can_view_profile_field(uuid, text) from public, anon, authenticated;
revoke all on function private.can_view_avatar(uuid) from public, anon, authenticated;
revoke all on function private.can_view_bio(uuid) from public, anon, authenticated;
-- PostgreSQL checks EXECUTE privileges on functions used in views against the
-- querying role, even when the view is a security definer. The helpers are
-- security definer and only return a boolean derived from auth.uid().
grant execute on function private.can_view_profile(uuid) to authenticated;
grant execute on function private.can_view_profile_field(uuid, text) to authenticated;
grant execute on function private.can_view_avatar(uuid) to authenticated;
grant execute on function private.can_view_bio(uuid) to authenticated;

-- All profile reads go through visible_profiles and all writes through
-- update_my_profile, so authenticated never needs direct table SELECT (which
-- would expose raw avatar_url/bio for RLS-visible rows).
revoke all on table public.profiles from authenticated;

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

  update public.profiles p
  set
    first_name = case when p_updates ? 'first_name' then coalesce(p_updates ->> 'first_name', '') else p.first_name end,
    last_name = case when p_updates ? 'last_name' then coalesce(p_updates ->> 'last_name', '') else p.last_name end,
    full_name = case when p_updates ? 'full_name' then coalesce(nullif(p_updates ->> 'full_name', ''), p.full_name) else p.full_name end,
    username = case when p_updates ? 'username' then v_username else p.username end,
    dob = case when p_updates ? 'dob' then nullif(p_updates ->> 'dob', '')::date else p.dob end,
    bio = case when p_updates ? 'bio' then coalesce(p_updates ->> 'bio', '') else p.bio end,
    avatar_url = case when p_updates ? 'avatar_url' then nullif(p_updates ->> 'avatar_url', '') else p.avatar_url end,
    phone = case when p_updates ? 'phone' then p_updates ->> 'phone' else p.phone end
  where p.id = v_me;
end;
$$;

revoke all on function public.update_my_profile(jsonb) from public, anon, authenticated;
grant execute on function public.update_my_profile(jsonb) to authenticated;

-- Security-invoker view backed by a security-definer function so the raw
-- avatar_url/bio columns never need to be exposed via table grants.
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
    p.phone,
    p.first_name,
    p.last_name,
    p.full_name,
    p.username,
    p.dob,
    case when private.can_view_bio(p.id) then p.bio else '' end,
    case when private.can_view_avatar(p.id) then p.avatar_url else null end,
    p.created_at,
    p.updated_at
  from public.profiles p
  where private.can_view_profile(p.id);
$$;

revoke all on function private.visible_profiles_for_me() from public, anon, authenticated;
grant execute on function private.visible_profiles_for_me() to authenticated;

create or replace view public.visible_profiles with (security_invoker = true) as
select * from private.visible_profiles_for_me();

revoke all on table public.visible_profiles from anon, authenticated;
grant select on table public.visible_profiles to authenticated;

-- lookup_profile must respect the same privacy settings.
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
    p.phone,
    case when private.can_view_avatar(p.id) then p.avatar_url else null end,
    case when private.can_view_bio(p.id) then p.bio else '' end,
    p.dob
  from public.profiles p, q
  where p.username = q.uname
     or (
       length(q.digits) >= 10
       and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
     )
  limit 1;
$$;

revoke all on function public.lookup_profile(text) from public, anon, authenticated;
grant execute on function public.lookup_profile(text) to authenticated;

-- Propagate settings, profile and contact changes to signed-in clients.
do $$
declare
  t text;
begin
  foreach t in array array['user_settings', 'profiles', 'contacts'] loop
    if not exists (
      select 1 from pg_publication_tables
      where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = t
    ) then
      execute format('alter publication supabase_realtime add table public.%I', t);
    end if;
  end loop;
end $$;
