-- Blocking is asymmetric on purpose.
--
--   User 1 blocks user 2  ->  user_blocks(owner_id = user 1, profile_id = user 2)
--
-- * The blocker (user 1) keeps full visibility of the blocked account and simply
--   stops receiving that account's messages, notifications and realtime events.
-- * The blocked account (user 2) loses sight of the blocker: no online / last
--   seen, no phone number, no profile picture and the name is replaced with
--   'Bunch User'.
--
-- Everything below is enforced in Postgres so a modified client cannot bypass it.

-- ---------------------------------------------------------------------------
-- 1. Identity helper. Blocks are matched by profile_id first (survives renames)
--    and fall back to the stored name only for legacy rows without one.
-- ---------------------------------------------------------------------------
create or replace function private.is_blocked_by_owner(p_owner uuid, p_viewer uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select p_owner is not null
    and p_viewer is not null
    and p_owner <> p_viewer
    and exists (
      select 1
      from public.user_blocks b
      where b.owner_id = p_owner
        and (
          b.profile_id = p_viewer
          or (
            b.profile_id is null
            and exists (
              select 1 from public.profiles p
              where p.id = p_viewer
                and (
                  lower(b.name) = lower(p.full_name)
                  or (coalesce(p.username, '') <> '' and lower(b.name) = lower(p.username))
                )
            )
          )
        )
    );
$$;

revoke all on function private.is_blocked_by_owner(uuid, uuid) from public, anon, authenticated;
grant execute on function private.is_blocked_by_owner(uuid, uuid) to authenticated;

-- Presence is private in both directions for a block: the blocked party cannot
-- see the blocker's status (through can_view_profile_field), and the blocker
-- does not receive presence updates from the blocked party.
drop policy if exists user_presence_select_visible on public.user_presence;
create policy user_presence_select_visible on public.user_presence
  for select to authenticated
  using (
    user_id = (select auth.uid())
    or (
      not (select private.is_blocked_by_owner((select auth.uid()), user_id))
      and (select private.can_view_profile_field(user_id, 'online'))
    )
  );

-- Backfill profile_id for blocks saved before the client resolved ids, but only
-- when the name matches exactly one profile so an ambiguous name never blocks
-- the wrong person.
with matches as (
  select b.owner_id, b.name, array_agg(distinct p.id) as ids
  from public.user_blocks b
  join public.profiles p
    on lower(p.full_name) = lower(b.name) or lower(p.username) = lower(b.name)
  where b.profile_id is null
  group by b.owner_id, b.name
)
update public.user_blocks b
set profile_id = m.ids[1]
from matches m
where b.owner_id = m.owner_id
  and b.name = m.name
  and b.profile_id is null
  and array_length(m.ids, 1) = 1;

create index if not exists user_blocks_owner_profile_idx
  on public.user_blocks (owner_id, profile_id)
  where profile_id is not null;

-- ---------------------------------------------------------------------------
-- 2. Profile field privacy: someone the owner blocked never sees that owner's
--    photo, online status, last seen or about text, regardless of settings.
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

  -- The blocked account never sees any field of the account that blocked it.
  if private.is_blocked_by_owner(p_owner, v_me) then
    return false;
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

-- Phone and date of birth also disappear for a blocked viewer.
create or replace function private.can_view_personal_info(p_owner uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select p_owner = (select auth.uid())
    or (
      not private.is_blocked_by_owner(p_owner, (select auth.uid()))
      and exists (
        select 1 from public.contacts c
        where c.owner_id = p_owner and c.contact_id = (select auth.uid())
      )
    );
$$;

revoke all on function private.can_view_personal_info(uuid) from public, anon, authenticated;
grant execute on function private.can_view_personal_info(uuid) to authenticated;

-- ---------------------------------------------------------------------------
-- 3. visible_profiles: mask every identity field for an account that blocked
--    the viewer and expose blocked_by so the client can render 'Bunch User'
--    even when a saved contact name would otherwise override it.
-- ---------------------------------------------------------------------------
drop view if exists public.visible_profiles;
drop function if exists private.visible_profiles_for_me();

create function private.visible_profiles_for_me()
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
  updated_at timestamptz,
  blocked_by boolean
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    p.id,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then null
      when private.can_view_personal_info(p.id) then p.phone
      else null
    end,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then ''
      else p.first_name
    end,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then ''
      else p.last_name
    end,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then 'Bunch User'
      else p.full_name
    end,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then ''
      else p.username
    end,
    case
      when private.is_blocked_by_owner(p.id, (select auth.uid())) then null
      when private.can_view_personal_info(p.id) then p.dob
      else null
    end,
    case
      when private.can_view_bio(p.id) then p.bio
      else ''
    end,
    case
      when private.can_view_avatar(p.id) then p.avatar_url
      else null
    end,
    p.created_at,
    p.updated_at,
    private.is_blocked_by_owner(p.id, (select auth.uid())) as blocked_by
  from public.profiles p
  where private.can_view_profile(p.id);
$$;

revoke all on function private.visible_profiles_for_me() from public, anon, authenticated;
grant execute on function private.visible_profiles_for_me() to authenticated;

create view public.visible_profiles with (security_invoker = true) as
select * from private.visible_profiles_for_me();

revoke all on table public.visible_profiles from anon, authenticated;
grant select on table public.visible_profiles to authenticated;

-- ---------------------------------------------------------------------------
-- 4. Search must not reveal an account that blocked the viewer.
-- ---------------------------------------------------------------------------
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
  where (
      p.username = q.uname
      or (
        length(q.digits) >= 10
        and regexp_replace(coalesce(p.phone, ''), '\D', '', 'g') like '%' || right(q.digits, 10)
      )
    )
    and not private.is_blocked_by_owner(p.id, (select auth.uid()))
  order by (p.username = q.uname) desc, p.created_at asc
  limit 1;
$$;

revoke all on function public.lookup_profile(text) from public, anon, authenticated;
grant execute on function public.lookup_profile(text) to authenticated;

-- ---------------------------------------------------------------------------
-- 5. Messages: the blocker never receives what the blocked account sent. The
--    blocked account keeps its own outgoing messages.
-- ---------------------------------------------------------------------------
drop policy if exists messages_select_member on public.messages;
create policy messages_select_member on public.messages
  for select to authenticated
  using (
    (select private.can_view_chat_messages(chat_id, created_at))
    and not (select private.is_blocked_by_owner((select auth.uid()), sender_id))
  );

-- Reactions are a separate Realtime table, so apply the same inbound-block
-- filter instead of relying on the messages policy to hide their parent.
drop policy if exists message_reactions_select_member on public.message_reactions;
create policy message_reactions_select_member on public.message_reactions
  for select to authenticated
  using (
    (select private.can_access_message(message_id))
    and not (select private.is_blocked_by_owner((select auth.uid()), user_id))
  );

-- A message from a blocked sender must not resurface a hidden chat for the
-- blocker either.
create or replace function private.unhide_chat_for_members()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.chat_members cm
  set is_hidden = false
  where cm.chat_id = new.chat_id
    and cm.user_id is distinct from new.sender_id
    and cm.is_hidden = true
    and not private.is_blocked_by_owner(cm.user_id, new.sender_id);
  return new;
end;
$$;

-- Do not emit delivery receipts for a reader who is blocked by the message
-- sender. This prevents a blocked account from causing live status changes on
-- the blocker's messages through presence heartbeats or chat-open delivery.
create or replace function public.update_presence(p_online boolean, p_device_key text default null)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_receipts boolean;
  v_key text := nullif(trim(coalesce(p_device_key, '')), '');
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  insert into public.user_presence (user_id, is_online, last_seen)
  values (v_me, coalesce(p_online, false), now())
  on conflict (user_id) do update
    set is_online = coalesce(p_online, false), last_seen = now();

  if coalesce(p_online, false) then
    if v_key is not null then
      update public.user_devices set last_seen = now() where user_id = v_me and device_key = v_key;
    else
      update public.user_devices set last_seen = now() where user_id = v_me;
    end if;

    select coalesce(receipts, true) into v_receipts
    from public.user_settings where user_id = v_me;
    if coalesce(v_receipts, true) then
      update public.messages m
      set status = 'delivered'
      where m.sender_id is distinct from v_me
        and m.status = 'sent'
        and not private.is_blocked_by_owner(v_me, m.sender_id)
        and not private.is_blocked_by_owner(m.sender_id, v_me)
        and exists (
          select 1 from public.chat_members cm
          where cm.chat_id = m.chat_id and cm.user_id = v_me
        );
    end if;
  end if;
end;
$$;

create or replace function public.mark_chat_delivered(p_chat_id uuid)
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
    return;
  end if;
  select coalesce(receipts, true) into v_receipts
  from public.user_settings where user_id = v_me;
  if not coalesce(v_receipts, true) then
    return;
  end if;
  update public.messages m
  set status = 'delivered'
  where m.chat_id = p_chat_id
    and m.sender_id is distinct from v_me
    and m.status = 'sent'
    and not private.is_blocked_by_owner(v_me, m.sender_id)
    and not private.is_blocked_by_owner(m.sender_id, v_me);
end;
$$;

revoke all on function public.update_presence(boolean, text) from public, anon, authenticated;
grant execute on function public.update_presence(boolean, text) to authenticated;
revoke all on function public.mark_chat_delivered(uuid) from public, anon, authenticated;
grant execute on function public.mark_chat_delivered(uuid) to authenticated;

-- Read receipts: never mark a blocked sender's message as read on their behalf,
-- otherwise the blocked account could infer the blocker's activity.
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
    and not private.is_blocked_by_owner(v_me, m.sender_id)
    and not private.is_blocked_by_owner(m.sender_id, v_me)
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
    and not private.is_blocked_by_owner(v_me, m.sender_id)
    and not private.is_blocked_by_owner(m.sender_id, v_me)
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

revoke all on function public.mark_chat_read(uuid) from public, anon, authenticated;
grant execute on function public.mark_chat_read(uuid) to authenticated;
revoke all on function public.mark_all_chats_read() from public, anon, authenticated;
grant execute on function public.mark_all_chats_read() to authenticated;

-- ---------------------------------------------------------------------------
-- 6. Push notifications: reuse the same identity match so a blocked sender can
--    never reach the blocker's devices.
-- ---------------------------------------------------------------------------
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
    and not private.is_blocked_by_owner(cm.user_id, m.sender_id)
    and not exists (
      select 1 from public.deleted_messages dm
      where dm.user_id = cm.user_id and dm.message_id = m.id
    );
$$;

revoke all on function public.push_recipients_for_message(uuid) from public, anon, authenticated;
grant execute on function public.push_recipients_for_message(uuid) to service_role;

-- A push may already be in the outbox when its recipient blocks the sender.
-- Cancel pending jobs on block, and re-check eligibility when workers claim
-- jobs so a delayed/retried queue cannot bypass the current block list.
create or replace function private.cancel_blocked_push_jobs()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.push_notification_jobs j
  set status = 'failed', last_error = 'recipient blocked sender'
  from public.messages m
  where m.id = j.message_id
    and j.user_id = new.owner_id
    and j.status = 'pending'
    and private.is_blocked_by_owner(j.user_id, m.sender_id);
  return new;
end;
$$;

revoke all on function private.cancel_blocked_push_jobs() from public, anon, authenticated;
drop trigger if exists user_blocks_cancel_pending_pushes on public.user_blocks;
create trigger user_blocks_cancel_pending_pushes
  after insert or update on public.user_blocks
  for each row execute function private.cancel_blocked_push_jobs();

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

  -- Fail any blocked jobs before selecting the next batch.
  update public.push_notification_jobs j
  set status = 'failed', last_error = 'recipient blocked sender'
  from public.messages m
  where m.id = j.message_id
    and j.status = 'pending'
    and private.is_blocked_by_owner(j.user_id, m.sender_id);

  -- Prune old completed/failed rows so the outbox stays bounded.
  delete from public.push_notification_jobs
  where status in ('sent', 'failed')
    and coalesce(sent_at, created_at) < now() - interval '14 days';

  return query
  with picked as (
    select j.id
    from public.push_notification_jobs j
    join public.messages m on m.id = j.message_id
    where j.status = 'pending'
      and not private.is_blocked_by_owner(j.user_id, m.sender_id)
    order by j.created_at asc
    limit greatest(1, least(coalesce(p_limit, 100), 200))
    for update of j skip locked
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

-- Avatar URLs used to be publicly readable even after the profile field was
-- masked. Make the bucket private and authorize reads using the same owner
-- privacy check so a previously learned public URL cannot bypass blocking.
update storage.buckets
set public = false
where id = 'avatars';

drop policy if exists avatars_public_read on storage.objects;
drop policy if exists avatars_private_read on storage.objects;
create policy avatars_private_read on storage.objects
  for select to authenticated
  using (
    bucket_id = 'avatars'
    and (
      split_part(name, '/', 1) = (select auth.uid())::text
      or (
        split_part(name, '/', 1) ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
        and private.can_view_avatar(split_part(name, '/', 1)::uuid)
      )
    )
  );
