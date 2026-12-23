# Photos, part 1 (server) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The server can hold a memory's photos, keep each family's key, and refuse both to everyone but the family's active parents.

**Architecture:** One migration adds `photo` and `photo_key`, a `photo_keys()` function over the vault, and access rules for the file store that depend on the photo's record. The sync filter sends `photo` to parents. The app only learns the table's columns, because a unit test holds its table list to the published tables.

**Tech Stack:** Postgres 17 (hosted), row-level security, the hosted vault and file store, the repository's plain-Postgres tests.

**Spec:** `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`

## Global Constraints

- Applied migrations are never edited; this one's number must be newer than the newest on `main`.
- Applying anything to the live project needs the human partner's yes.
- Live order: migration, then sync filter, then (part 3) the app. Until part 3 nothing uses it.
- Checks that protect family separation are labelled `C2`.

## Review Focus

1. A photo's record pointing at another family's memory or key: refused by the foreign keys.
2. A file uploaded before its record, or under another name or family: refused.
3. Two phones asking for the first key at the same moment: one key (the family row is locked). Checked by hand with six connections at once; the test files use one.
4. Deleting a whole family: records, key rows and vault secrets go; files stay for the nightly job.
5. The test vault does not encrypt. That the hosted one does is the provider's claim, checked only by reading its documentation.

---

### Task 1: Stand-ins for the vault and file store

**Files:** Modify `supabase/tests/hosted_shim.sql`

- [ ] **Step 1:** Append:

```sql
-- The vault, with the hosted function's and view's names. Nothing is encrypted here: the tests
-- check who can reach a key, not the hosted encryption.
create schema if not exists vault;
create table if not exists vault.secrets (
  id     uuid primary key default gen_random_uuid(),
  name   text unique,
  secret text not null
);
create or replace view vault.decrypted_secrets as
  select id, name, secret, secret as decrypted_secret from vault.secrets;
create or replace function vault.create_secret(new_secret text, new_name text default null,
  new_description text default '', new_key_id uuid default null) returns uuid
language sql
as $$ insert into vault.secrets (name, secret) values (new_name, new_secret) returning id $$;

-- File storage: the columns the access rules use, with the client role's hosted grants.
create schema if not exists storage;
create table if not exists storage.buckets (
  id                 text primary key,
  name               text not null,
  public             boolean default false,
  file_size_limit    bigint,
  allowed_mime_types text[]
);
create table if not exists storage.objects (
  id        uuid primary key default gen_random_uuid(),
  bucket_id text references storage.buckets (id),
  name      text,
  unique (bucket_id, name)
);
alter table storage.objects enable row level security;
grant usage on schema storage to anon, authenticated;
grant select, insert, update, delete on storage.objects to anon, authenticated;
```

- [ ] **Step 2:** Run `supabase/tests/run.sh`. Expected: every existing check still passes.

### Task 2: Failing access tests, then the migration

**Files:** Create `supabase/tests/photos.test.sql`, `supabase/tests/photo_keys.test.sql` (added after review: races and a restore), `supabase/migrations/20261223100000_photos.sql`; modify `supabase/tests/sync_proof_schema.test.sql`, `powersync/sync-config.yaml`

**Interfaces:** Produces `public.photo_keys(target_family uuid)` returning `(key_id uuid, secret text, in_use boolean)`, table `public.photo`, bucket `photos` with names `<family_id>/<photo_id>/small|full`. Part 3 consumes all three.

- [ ] **Step 1:** Write `supabase/tests/photos.test.sql`:

