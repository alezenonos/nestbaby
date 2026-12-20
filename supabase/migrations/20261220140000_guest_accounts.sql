-- Guest accounts: a third kind of member (a grandparent, a day carer) who logs and sees the log
-- but gets no memories, no family settings and no other member's name. Also the two ways a
-- membership ends: the owner removes a member, or a member leaves.

-- Memberships and invitations ---------------------------------------------------------------

alter table public.family_member drop constraint family_member_role_check;
alter table public.family_member
  add constraint family_member_role_check check (role in ('owner', 'parent', 'guest'));

-- Who a guest is to the baby, shown to the parents. A guest must have one; nobody else may.
alter table public.family_member
  add column relationship text
    constraint family_member_relationship_check check (
      relationship in ('grandfather', 'grandmother', 'day_carer', 'aunt', 'uncle', 'godfather',
                       'godmother')),
  add constraint family_member_guest_relationship_check
    check ((role = 'guest') = (relationship is not null));

-- The role an invitation gives. Invitations made before this migration were for a parent.
alter table public.invitation
  add column role text not null default 'parent' check (role in ('parent', 'guest'));

-- Access rules ------------------------------------------------------------------------------

-- True if the signed-in user is an active owner or parent of the family, so not a guest.
-- Security definer for the same reason as is_family_member.
create function public.is_family_parent(target_family uuid) returns boolean
language sql stable security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.family_member
    where family_id = target_family
      and user_id = (select auth.uid())
      and role in ('owner', 'parent')
      and status = 'active'
  )
$$;

-- A guest reads only their own membership, so no other member's name reaches their phone.
-- auth.uid() is not wrapped in a subquery here: wrapped, it is worked out once per statement,
-- and this condition has no family check beside it to fall back on.
drop policy "members read their family's members" on public.family_member;
create policy "parents read the members, a guest reads themselves" on public.family_member
  for select to authenticated
  using ((select public.is_family_parent(family_id))
         or (user_id = auth.uid() and status = 'active'));

drop policy "members edit their family's children" on public.child;
create policy "parents edit their family's children" on public.child
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

-- A guest changes and deletes only the entries they logged.
drop policy "members edit entries" on public.entry;
create policy "parents edit entries, a guest edits their own" on public.entry
  for update to authenticated
  using ((select public.is_family_parent(family_id))
         or ((select public.is_family_member(family_id)) and author_id = (select auth.uid())))
  with check ((select public.is_family_parent(family_id))
              or ((select public.is_family_member(family_id)) and author_id = (select auth.uid())));

drop policy "members delete entries" on public.entry;
create policy "parents delete entries, a guest deletes their own" on public.entry
  for delete to authenticated
  using ((select public.is_family_parent(family_id))
         or ((select public.is_family_member(family_id)) and author_id = (select auth.uid())));

-- Memories are for the parents.
drop policy "members read memories" on public.memory;
create policy "parents read memories" on public.memory
  for select to authenticated
  using ((select public.is_family_parent(family_id)));

drop policy "members write memories as themselves" on public.memory;
create policy "parents write memories as themselves" on public.memory
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

drop policy "members edit memories" on public.memory;
create policy "parents edit memories" on public.memory
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

drop policy "members delete memories" on public.memory;
create policy "parents delete memories" on public.memory
  for delete to authenticated
  using ((select public.is_family_parent(family_id)));

-- Invitations -------------------------------------------------------------------------------

drop function public.create_invitation(uuid);

-- Creates a single-use invitation code valid for 72 hours and returns it, withdrawing the
-- family's earlier unused codes so only one works at a time. The code gives the role it was
-- made for, 'parent' or 'guest'; a call without a role makes a parent code, as before guests
-- existed. A family has at most two parents, the owner included, so a parent code is refused
-- while it has two. Only the code's hash is stored. The code is 10 characters from an alphabet
-- without look-alikes (no 0, O, 1, I, L).
create function public.create_invitation(target_family uuid, invited_role text default 'parent')
returns text
language plpgsql security definer
set search_path = ''
as $$
declare
  alphabet constant text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  random_bytes bytea := extensions.gen_random_bytes(10);
  code text := '';
begin
  if not exists (select 1 from public.family_member m
                 where m.family_id = target_family and m.user_id = auth.uid()
                   and m.role = 'owner' and m.status = 'active') then
    raise exception 'only the family owner can invite' using errcode = 'P0001';
  end if;
  if invited_role is null or invited_role not in ('parent', 'guest') then
    raise exception 'an invitation is for a parent or a guest' using errcode = 'P0001';
  end if;

  -- One at a time per family, so two calls at once cannot each leave a working code.
  perform 1 from public.family f where f.id = target_family for no key update;

  if invited_role = 'parent'
     and (select count(*) from public.family_member m
           where m.family_id = target_family and m.role in ('owner', 'parent')
             and m.status = 'active') >= 2 then
    raise exception 'the family already has two parents' using errcode = 'P0001';
  end if;

  update public.invitation i
     set revoked_at = now()
   where i.family_id = target_family and i.used_at is null and i.revoked_at is null;

  for i in 0..9 loop
    code := code || substr(alphabet, get_byte(random_bytes, i) % length(alphabet) + 1, 1);
  end loop;

  insert into public.invitation (family_id, code_hash, created_by, expires_at, role)
    values (target_family, encode(extensions.digest(code, 'sha256'), 'hex'), auth.uid(),
            now() + interval '72 hours', invited_role);
  return code;
