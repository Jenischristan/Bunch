-- Two regressions introduced by 20261231235900_fix_backend_bugs.sql.
--
-- 1. handle_new_user() bootstrapped a placeholder 'this_phone' device for every new
--    account. 20261227000000 removed that key on purpose: the Android app registers a
--    stable per-install UUID with the real device model, so the placeholder showed up
--    in Manage devices as a phantom entry and made the very first real sign-in look
--    like a new device (raising a "New sign-in detected" alert on a fresh account).
-- 2. profiles.phone lost the display formatting collected at sign-up: the column was
--    overwritten with the raw E.164 digits. auth.users.phone stays authoritative — the
--    display string is only kept when its digits match that verified phone exactly.

CREATE OR REPLACE FUNCTION private.handle_new_user()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
  -- auth.users.phone is authoritative. The client's display formatting is kept only
  -- when its digits match that verified phone, so a spoofed value can never stick.
  v_phone text := case
    when new.phone is not null and new.phone <> '' then
      case
        when nullif(regexp_replace(coalesce(v_meta ->> 'phone', ''), '\D', '', 'g'), '')
             = regexp_replace(new.phone, '\D', '', 'g')
        then nullif(trim(v_meta ->> 'phone'), '')
        else '+' || ltrim(new.phone, '+')
      end
    else nullif(trim(v_meta ->> 'phone'), '')
  end;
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

  return new;
end;
$function$;

-- Clear any placeholder rows created since 20261231235900.
delete from public.user_devices where device_key = 'this_phone';