```sql
-- Tests for photos on memories (C2): only a family's active parents get its photo records, keys and
-- files, a parent who goes takes no usable key for later photos, and deletes win.
-- Run with supabase/tests/run.sh; any failed check stops the run.
--
-- Family A: alice (owner), bob (parent) and gina (guest). Family B: carol (owner).

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

create schema t;
grant usage on schema t to authenticated;

create function t.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function t.fails_with(statement text, expected_state text, what text) returns void
language plpgsql as $$
begin
  begin
    execute statement;
  exception when others then
    if sqlstate = expected_state then
      raise notice 'ok: %', what;
      return;
    end if;
    raise exception 'FAILED: % (got % %, expected %)', what, sqlstate, sqlerrm, expected_state;
  end;
  raise exception 'FAILED: % (statement succeeded)', what;
end
$$;

-- Runs a statement as the current role and passes only if it changes this many rows.
create function t.changes(statement text, expected bigint, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform t.check(n = expected, what);
end
$$;

create function t.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

create table t.vars (name text primary key, value uuid);
grant all on t.vars to authenticated;
create function t.v(var_name text) returns uuid
language sql stable as $$ select value from t.vars where name = var_name $$;
grant execute on all functions in schema t to authenticated;

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set carol '00000000-0000-0000-0000-0000000000c1'
\set dan   '00000000-0000-0000-0000-0000000000d1'
\set gina  '00000000-0000-0000-0000-0000000000f1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'gina'), (:'dan');

insert into t.vars values
  ('child_a',  'aaaaaaaa-0000-4000-8000-000000000001'),
  ('memory_a', 'aaaaaaaa-0000-4000-8000-000000000021'),
  ('memory_gone', 'aaaaaaaa-0000-4000-8000-000000000022'),
  ('photo_1',  'aaaaaaaa-0000-4000-8000-000000000041'),
  ('photo_2',  'aaaaaaaa-0000-4000-8000-000000000042'),
  ('photo_3',  'aaaaaaaa-0000-4000-8000-000000000043'),
  ('child_b',  'bbbbbbbb-0000-4000-8000-000000000001'),
  ('memory_b', 'bbbbbbbb-0000-4000-8000-000000000021');

set role authenticated;
select t.sign_in(:'alice');
insert into t.vars select 'family_a', family_id
  from public.create_family(t.v('child_a'), 'Mia', '2026-10-01', 'Alex');
select t.sign_in(:'carol');
insert into t.vars select 'family_b', family_id
  from public.create_family(t.v('child_b'), 'Leo', '2026-09-15', 'Chris');
reset role;
insert into public.family_member (family_id, user_id, role, display_name, relationship) values
  (t.v('family_a'), :'bob', 'parent', 'Bob', null),
  (t.v('family_a'), :'gina', 'guest', 'Gina', 'grandmother');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id) values
  (t.v('memory_a'), t.v('family_a'), t.v('child_a'), 'First walk', '2026-12-06', :'alice'),
  (t.v('memory_gone'), t.v('family_a'), t.v('child_a'), 'Deleted', '2026-12-07', :'alice'),
  (t.v('memory_b'), t.v('family_b'), t.v('child_b'), 'First smile', '2026-12-06', :'carol');
-- The key in use, as a phone would send it back.
create function t.key(family text) returns uuid
language sql security definer as $$
  select id from public.photo_key where family_id = t.v(family) and retired_at is null $$;
create function t.add_photo(photo text, family text, memory text, sender uuid) returns text
language sql as $$
  select format('insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
                 values (%L, %L, %L, %L, ''locked'', %L) on conflict do nothing',
                t.v(photo), t.v(family), t.v(memory), t.key(family), sender) $$;
create function t.path(family text, photo text, size text) returns text
language sql as $$ select t.v(family) || '/' || t.v(photo) || '/' || size $$;
create function t.add_file(path text) returns text
language sql as $$
  select format('insert into storage.objects (bucket_id, name) values (''photos'', %L)', path) $$;
grant execute on all functions in schema t to authenticated;
grant usage on schema t to anon;
set role authenticated;

-- Keys ----------------------------------------------------------------------------------------

select t.sign_in(:'alice');
create temp table first_key as select * from public.photo_keys(t.v('family_a'));
select t.check((select count(*) = 1 and bool_and(in_use) and bool_and(length(decode(secret, 'base64')) = 32)
                  from first_key), 'C2 a parent gets one 256-bit key, made on first use');
select t.sign_in(:'bob');
select t.check((select k.secret = f.secret from public.photo_keys(t.v('family_a')) k, first_key f),
  'C2 the other parent gets the same key');
select t.sign_in(:'gina');
select t.fails_with(format('select * from public.photo_keys(%L)', t.v('family_a')), 'P0001',
  'C2 a guest gets no key');
select t.sign_in(:'carol');
select t.fails_with(format('select * from public.photo_keys(%L)', t.v('family_a')), 'P0001',
  'C2 another family''s parent gets no key');
select t.check((select k.secret <> f.secret from public.photo_keys(t.v('family_b')) k, first_key f),
  'C2 each family has its own key');
select t.fails_with('select * from public.photo_key', '42501', 'C2 the key table is closed to phones');
select t.fails_with('select * from vault.decrypted_secrets', '42501', 'C2 the vault is closed to phones');

-- Records -------------------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.changes(t.add_photo('photo_1', 'family_a', 'memory_a', :'alice'), 1, 'a parent adds a photo');
select t.changes(t.add_photo('photo_1', 'family_a', 'memory_a', :'alice'), 0, 'sending it again changes nothing');
select t.fails_with(format($$update public.photo set memory_id = %L$$, t.v('memory_gone')), '42501',
  'a photo cannot be changed');
select t.fails_with(
  format('insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
          values (gen_random_uuid(), %L, %L, %L, ''locked'', %L)',
         t.v('family_a'), t.v('memory_b'), t.key('family_a'), :'alice'), '23503',
  'C2 a photo cannot point at another family''s memory');
select t.fails_with(
  format('insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
          values (gen_random_uuid(), %L, %L, %L, ''locked'', %L)',
         t.v('family_a'), t.v('memory_a'), t.key('family_b'), :'alice'), '23503',
  'C2 a photo cannot use another family''s key');
select t.sign_in(:'bob');
select t.check((select author_id = :'alice' from public.photo where id = t.v('photo_1')),
  'the other parent sees the photo and who added it');
select t.sign_in(:'gina');
select t.check((select count(*) = 0 from public.photo), 'C2 a guest sees no photo');
select t.fails_with(t.add_photo('photo_2', 'family_a', 'memory_a', :'gina'), '42501', 'C2 a guest adds no photo');
-- Without a condition, so that only the delete rule stands in the way.
select t.changes('delete from public.photo', 0, 'C2 a guest removes no photo');
select t.sign_in(:'carol');
select t.check((select count(*) = 0 from public.photo), 'C2 another family sees no photo');
select t.fails_with(t.add_photo('photo_2', 'family_a', 'memory_a', :'carol'), '42501',
  'C2 another family adds no photo');

-- Files ---------------------------------------------------------------------------------------

select t.sign_in(:'gina');
select t.fails_with(t.add_file(t.path('family_a', 'photo_1', 'small')), '42501', 'C2 a guest stores no file');
select t.sign_in(:'carol');
select t.fails_with(t.add_file(t.path('family_a', 'photo_1', 'small')), '42501',
  'C2 another family stores no file');
select t.sign_in(:'alice');
select t.changes(t.add_file(t.path('family_a', 'photo_1', 'small')), 1, 'a parent stores the small file');
select t.changes(t.add_file(t.path('family_a', 'photo_1', 'full')), 1, 'a parent stores the full file');
select t.fails_with(t.add_file(t.path('family_a', 'photo_1', 'other')), '42501', 'no other file name is accepted');
select t.fails_with(t.add_file(t.path('family_a', 'photo_2', 'small')), '42501',
  'no file is accepted without its photo''s record');
select t.fails_with(t.add_file(t.path('family_b', 'photo_1', 'small')), '42501',
  'C2 no file is accepted in another family''s folder');
select t.fails_with(t.add_file('photo.jpg'), '42501', 'a file name of another shape is refused');
select t.changes('update storage.objects set name = name', 0, 'a stored file cannot be replaced');
select t.changes('delete from storage.objects', 0, 'a phone cannot delete a stored file');
select t.sign_in(:'bob');
select t.check((select count(*) = 2 from storage.objects), 'the other parent reads both files');
select t.sign_in(:'gina');
select t.check((select count(*) = 0 from storage.objects), 'C2 a guest reads no file');
select t.sign_in(:'carol');
select t.check((select count(*) = 0 from storage.objects), 'C2 another family reads no file');
set role anon;
select set_config('request.jwt.claims', '', false);
select t.check((select count(*) = 0 from storage.objects), 'C2 someone signed out reads no file');
set role authenticated;

-- A parent goes ---------------------------------------------------------------------------------

select t.sign_in(:'gina');
select public.leave_family();
select t.sign_in(:'alice');
select t.check((select count(*) = 1 from public.photo_keys(t.v('family_a'))), 'a guest leaving keeps the key');
select public.remove_member(:'bob');
select t.sign_in(:'bob');
select t.fails_with(format('select * from public.photo_keys(%L)', t.v('family_a')), 'P0001',
  'C2 a removed parent gets no key');
select t.check((select count(*) = 0 from public.photo) and (select count(*) = 0 from storage.objects),
  'C2 a removed parent reads no photo and no file');
select t.sign_in(:'alice');
select t.check(
  (select count(*) = 2 and count(*) filter (where k.in_use) = 1
          and bool_and(k.in_use = (k.secret <> f.secret))
     from public.photo_keys(t.v('family_a')) k, first_key f),
  'C2 after a parent is removed new photos get a new key, and the old one still opens old photos');

-- An account that is deleted takes its membership with it.
reset role;
insert into public.family_member (family_id, user_id, role, display_name)
  values (t.v('family_a'), :'dan', 'parent', 'Dan');
select public.remove_account(:'dan', false);
set role authenticated;
select t.check((select count(*) = 3 and count(*) filter (where in_use) = 1
                  from public.photo_keys(t.v('family_a'))),
  'C2 a parent whose account is deleted also leaves an old key behind');

-- Deleting ------------------------------------------------------------------------------------

select t.changes(t.add_photo('photo_2', 'family_a', 'memory_a', :'alice'), 1, 'a second photo');
select t.changes(format('delete from public.photo where id = %L', t.v('photo_2')), 1, 'a parent removes a photo');
select t.changes(t.add_photo('photo_2', 'family_a', 'memory_a', :'alice'), 0, 'a removed photo does not come back');
select t.changes(format('delete from public.memory where id = %L', t.v('memory_gone')), 1, 'a memory is deleted');
select t.changes(t.add_photo('photo_3', 'family_a', 'memory_gone', :'alice'), 0,
  'a photo for a deleted memory is dropped without an error');
select t.changes(format('delete from public.memory where id = %L', t.v('memory_a')), 1, 'its memory is deleted');
select t.check((select count(*) = 0 from public.photo) and (select count(*) = 0 from storage.objects),
  'a deleted memory''s photo and its files can no longer be read');

reset role;
select t.check((select count(*) = 2 from storage.objects), 'the files wait for the nightly job');
delete from public.family where id = t.v('family_a');
select t.check((select count(*) = 1 from vault.secrets), 'a deleted family''s keys leave the vault');

-- The last parent's account takes the family with it, photos included.
set role authenticated;
select t.sign_in(:'carol');
select t.changes(t.add_photo('photo_3', 'family_b', 'memory_b', :'carol'), 1, 'the other family adds a photo');
reset role;
select public.remove_account(:'carol', true);
select t.check((select count(*) = 0 from public.photo) and (select count(*) = 0 from public.photo_key)
           and (select count(*) = 0 from vault.secrets),
  'the last parent''s account takes the photo records and the keys with it');
```

