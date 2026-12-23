-- Deleting an account. The sign-in account and the person's name go. The family's log stays while a
-- parent remains: when the owner goes, the other parent becomes the owner. When no parent remains
-- the family goes too, with everything in it; its guests keep their accounts.
--
-- Entries and memories the person wrote in a family that stays keep only their account's random id,
-- which no longer leads to anyone.

-- Deletes the account, for delete_account below and by hand for a request that came by email.
--
-- deletes_log is what the person was told: true when their family's log goes with the account. If
-- that is no longer so (the other parent has just left, or joined) nothing is deleted.
create function public.remove_account(account uuid, deletes_log boolean) returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  their_family uuid;
  their_role text;
  other_parent uuid;
  log_goes boolean;
begin
  select m.family_id into their_family from public.family_member m
   where m.user_id = account and m.status = 'active';

  -- Someone joining, logging or deleting at the same moment either finishes first, and is seen
  -- below, or waits. Invitations first, the order accept_invitation takes them in.
  perform 1 from public.invitation i where i.family_id = their_family for update;
  perform 1 from public.family f where f.id = their_family for update;

  -- Joining or starting a family needs the account to exist, so from here on nobody can do it for this
  -- account. Doing it just before, on another phone, must not leave that family without its owner.
  perform 1 from auth.users u where u.id = account for update;
  if exists (select 1 from public.family_member m
              where m.user_id = account and m.status = 'active'
                and m.family_id is distinct from their_family) then
    raise exception 'the family has changed' using errcode = 'P0001';
  end if;

  -- Read after the wait: the other parent's own deletion can have made this person the owner.
  select m.role into their_role from public.family_member m
   where m.user_id = account and m.family_id = their_family and m.status = 'active'
     for update;
  select m.user_id into other_parent from public.family_member m
   where m.family_id = their_family and m.user_id <> account
     and m.role in ('owner', 'parent') and m.status = 'active'
     for update;

  log_goes := their_role is not null and their_role <> 'guest' and other_parent is null;
  if deletes_log is distinct from log_goes then
    raise exception 'the family has changed' using errcode = 'P0001';
  end if;

  if log_goes then
    delete from public.family f where f.id = their_family;
  elsif their_role = 'owner' then
    -- A code the old owner made would let its holder into a family they have left.
    update public.invitation i set revoked_at = now()
     where i.family_id = their_family and i.used_at is null and i.revoked_at is null;
    update public.family_member m set role = 'owner'
     where m.family_id = their_family and m.user_id = other_parent;
  end if;

  -- Their memberships, with the name in them, and their sessions go with the account.
  delete from auth.users u where u.id = account;
  if not found then
    raise exception 'no such account' using errcode = 'P0001';
  end if;
end
$$;

-- Deletes the caller's own account. The password must have been typed in the last 5 minutes, which
-- the session's token records, so holding an unlocked phone is not enough.
create function public.delete_account(deletes_log boolean) returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  if not exists (
    select 1 from jsonb_array_elements(auth.jwt() -> 'amr') as sign_in
     where sign_in ->> 'method' = 'password'
       and to_timestamp((sign_in ->> 'timestamp')::bigint) > now() - interval '5 minutes'
  ) then
    raise exception 'sign in again' using errcode = 'P0001';
  end if;
  perform public.remove_account(auth.uid(), deletes_log);
end
$$;

-- A family always has its owner. Leaving and removing check the role before they change the
-- membership, and the person can become the owner in between.
create function public.keep_owner() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  raise exception 'the owner cannot leave the family' using errcode = 'P0001';
end
$$;

create trigger family_member_keep_owner
  before update on public.family_member
  for each row
  when (old.role = 'owner' and old.status = 'active' and new.status = 'removed')
  execute function public.keep_owner();

revoke all on function public.keep_owner() from public, anon, authenticated;
revoke all on function public.remove_account(uuid, boolean) from public, anon, authenticated;
revoke all on function public.delete_account(boolean) from public, anon;
grant execute on function public.delete_account(boolean) to authenticated;
