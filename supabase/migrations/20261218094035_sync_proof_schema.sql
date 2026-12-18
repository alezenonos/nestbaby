-- Schema for the two-phone sync proof, following docs/superpowers/specs/2026-12-18-sync-design.md.
--
-- Phones read and write family data through the sync service: it streams rows from the
-- `powersync` publication, and the phone uploads its queued changes straight to these tables,
-- where row-level security decides what is allowed. Creating a family and joining one go
-- through the functions at the end instead, because they need checks a row rule cannot express.
--
-- The sync service's database role is created here without a password. Set one by hand in the
-- hosted project's SQL editor; it never goes in this repository.

-- Tables ------------------------------------------------------------------------------------

create table public.family (
  id         uuid primary key,
  created_at timestamptz not null default now()
);

-- `id` is its own column because every synced row needs a single-column id.
create table public.family_member (
  id        uuid primary key default gen_random_uuid(),
  family_id uuid not null references public.family (id) on delete cascade,
  user_id   uuid not null references auth.users (id) on delete cascade,
  role      text not null check (role in ('owner', 'parent')),
  status    text not null default 'active' check (status in ('active', 'removed')),
  joined_at timestamptz not null default now(),
  unique (family_id, user_id)
);

-- In the first release an account belongs to one family at a time.
create unique index family_member_one_active_family
  on public.family_member (user_id) where status = 'active';

create table public.invitation (
  id         uuid primary key default gen_random_uuid(),
  family_id  uuid not null references public.family (id) on delete cascade,
  code_hash  text not null unique,
  created_by uuid references auth.users (id) on delete set null,
  expires_at timestamptz not null,
  used_by    uuid references auth.users (id) on delete set null,
  used_at    timestamptz,
  revoked_at timestamptz
);

create table public.child (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  name       text not null check (length(name) between 1 and 100),
  birth_date date not null,
  -- Lets entries and memories reference (child, family) together, so a row can only point
  -- at a child of its own family.
  unique (id, family_id)
);

-- Authors are kept when an account is deleted, so `author_id` has no foreign key: the
-- timeline shows a former member instead.
create table public.entry (
  id          uuid primary key,
  family_id   uuid not null references public.family (id) on delete cascade,
  child_id    uuid not null,
  type        text not null check (type in (
                'bottle', 'breastfeed', 'solids', 'nappy', 'medicine', 'temperature', 'vaccine')),
  occurred_at timestamptz not null,
  ended_at    timestamptz check (ended_at is null or ended_at >= occurred_at),
  time_zone   text not null check (length(time_zone) between 1 and 64),
  details     jsonb not null default '{}' check (jsonb_typeof(details) = 'object'),
  author_id   uuid not null,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  foreign key (child_id, family_id) references public.child (id, family_id) on delete cascade
);

create index entry_family_occurred_at on public.entry (family_id, occurred_at desc);

create table public.memory (
  id          uuid primary key,
  family_id   uuid not null references public.family (id) on delete cascade,
  child_id    uuid not null,
  title       text not null check (length(title) between 1 and 200),
  occurred_on date not null,
  note        text check (length(note) <= 10000),
  author_id   uuid not null,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  foreign key (child_id, family_id) references public.child (id, family_id) on delete cascade
);

create index memory_family_occurred_on on public.memory (family_id, occurred_on desc);
create index family_member_family on public.family_member (family_id);
create index invitation_family on public.invitation (family_id);

-- Server-set fields -------------------------------------------------------------------------

-- The server owns created_at and updated_at, a new record's author is whoever sends it, and an
-- edit never changes who wrote a record, whatever the phone sends. Setting the author on insert
-- also lets the other parent's edit arrive as an upsert: the proposed row passes the insert rule
-- before the conflict turns it into an update.
create function public.set_record_times() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if tg_op = 'INSERT' then
    new.created_at := now();
    new.author_id := coalesce(auth.uid(), new.author_id);
  else
    new.created_at := old.created_at;
    new.author_id := old.author_id;
  end if;
  new.updated_at := now();
  return new;
