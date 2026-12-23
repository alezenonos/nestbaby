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
select t.check((select count(*) = 2 from storage.objects), 'the files wait for the clean-up');
delete from public.family where id = t.v('family_a');
select t.check((select count(*) = 1 from vault.secrets where name like 'photo_key:%'), 'a deleted family''s keys leave the vault');
-- The clean-up clears files only with a note of the delete, however the photo went.
select t.check((select array_agg(id order by id) = array[t.v('photo_1'), t.v('photo_2')] from public.deleted_photo),
  'every deleted photo leaves a note that outlives its family');
select t.check(
  (select array_agg(attname::text order by attnum) = array['id', 'deleted_at'] from pg_attribute
    where attrelid = 'public.deleted_photo'::regclass and attnum > 0),
  'the note holds only a random id and the time');
select t.check(
  not has_table_privilege('authenticated', 'public.deleted_photo', 'select, insert, update, delete')
  and not has_table_privilege('anon', 'public.deleted_photo', 'select, insert, update, delete')
  and (select relrowsecurity from pg_class where oid = 'public.deleted_photo'::regclass),
  'phones cannot reach the notes');
update public.deleted_photo set deleted_at = now() - interval '39 days' where id = t.v('photo_1');

-- The last parent's account takes the family with it, photos included.
set role authenticated;
select t.sign_in(:'carol');
select t.changes(t.add_photo('photo_3', 'family_b', 'memory_b', :'carol'), 1, 'the other family adds a photo');
reset role;
select public.remove_account(:'carol', true);
select t.check(
  (select deleted_at < now() - interval '38 days' from public.deleted_photo where id = t.v('photo_1'))
  and exists (select 1 from public.deleted_photo where id = t.v('photo_3')),
  'a family that goes later does not change the date of an earlier delete');
select t.check((select count(*) = 0 from public.photo) and (select count(*) = 0 from public.photo_key)
           and (select count(*) = 0 from vault.secrets where name like 'photo_key:%'),
  'the last parent''s account takes the photo records and the keys with it');