- [ ] **Step 2:** Run `supabase/tests/run.sh`. Expected for `photos.test.sql`: FAIL, `relation "public.photo_key" does not exist`.
- [ ] **Step 3:** Write `supabase/migrations/20261223100000_photos.sql`:

```sql
-- Photos on memories: which photos a memory has, the keys that unlock them, and who may store and
-- read the files.
--
-- A phone encrypts every photo with a key of its own before upload, and encrypts that key with the
-- family's key (`locked_key`). The family's key is kept in the vault, encrypted at rest and apart
-- from the files, and is given only to the family's active parents.

-- The families' keys. The secret itself is in the vault under the name 'photo_key:<id>'.
create table public.photo_key (
  id         uuid primary key default gen_random_uuid(),
  family_id  uuid not null references public.family (id) on delete cascade,
  created_at timestamptz not null default now(),
  -- Set when a parent is removed or leaves: the key still opens older photos, new ones get a new key.
  retired_at timestamptz,
  unique (id, family_id)
);

create unique index photo_key_one_in_use on public.photo_key (family_id) where retired_at is null;

-- Reached only through photo_keys(); not synced.
alter table public.photo_key enable row level security;
revoke all on public.photo_key from anon, authenticated;

alter table public.memory add constraint memory_id_family unique (id, family_id);

create table public.photo (
  id          uuid primary key,
  family_id   uuid not null references public.family (id) on delete cascade,
  memory_id   uuid not null,
  key_id      uuid not null,
  locked_key  text not null check (length(locked_key) between 1 and 500),
  -- The file name the photo had in another app, so the same photo is not added twice.
  source_name text check (length(source_name) between 1 and 300),
  author_id   uuid not null,
  created_at  timestamptz not null default now(),
  foreign key (memory_id, family_id) references public.memory (id, family_id) on delete cascade,
  foreign key (key_id, family_id) references public.photo_key (id, family_id)
);

create index photo_family on public.photo (family_id);
create index photo_memory on public.photo (memory_id);

-- Keys ----------------------------------------------------------------------------------------

-- The family's keys, for an active parent only. Makes the first key, or the next one after a key
-- was retired. The family row is locked so two phones asking at once get the same key, and before the
-- membership is checked, so a parent being removed at that moment does not get the next key.
create function public.photo_keys(target_family uuid)
returns table (key_id uuid, secret text, in_use boolean)
language plpgsql security definer
set search_path = ''
as $$
declare
  new_key uuid;
begin
  perform 1 from public.family f where f.id = target_family for no key update;
  if not public.is_family_parent(target_family) then
    raise exception 'only a parent can open the photos' using errcode = 'P0001';
  end if;
  -- After a restore a key's row can be back without its secret; it cannot lock new photos.
  update public.photo_key k set retired_at = now()
   where k.family_id = target_family and k.retired_at is null
     and not exists (select 1 from vault.secrets s where s.name = 'photo_key:' || k.id);
  if not exists (select 1 from public.photo_key k
                  where k.family_id = target_family and k.retired_at is null) then
    insert into public.photo_key (family_id) values (target_family) returning id into new_key;
    perform vault.create_secret(
      encode(extensions.gen_random_bytes(32), 'base64'), 'photo_key:' || new_key);
  end if;
  return query
    select k.id, s.decrypted_secret, k.retired_at is null
      from public.photo_key k
      join vault.decrypted_secrets s on s.name = 'photo_key:' || k.id
     where k.family_id = target_family;
end
$$;

revoke all on function public.photo_keys(uuid) from public, anon;
grant execute on function public.photo_keys(uuid) to authenticated;

-- A parent who is removed or leaves has seen the key, so the next photo gets a new one. The family
-- row is locked first, so a key their phone is making at that moment is retired too.
create function public.retire_photo_key() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  perform 1 from public.family f where f.id = old.family_id for no key update;
  update public.photo_key k set retired_at = now()
   where k.family_id = old.family_id and k.retired_at is null;
  return null;
end
$$;

create trigger family_member_retire_photo_key
  after update of status on public.family_member
  for each row
  when (old.status = 'active' and new.status <> 'active' and old.role <> 'guest')
  execute function public.retire_photo_key();

create trigger family_member_deleted_retire_photo_key
  after delete on public.family_member
  for each row
  when (old.status = 'active' and old.role <> 'guest')
  execute function public.retire_photo_key();

-- A key that is deleted, with its family, leaves the vault too.
create function public.forget_photo_key() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  delete from vault.secrets s where s.name = 'photo_key:' || old.id;
  return null;
end
$$;

create trigger photo_key_forget
  after delete on public.photo_key
  for each row execute function public.forget_photo_key();

-- Photo records -------------------------------------------------------------------------------

-- Deletes win: a photo added on one phone while the other deleted it or its memory is dropped
-- without an error. The server sets the author and the time.
create function public.prepare_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  if exists (select 1 from public.deleted_record d where d.id in (new.id, new.memory_id)) then
    return null;
  end if;
  new.author_id := coalesce(auth.uid(), new.author_id);
  new.created_at := now();
  return new;
end
$$;

create trigger photo_prepare
  before insert on public.photo
  for each row execute function public.prepare_photo();

create trigger photo_remember_delete
  after delete on public.photo
  for each row execute function public.remember_delete();

revoke all on function public.retire_photo_key() from public, anon, authenticated;
revoke all on function public.forget_photo_key() from public, anon, authenticated;
revoke all on function public.prepare_photo() from public, anon, authenticated;

-- Parents only, like memories. A photo is added or removed, never changed.
alter table public.photo enable row level security;
revoke all on public.photo from anon, authenticated;
grant select, insert, delete on public.photo to authenticated;

create policy "parents read photos" on public.photo
  for select to authenticated
  using ((select public.is_family_parent(family_id)));

create policy "parents add photos as themselves" on public.photo
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

create policy "parents remove photos" on public.photo
  for delete to authenticated
  using ((select public.is_family_parent(family_id)));

grant select on public.photo to powersync_role;
alter publication powersync add table public.photo;

-- Files ---------------------------------------------------------------------------------------

-- Two files per photo, '<family id>/<photo id>/small' and '<family id>/<photo id>/full'. The
-- bucket is private and takes encrypted files of at most 3 MB.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
  values ('photos', 'photos', false, 3145728, array['application/octet-stream']);

-- True if this is the name of a file of a photo the signed-in user can see. The lookup runs as that
-- user, so the photo table's own rules decide: other families, guests and removed parents find no
-- record. It goes by the photo's id, so the cost does not grow with the number of photos.
create function public.is_visible_photo_file(file_name text) returns boolean
language sql stable
set search_path = ''
as $$
  select exists (
    select 1 from public.photo p
     where p.id = case
             when split_part(file_name, '/', 2) ~ '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
             then split_part(file_name, '/', 2)::uuid
           end
       and file_name in (p.family_id || '/' || p.id || '/small', p.family_id || '/' || p.id || '/full'))
$$;

revoke all on function public.is_visible_photo_file(text) from public, anon;
grant execute on function public.is_visible_photo_file(text) to authenticated;

-- A file can be stored and read only while its photo's record exists. Clients cannot replace or
-- delete a file; the nightly job removes files whose record is gone.
create policy "parents read their family's photo files" on storage.objects
  for select to authenticated
  using (bucket_id = 'photos' and public.is_visible_photo_file(name));

create policy "parents store their family's photo files" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'photos' and public.is_visible_photo_file(name));
```