end
$$;

create trigger entry_set_record_times
  before insert or update on public.entry
  for each row execute function public.set_record_times();

create trigger memory_set_record_times
  before insert or update on public.memory
  for each row execute function public.set_record_times();

-- Access rules ------------------------------------------------------------------------------

-- True if the signed-in user is an active member of the family. Security definer so the
-- membership lookup is not itself filtered by family_member's own rules.
create function public.is_family_member(target_family uuid) returns boolean
language sql stable security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.family_member
    where family_id = target_family
      and user_id = (select auth.uid())
      and status = 'active'
  )
$$;

alter table public.family        enable row level security;
alter table public.family_member enable row level security;
alter table public.invitation    enable row level security;
alter table public.child         enable row level security;
alter table public.entry         enable row level security;
alter table public.memory        enable row level security;

-- Clients get exactly the access below. The signed-out role gets none, and invitations are
-- reachable only through the functions.
revoke all on public.family, public.family_member, public.invitation,
              public.child, public.entry, public.memory
  from anon, authenticated;

grant select on public.family, public.family_member to authenticated;
grant select, update on public.child to authenticated;
grant select, insert, update, delete on public.entry, public.memory to authenticated;

create policy "members read their family" on public.family
  for select to authenticated
  using ((select public.is_family_member(id)));

create policy "members read their family's members" on public.family_member
  for select to authenticated
  using ((select public.is_family_member(family_id)));

create policy "members read their family's children" on public.child
  for select to authenticated
  using ((select public.is_family_member(family_id)));

create policy "members edit their family's children" on public.child
  for update to authenticated
  using ((select public.is_family_member(family_id)))
  with check ((select public.is_family_member(family_id)));

create policy "members read entries" on public.entry
  for select to authenticated
  using ((select public.is_family_member(family_id)));

create policy "members log entries as themselves" on public.entry
  for insert to authenticated
  with check ((select public.is_family_member(family_id)) and author_id = (select auth.uid()));

create policy "members edit entries" on public.entry
  for update to authenticated
  using ((select public.is_family_member(family_id)))
  with check ((select public.is_family_member(family_id)));

create policy "members delete entries" on public.entry
  for delete to authenticated
  using ((select public.is_family_member(family_id)));

create policy "members read memories" on public.memory
  for select to authenticated
  using ((select public.is_family_member(family_id)));

create policy "members write memories as themselves" on public.memory
  for insert to authenticated
  with check ((select public.is_family_member(family_id)) and author_id = (select auth.uid()));

create policy "members edit memories" on public.memory
  for update to authenticated
  using ((select public.is_family_member(family_id)))
  with check ((select public.is_family_member(family_id)));

create policy "members delete memories" on public.memory
  for delete to authenticated
  using ((select public.is_family_member(family_id)));

-- Family and invitation functions -----------------------------------------------------------
-- They raise SQLSTATE P0001 with a short message for every refusal the app should explain.

-- Creates a family with its baby profile and makes the caller its owner. The phone chooses the
-- child's id, as it does for every synced row.
create function public.create_family(child_id uuid, child_name text, birth_date date)
returns table (family_id uuid)
language plpgsql security definer
set search_path = ''
as $$
declare
  caller uuid := auth.uid();
  new_family uuid := gen_random_uuid();
begin
  if caller is null then
    raise exception 'not signed in' using errcode = 'P0001';
  end if;
  if exists (select 1 from public.family_member m
             where m.user_id = caller and m.status = 'active') then
    raise exception 'already in a family' using errcode = 'P0001';
  end if;

  insert into public.family (id) values (new_family);
  insert into public.family_member (family_id, user_id, role)
    values (new_family, caller, 'owner');
  insert into public.child (id, family_id, name, birth_date)
    values (create_family.child_id, new_family, child_name, create_family.birth_date);

  return query select new_family;
end
$$;

