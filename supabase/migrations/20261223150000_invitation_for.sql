-- Lets the family's owner see whom the live invitation is for. The code itself stays unreadable.

-- Whom the family's live invitation is for: who the guest is to the baby ('grandmother') when the
-- invitation says it, otherwise the role it gives ('parent' or 'guest'). Null when there is no live
-- invitation (never made, used, withdrawn or expired). Owner only.
create function public.invitation_for(target_family uuid) returns text
language plpgsql security definer stable
set search_path = ''
as $$
begin
  if not exists (select 1 from public.family_member m
                 where m.family_id = target_family and m.user_id = auth.uid()
                   and m.role = 'owner' and m.status = 'active') then
    raise exception 'only the family owner can invite' using errcode = 'P0001';
  end if;
  return (select coalesce(i.relationship, i.role) from public.invitation i
           where i.family_id = target_family and i.used_at is null and i.revoked_at is null
             and i.expires_at > now()
           order by i.expires_at desc
           limit 1);
end
$$;

revoke all on function public.invitation_for(uuid) from public, anon;
grant execute on function public.invitation_for(uuid) to authenticated;
