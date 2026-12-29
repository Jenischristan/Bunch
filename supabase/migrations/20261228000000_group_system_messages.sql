-- Group lifecycle notices ("X created the group", "X added Y", "X left the group")
-- so every member sees membership changes inside the group itself.

create or replace function public.create_group_chat(
  p_id uuid,
  p_name text,
  p_member_ids uuid[],
  p_avatar_refs text[] default '{}',
  p_description text default ''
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
  v_actor text;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if v_name = '' then
    raise exception 'Group name required';
  end if;
  select full_name into v_actor from public.profiles where id = v_me;
  v_actor := coalesce(nullif(v_actor, ''), 'Someone');

  insert into public.chats (id, kind, name, avatar_refs, description, created_by)
  values (v_id, 'group', v_name, coalesce(p_avatar_refs, '{}'), coalesce(p_description, ''), v_me);

  insert into public.chat_members (chat_id, user_id, role)
  values (v_id, v_me, 'admin');

  insert into public.chat_members (chat_id, user_id, role)
  select v_id, s.uid, 'member'
  from (select distinct unnest(coalesce(p_member_ids, '{}'::uuid[])) as uid) s
  where s.uid is not null
    and s.uid <> v_me
    and exists (select 1 from public.profiles p where p.id = s.uid)
  on conflict (chat_id, user_id) do nothing;

  insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
  values (v_id, null, v_actor || ' created the group', 'system', 'delivered', clock_timestamp());

  insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
  select
    v_id,
    null,
    v_actor || ' added ' || coalesce(nullif(p.full_name, ''), p.username, 'a member'),
    'system',
    'delivered',
    clock_timestamp() + (row_number() over () * interval '1 millisecond')
  from (select distinct unnest(coalesce(p_member_ids, '{}'::uuid[])) as uid) s
  join public.profiles p on p.id = s.uid
  where s.uid <> v_me;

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
  v_actor text;
  v_new_ids uuid[];
begin
  if v_me is null or not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can add members' using errcode = '42501';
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

create or replace function public.remove_chat_member(p_chat_id uuid, p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_actor text;
  v_member text;
begin
  if v_me is null then
    raise exception 'Not authenticated' using errcode = '42501';
  end if;
  if p_user_id <> v_me and not private.is_chat_admin(p_chat_id) then
    raise exception 'Only admins can remove other members' using errcode = '42501';
  end if;

  select full_name into v_actor from public.profiles where id = v_me;
  select full_name into v_member from public.profiles where id = p_user_id;
  v_actor := coalesce(nullif(v_actor, ''), 'Someone');
  v_member := coalesce(nullif(v_member, ''), 'a member');

  if exists (select 1 from public.chat_members where chat_id = p_chat_id and user_id = p_user_id) then
    insert into public.messages (chat_id, sender_id, body, kind, status, created_at)
    values (
      p_chat_id,
      null,
      case when p_user_id = v_me then v_member || ' left the group'
           else v_actor || ' removed ' || v_member end,
      'system',
      'delivered',
      clock_timestamp()
    );
  end if;

  delete from public.chat_members where chat_id = p_chat_id and user_id = p_user_id;
  delete from public.chats c
  where c.id = p_chat_id
    and c.kind <> 'support'
    and not exists (select 1 from public.chat_members cm where cm.chat_id = c.id);
end;
$$;

-- Drop the old 4-arg overload so 4-arg callers resolve to the new function
-- (which has a default p_description and emits the creation notice).
drop function if exists public.create_group_chat(uuid, text, uuid[], text[]);
revoke all on function public.create_group_chat(uuid, text, uuid[], text[], text) from public, anon, authenticated;
grant execute on function public.create_group_chat(uuid, text, uuid[], text[], text) to authenticated;
revoke all on function public.add_chat_members(uuid, uuid[]) from public, anon, authenticated;
grant execute on function public.add_chat_members(uuid, uuid[]) to authenticated;
revoke all on function public.remove_chat_member(uuid, uuid) from public, anon, authenticated;
grant execute on function public.remove_chat_member(uuid, uuid) to authenticated;
