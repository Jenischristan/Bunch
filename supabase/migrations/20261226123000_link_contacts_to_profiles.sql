-- Backfill contact_id for contacts saved by username/phone before the client
-- started using lookup_profile().id. Without contact_id, RLS hides the other
-- profile from the workspace so starting a chat with the contact fails.

update public.contacts c
set contact_id = p.id
from public.profiles p
where c.contact_id is null
  and c.owner_id <> p.id
  and (
    (c.username is not null and lower(c.username) = lower(p.username))
    or (
      length(regexp_replace(coalesce(c.phone, ''), '\D', '', 'g')) >= 10
      and regexp_replace(coalesce(c.phone, ''), '\D', '', 'g')
          like '%' || right(regexp_replace(coalesce(p.phone, ''), '\D', '', 'g'), 10)
    )
  );
