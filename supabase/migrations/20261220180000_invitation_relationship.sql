-- The owner can say who a guest is when inviting. The code then carries the relationship: the
-- guest is not asked for one and cannot change it. A guest code made without one still asks the
-- guest when they join.

alter table public.invitation
  add column relationship text
    constraint invitation_relationship_check check (
      relationship in ('grandfather', 'grandmother', 'day_carer', 'aunt', 'uncle', 'godfather',
                       'godmother')),
  add constraint invitation_guest_relationship_check
    check (relationship is null or role = 'guest');

drop function public.create_invitation(uuid, text);

-- Creates a single-use invitation code valid for 72 hours and returns it, withdrawing the
-- family's earlier unused codes so only one works at a time. The code gives the role it was
-- made for, 'parent' or 'guest'; a call without a role makes a parent code. A guest code can
-- carry who the guest is to the baby (`guest_relationship`); it is dropped for a parent code. A
-- family has at most two parents, the owner included, so a parent code is refused while it has
-- two. Only the code's hash is stored. The code is 10 characters from an alphabet without
-- look-alikes (no 0, O, 1, I, L).
create function public.create_invitation(target_family uuid, invited_role text default 'parent',
                                         guest_relationship text default null)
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
  if guest_relationship is not null
     and guest_relationship not in ('grandfather', 'grandmother', 'day_carer', 'aunt', 'uncle',
                                    'godfather', 'godmother') then
    raise exception 'relationship is not one of the choices' using errcode = 'P0001';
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

  insert into public.invitation (family_id, code_hash, created_by, expires_at, role, relationship)
    values (target_family, encode(extensions.digest(code, 'sha256'), 'hex'), auth.uid(),
            now() + interval '72 hours', invited_role,
            case when invited_role = 'guest' then guest_relationship end);
  return code;
end
$$;

-- Adds the caller to the invitation's family in the invitation's role, under the given display
-- name, and returns the family's id.
--
-- A guest has a relationship to the baby. When the invitation carries one, it is used and what
-- the caller sends is ignored. Otherwise the guest says it: a guest code sent without one is
-- answered 'relationship needed', the code stays unused and no attempt is counted, so the app
-- can ask and send it again. A relationship sent with a parent code is dropped.
--
-- A code that does not work is answered in `refusal` instead of raised, because raising would
-- roll back the record of the attempt. After five wrong attempts within an hour the caller
-- gets 'too many attempts' whatever code they send. The answer never says why a code failed.
create or replace function public.accept_invitation(code text, display_name text,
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

  if invite.relationship is not null then
    member_relationship := invite.relationship;
  elsif invite.role = 'guest' then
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

revoke all on function public.create_invitation(uuid, text, text) from public, anon;
grant execute on function public.create_invitation(uuid, text, text) to authenticated;
