-- Lets the family's owner see whether an invitation is live and withdraw it without its code:
-- the code is shown once when it is made, and only its hash is stored.

-- When the family's live invitation ends, or null when there is none (never made, used, withdrawn
-- or expired). Owner only. It says nothing about the code itself.
create function public.invitation_status(target_family uuid) returns timestamptz
language plpgsql security definer stable
set search_path = ''
as $$
begin
  if not exists (select 1 from public.family_member m
                 where m.family_id = target_family and m.user_id = auth.uid()
                   and m.role = 'owner' and m.status = 'active') then
    raise exception 'only the family owner can invite' using errcode = 'P0001';
  end if;
  return (select max(i.expires_at) from public.invitation i
           where i.family_id = target_family and i.used_at is null and i.revoked_at is null
             and i.expires_at > now());
end
$$;

-- Withdraws the family's unused invitations, so no code works until a new one is made. Owner only.
create function public.cancel_invitation(target_family uuid) returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  if not exists (select 1 from public.family_member m
                 where m.family_id = target_family and m.user_id = auth.uid()
                   and m.role = 'owner' and m.status = 'active') then
    raise exception 'only the family owner can invite' using errcode = 'P0001';
  end if;
  update public.invitation i
     set revoked_at = now()
   where i.family_id = target_family and i.used_at is null and i.revoked_at is null;
end
$$;

revoke all on function public.invitation_status(uuid) from public, anon;
revoke all on function public.cancel_invitation(uuid) from public, anon;
grant execute on function public.invitation_status(uuid) to authenticated;
grant execute on function public.cancel_invitation(uuid) to authenticated;
