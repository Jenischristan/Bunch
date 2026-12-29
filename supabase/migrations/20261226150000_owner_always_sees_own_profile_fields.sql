-- The account owner must always see their own profile fields (photo, about,
-- online status, last seen) even when a privacy setting is "Nobody". "Nobody"
-- should hide the field from other users only.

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
  -- Owners can always view their own fields.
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
  -- 'My contacts': linked contacts can view the field.
  return exists (
    select 1 from public.contacts c
    where c.owner_id = v_me and c.contact_id = p_owner
  );
end;
$$;

revoke all on function private.can_view_profile_field(uuid, text) from public, anon, authenticated;
grant execute on function private.can_view_profile_field(uuid, text) to authenticated;
