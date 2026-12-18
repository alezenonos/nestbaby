-- Accounts and family: a display name for each parent, one active invitation at a time, and a
-- limit on wrong invitation attempts.

-- Display names -----------------------------------------------------------------------------

-- What the other parent sees next to entries. Memberships that existed before this migration
-- get a placeholder; every new one must give a name.
alter table public.family_member
  add column display_name text not null default 'Parent'
    check (length(display_name) between 1 and 50);
alter table public.family_member alter column display_name drop default;

-- Trims a display name and refuses one that is blank or longer than 50 characters.
create function public.checked_display_name(display_name text) returns text
language plpgsql immutable
set search_path = ''
as $$
declare
  trimmed text := btrim(coalesce(display_name, ''));
begin
  if length(trimmed) not between 1 and 50 then
    raise exception 'display name must be 1 to 50 characters' using errcode = 'P0001';
  end if;
  return trimmed;
end
$$;

-- Changes the caller's own display name in their family. Memberships have no direct write
-- access, so this is the only way a client changes one.
create function public.set_display_name(display_name text) returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  update public.family_member m
     set display_name = public.checked_display_name(set_display_name.display_name)
   where m.user_id = auth.uid() and m.status = 'active';
  if not found then
    raise exception 'not in a family' using errcode = 'P0001';
  end if;
end
$$;

-- Families ----------------------------------------------------------------------------------

drop function public.create_family(uuid, text, date);

-- Creates a family with its baby profile and makes the caller its owner, under the given
-- display name. The phone chooses the child's id, as it does for every synced row.
create function public.create_family(child_id uuid, child_name text, birth_date date,
                                     display_name text)
returns table (family_id uuid)
language plpgsql security definer
set search_path = ''
as $$
declare
  caller uuid := auth.uid();
  new_family uuid := gen_random_uuid();
  member_name text := public.checked_display_name(display_name);
begin
  if caller is null then
    raise exception 'not signed in' using errcode = 'P0001';
  end if;
  if exists (select 1 from public.family_member m
             where m.user_id = caller and m.status = 'active') then
    raise exception 'already in a family' using errcode = 'P0001';
  end if;

  insert into public.family (id) values (new_family);
  insert into public.family_member (family_id, user_id, role, display_name)
    values (new_family, caller, 'owner', member_name);
  insert into public.child (id, family_id, name, birth_date)
    values (create_family.child_id, new_family, child_name, create_family.birth_date);

  return query select new_family;
end
$$;

-- Invitations -------------------------------------------------------------------------------

-- Creates a single-use invitation code valid for 72 hours and returns it, withdrawing the
-- family's earlier unused codes so only one works at a time. Only the code's hash is stored.
-- The code is 10 characters from an alphabet without look-alikes (no 0, O, 1, I, L).
create or replace function public.create_invitation(target_family uuid) returns text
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

  -- One at a time per family, so two calls at once cannot each leave a working code.
  perform 1 from public.family f where f.id = target_family for no key update;

  update public.invitation i
     set revoked_at = now()
   where i.family_id = target_family and i.used_at is null and i.revoked_at is null;

  for i in 0..9 loop
    code := code || substr(alphabet, get_byte(random_bytes, i) % length(alphabet) + 1, 1);
  end loop;

  insert into public.invitation (family_id, code_hash, created_by, expires_at)
    values (target_family, encode(extensions.digest(code, 'sha256'), 'hex'), auth.uid(),
            now() + interval '72 hours');
  return code;
end
$$;

-- Wrong invitation attempts, kept to limit guessing. Server only: not synced, no client access.
create table public.invitation_attempt (
  id           uuid primary key default gen_random_uuid(),
  user_id      uuid not null references auth.users (id) on delete cascade,
  attempted_at timestamptz not null default now()
);

create index invitation_attempt_recent on public.invitation_attempt (user_id, attempted_at);

alter table public.invitation_attempt enable row level security;
revoke all on public.invitation_attempt from anon, authenticated;

drop function public.accept_invitation(text);

-- Adds the caller to the invitation's family as a parent, under the given display name, and
-- returns the family's id.
--
-- A code that does not work is answered in `refusal` instead of raised, because raising would
-- roll back the record of the attempt. After five wrong attempts within an hour the caller
-- gets 'too many attempts' whatever code they send. The answer never says why a code failed.
create function public.accept_invitation(code text, display_name text)
returns table (family_id uuid, refusal text)
language plpgsql security definer
set search_path = ''
as $$
declare
  caller uuid := auth.uid();
  member_name text := public.checked_display_name(display_name);
  invite public.invitation%rowtype;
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

  if not found or invite.used_at is not null or invite.revoked_at is not null
     or invite.expires_at <= now() then
    insert into public.invitation_attempt (user_id) values (caller);
    return query select null::uuid, 'invitation is not valid'::text;
    return;
  end if;

  insert into public.family_member (family_id, user_id, role, display_name)
    values (invite.family_id, caller, 'parent', member_name)
    on conflict on constraint family_member_family_id_user_id_key
    do update set status = 'active', role = 'parent', joined_at = now(),
                  display_name = excluded.display_name;
  update public.invitation set used_by = caller, used_at = now() where id = invite.id;
  return query select invite.family_id, null::text;
end
$$;

revoke all on function public.checked_display_name(text) from public, anon, authenticated;
revoke all on function public.set_display_name(text) from public, anon;
revoke all on function public.create_family(uuid, text, date, text) from public, anon;
revoke all on function public.accept_invitation(text, text) from public, anon;
grant execute on function public.set_display_name(text) to authenticated;
grant execute on function public.create_family(uuid, text, date, text) to authenticated;
grant execute on function public.accept_invitation(text, text) to authenticated;