end
$$;

drop function public.accept_invitation(text, text);

-- Adds the caller to the invitation's family in the invitation's role, under the given display
-- name, and returns the family's id.
--
-- A guest says who they are to the baby. A guest code sent without a relationship is answered
-- 'relationship needed': the code stays unused and no attempt is counted, so the app can ask
-- and send it again. A relationship sent with a parent code is dropped.
--
-- A code that does not work is answered in `refusal` instead of raised, because raising would
-- roll back the record of the attempt. After five wrong attempts within an hour the caller
-- gets 'too many attempts' whatever code they send. The answer never says why a code failed.
create function public.accept_invitation(code text, display_name text,
                                         relationship text default null)
returns table (family_id uuid, refusal text)
language plpgsql security definer
set search_path = ''
as $$
declare
  caller uuid := auth.uid();
  member_name text := public.checked_display_name(display_name);
  invite public.invitation%rowtype;
  member_relationship text;
begin
  if caller is null then
    raise exception 'not signed in' using errcode = 'P0001';
  end if;
  if exists (select 1 from public.family_member m
             where m.user_id = caller and m.status = 'active') then
    raise exception 'already in a family' using errcode = 'P0001';
  end if;

  -- One at a time per caller, so calls sent at once cannot each slip under the limit.
  perform pg_advisory_xact_lock(hashtextextended(caller::text, 0));

  if (select count(*) from public.invitation_attempt a
       where a.user_id = caller and a.attempted_at > now() - interval '1 hour') >= 5 then
    return query select null::uuid, 'too many attempts'::text;
    return;
  end if;

  select * into invite from public.invitation i
   where i.code_hash = encode(extensions.digest(upper(btrim(code)), 'sha256'), 'hex')
   for update;

  -- A parent code also stops working once the family has two parents: a code made before the
  -- limit existed could otherwise add a third.
  if not found or invite.used_at is not null or invite.revoked_at is not null
     or invite.expires_at <= now()
     or (invite.role = 'parent'
         and (select count(*) from public.family_member m
               where m.family_id = invite.family_id and m.role in ('owner', 'parent')
                 and m.status = 'active') >= 2) then
    insert into public.invitation_attempt (user_id) values (caller);
    return query select null::uuid, 'invitation is not valid'::text;
    return;
  end if;

  if invite.role = 'guest' then
    if accept_invitation.relationship is null then
      return query select null::uuid, 'relationship needed'::text;
      return;
    end if;
    if accept_invitation.relationship not in ('grandfather', 'grandmother', 'day_carer', 'aunt',
                                              'uncle', 'godfather', 'godmother') then
      raise exception 'relationship is not one of the choices' using errcode = 'P0001';
    end if;
    member_relationship := accept_invitation.relationship;
  end if;

  insert into public.family_member (family_id, user_id, role, display_name, relationship)
    values (invite.family_id, caller, invite.role, member_name, member_relationship)
    on conflict on constraint family_member_family_id_user_id_key
    do update set status = 'active', role = excluded.role, joined_at = now(),
                  display_name = excluded.display_name, relationship = excluded.relationship;
  update public.invitation set used_by = caller, used_at = now() where id = invite.id;
  return query select invite.family_id, null::text;
end
$$;

-- Removing and leaving ----------------------------------------------------------------------

-- Removes a member from the caller's family. Owner only, and never the owner themselves. The
-- membership is kept, marked removed, so the member's entries stay with their name; their
-- access ends at once.
create function public.remove_member(member_user uuid) returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  owned_family uuid;
begin
  select m.family_id into owned_family from public.family_member m
   where m.user_id = auth.uid() and m.role = 'owner' and m.status = 'active';
  if owned_family is null then
    raise exception 'only the family owner can remove a member' using errcode = 'P0001';
  end if;
  if member_user = auth.uid() then
    raise exception 'the owner cannot be removed' using errcode = 'P0001';
  end if;
  update public.family_member m
     set status = 'removed'
   where m.family_id = owned_family and m.user_id = member_user and m.status = 'active';
  if not found then
    raise exception 'not a member of the family' using errcode = 'P0001';
  end if;
end
$$;

-- Takes the caller out of their family, with the same result as being removed. The owner
-- cannot leave: the family would have nobody to invite or remove.
create function public.leave_family() returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  caller_role text;
begin
  select m.role into caller_role from public.family_member m
   where m.user_id = auth.uid() and m.status = 'active';
  if caller_role is null then
    raise exception 'not in a family' using errcode = 'P0001';
  end if;
  if caller_role = 'owner' then
    raise exception 'the owner cannot leave the family' using errcode = 'P0001';
  end if;
  update public.family_member m
     set status = 'removed'
   where m.user_id = auth.uid() and m.status = 'active';
end
$$;

revoke all on function public.is_family_parent(uuid) from public, anon;
revoke all on function public.create_invitation(uuid, text) from public, anon;
revoke all on function public.accept_invitation(text, text, text) from public, anon;
revoke all on function public.remove_member(uuid) from public, anon;
revoke all on function public.leave_family() from public, anon;
grant execute on function public.is_family_parent(uuid) to authenticated;
grant execute on function public.create_invitation(uuid, text) to authenticated;
grant execute on function public.accept_invitation(text, text, text) to authenticated;
grant execute on function public.remove_member(uuid) to authenticated;
grant execute on function public.leave_family() to authenticated;