- [ ] **Step 4:** In `powersync/sync-config.yaml` add under the `memory` query, and add "no photos" to the header comment:

```yaml
      - SELECT * FROM photo WHERE family_id IN my_parent_families
```

- [ ] **Step 5:** In `supabase/tests/sync_proof_schema.test.sql` add `'photo'` to the expected publication list, say "seven", and make the line after the reset check `alter publication powersync add table public.import_batch, public.photo;`.
- [ ] **Step 6:** Run `./gradlew :app:testDebugUnitTest --tests '*SyncedTablesTest'`. Expected: FAIL, `photo` is published but not listed. Add `photo` with its columns to `SyncedTables`, run again. Expected: PASS.
- [ ] **Step 7:** Run `supabase/tests/run.sh`. Expected: PASS, including the sync parity check.
- [ ] **Step 8:** Weaken one rule at a time (parent check in `photo_keys`, the read rule on `photo`, the retire trigger) and confirm a `C2` check fails each time; restore.

### Task 3: Documents, review and pull request

- [ ] **Step 1:** Update the blueprint's step 7 row, `README.md` (`supabase/` description) and the C2 row of `docs/assurance/assessment-plan.md`; write `docs/reports/2026-12-23-photos-server.md` from the template.
- [ ] **Step 2:** Review the diff, run `scripts/local-ci.sh`, open the pull request, and answer review comments about five minutes later.

### Task 4: Live, after merge and with the human partner's yes

- [ ] **Step 1:** Apply the migration. Check with read-only queries: the policies on `storage.objects`, the private bucket, no client access to `photo_key` or the vault, `photo` in the publication.
- [ ] **Step 2:** The human partner pastes the one-line sync filter; run the two-phone tests by hand on `main`.
