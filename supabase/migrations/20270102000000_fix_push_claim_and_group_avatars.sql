-- Fix two regressions introduced by 20270101000000_enforce_blocking_privacy.sql:
-- 1. claim_push_jobs() used an INNER JOIN on public.messages, which dropped all
--    support/security-alert push jobs where message_id is null.
-- 2. Making the avatars bucket private prevented non-contact group members from
--    reading a group avatar uploaded by the group creator.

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

  -- Fail any blocked chat-message jobs before selecting the next batch.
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
    left join public.messages m on m.id = j.message_id
    where j.status = 'pending'
      and (
        j.message_id is null
        or not private.is_blocked_by_owner(j.user_id, m.sender_id)
      )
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

-- Allow group members to read the group's avatar when it was uploaded by the
-- group creator and the creator has not blocked the viewer. Matching strictly
-- against c.created_by prevents another user from exposing someone else's
-- private profile photo by pasting its URL into a group chat.
create or replace function private.can_view_group_avatar(p_object_name text)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_me uuid := (select auth.uid());
  v_owner_text text := split_part(p_object_name, '/', 1);
  v_owner uuid;
begin
  if v_me is null or p_object_name is null or p_object_name = '' then
    return false;
  end if;
  if v_owner_text !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    return false;
  end if;
  v_owner := v_owner_text::uuid;
  if private.is_blocked_by_owner(v_owner, v_me) then
    return false;
  end if;

  return exists (
    select 1
    from public.chats c
    join public.chat_members cm on cm.chat_id = c.id
    where c.kind = 'group'
      and cm.user_id = v_me
      and c.created_by = v_owner
      and exists (
        select 1
        from unnest(c.avatar_refs) as ref
        where split_part(ref, '?', 1) = p_object_name
           or right(split_part(ref, '?', 1), length('/object/public/avatars/' || p_object_name))
              = '/object/public/avatars/' || p_object_name
           or right(split_part(ref, '?', 1), length('/object/sign/avatars/' || p_object_name))
              = '/object/sign/avatars/' || p_object_name
      )
  );
end;
$$;

revoke all on function private.can_view_group_avatar(text) from public, anon, authenticated;
grant execute on function private.can_view_group_avatar(text) to authenticated;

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
      or private.can_view_group_avatar(name)
    )
  );