-- Creates a single-use invitation code valid for 72 hours and returns it. Only its hash is
-- stored. The code is 10 characters from an alphabet without look-alikes (no 0, O, 1, I, L).
create function public.create_invitation(target_family uuid) returns text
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

  for i in 0..9 loop
    code := code || substr(alphabet, get_byte(random_bytes, i) % length(alphabet) + 1, 1);
  end loop;

  insert into public.invitation (family_id, code_hash, created_by, expires_at)
    values (target_family, encode(extensions.digest(code, 'sha256'), 'hex'), auth.uid(),
            now() + interval '72 hours');
  return code;
end
$$;

-- Withdraws an unused invitation of the caller's family.
create function public.revoke_invitation(code text) returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  update public.invitation i
     set revoked_at = now()
   where i.code_hash = encode(extensions.digest(upper(trim(code)), 'sha256'), 'hex')
     and i.used_at is null
     and exists (select 1 from public.family_member m
                 where m.family_id = i.family_id and m.user_id = auth.uid()
                   and m.role = 'owner' and m.status = 'active');
  if not found then
    raise exception 'invitation not found' using errcode = 'P0001';
  end if;
end
$$;

-- Adds the caller to the invitation's family as a parent and returns the family's id.
create function public.accept_invitation(code text) returns uuid
language plpgsql security definer
set search_path = ''
as $$
declare
  caller uuid := auth.uid();
  invite public.invitation%rowtype;
begin
  if caller is null then
    raise exception 'not signed in' using errcode = 'P0001';
  end if;

  select * into invite from public.invitation i
   where i.code_hash = encode(extensions.digest(upper(trim(code)), 'sha256'), 'hex')
   for update;

  if not found or invite.used_at is not null or invite.revoked_at is not null
     or invite.expires_at <= now() then
    raise exception 'invitation is not valid' using errcode = 'P0001';
  end if;
  if exists (select 1 from public.family_member m
             where m.user_id = caller and m.status = 'active') then
    raise exception 'already in a family' using errcode = 'P0001';
  end if;

  insert into public.family_member (family_id, user_id, role)
    values (invite.family_id, caller, 'parent')
    on conflict (family_id, user_id) do update set status = 'active', role = 'parent',
                                                   joined_at = now();
  update public.invitation set used_by = caller, used_at = now() where id = invite.id;
  return invite.family_id;
end
$$;

revoke all on function public.set_record_times() from public, anon, authenticated;
revoke all on function public.is_family_member(uuid) from public, anon;
revoke all on function public.create_family(uuid, text, date) from public, anon;
revoke all on function public.create_invitation(uuid) from public, anon;
revoke all on function public.revoke_invitation(text) from public, anon;
revoke all on function public.accept_invitation(text) from public, anon;
grant execute on function public.is_family_member(uuid) to authenticated;
grant execute on function public.create_family(uuid, text, date) to authenticated;
grant execute on function public.create_invitation(uuid) to authenticated;
grant execute on function public.revoke_invitation(text) to authenticated;
grant execute on function public.accept_invitation(text) to authenticated;

-- Replication for the sync service ----------------------------------------------------------

-- Reads every row of the synced tables (it filters per user itself) and nothing else.
-- No password here: set it by hand in the hosted project.
-- Created only if missing, so a role made earlier by hand is reused (and keeps its password).
do $$
begin
  if not exists (select from pg_roles where rolname = 'powersync_role') then
    create role powersync_role;
  end if;
end
$$;
alter role powersync_role with replication bypassrls login;
grant usage on schema public to powersync_role;
grant select on public.family, public.family_member, public.child, public.entry, public.memory
  to powersync_role;

-- The publication must be named `powersync`. Invitations stay out of it. One made earlier by
-- hand is reused, with its tables set to exactly these.
do $$
begin
  if exists (select from pg_publication where pubname = 'powersync') then
    alter publication powersync set table
      public.family, public.family_member, public.child, public.entry, public.memory;
  else
    create publication powersync for table
      public.family, public.family_member, public.child, public.entry, public.memory;
  end if;
end
$$;
