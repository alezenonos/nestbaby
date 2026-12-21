-- Tests for bringing in history from another app: who may start and undo an import, that imported
-- rows stay in one family, that importing twice changes nothing, and that every member can tell
-- which rows are hidden. Run with supabase/tests/run.sh; any failed check stops the run.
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
\set gina  '00000000-0000-0000-0000-0000000000f1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'gina');

insert into t.vars values
  ('child_a',  'aaaaaaaa-0000-4000-8000-000000000001'),
  ('entry_1',  'aaaaaaaa-0000-4000-8000-000000000011'),
  ('entry_2',  'aaaaaaaa-0000-4000-8000-000000000012'),
  ('memory_1', 'aaaaaaaa-0000-4000-8000-000000000021'),
  ('import_a', 'aaaaaaaa-0000-4000-8000-000000000031'),
  ('child_b',  'bbbbbbbb-0000-4000-8000-000000000001'),
  ('import_b', 'bbbbbbbb-0000-4000-8000-000000000031');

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
set role authenticated;

-- What the phone sends for one import: the batch, then its rows, each inserted unless it is there.
reset role;
create function t.send_import(sender uuid, details text) returns void
language sql as $$
  insert into public.import_batch (id, family_id, created_by, created_at)
    values (t.v('import_a'), t.v('family_a'), sender, '2020-01-01') on conflict do nothing;
  insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                            author_id, import_id)
    select id, t.v('family_a'), t.v('child_a'), 'nappy', '2026-11-01 08:00+02',
           'Europe/Nicosia', details::jsonb, sender, t.v('import_a')
      from unnest(array[t.v('entry_1'), t.v('entry_2')]) as id
    on conflict do nothing;
  insert into public.memory (id, family_id, child_id, title, occurred_on, author_id, import_id,
                             photo_names)
    values (t.v('memory_1'), t.v('family_a'), t.v('child_a'), 'First smile', '2026-11-20', sender,
            t.v('import_a'), '["smile.jpg"]')
    on conflict do nothing;
$$;
grant execute on function t.send_import(uuid, text) to authenticated;
set role authenticated;

-- Importing ---------------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.send_import(:'alice', '{"kind": "wet"}');
select t.check(
  (select count(*) from public.entry where import_id = t.v('import_a')) = 2
  and (select photo_names = '["smile.jpg"]' from public.memory where id = t.v('memory_1')),
  'a parent''s import saves its entries and memories, with the photo names');
select t.check(
  (select created_by = :'alice' and created_at > '2026-01-01' and undone_at is null
     from public.import_batch where id = t.v('import_a')),
  'the server sets when an import was made');

select t.sign_in(:'bob');
select t.changes(format($$update public.entry set details = '{"kind": "dirty"}' where id = %L$$,
  t.v('entry_1')), 1, 'the other parent corrects an imported entry');
select t.changes(format('delete from public.entry where id = %L', t.v('entry_2')), 1,
  'the other parent deletes an imported entry');
select t.send_import(:'bob', '{"kind": "wet"}');
select t.check(
  (select details = '{"kind": "dirty"}' and author_id = :'alice' from public.entry
    where id = t.v('entry_1')),
  'importing the same file again keeps the correction');
select t.check(
  (select count(*) from public.entry where id = t.v('entry_2')) = 0,
  'importing the same file again does not bring back a deleted entry');

-- Undoing -----------------------------------------------------------------------------------

select t.changes(format('update public.import_batch set undone_at = now() where id = %L',
  t.v('import_a')), 1, 'either parent undoes an import');
select t.sign_in(:'gina');
select t.check(
  (select undone_at is not null from public.import_batch where id = t.v('import_a')),
  'a guest''s phone learns that an import was undone, so it hides the same rows');
select t.changes(format('update public.import_batch set undone_at = null where id = %L',
  t.v('import_a')), 0, 'a guest cannot bring an import back');
select t.sign_in(:'alice');
select t.changes(format('update public.import_batch set undone_at = null where id = %L',
  t.v('import_a')), 1, 'a parent brings an import back');

-- Refused -----------------------------------------------------------------------------------

select t.fails_with(format('update public.import_batch set family_id = %L where id = %L',
  t.v('family_b'), t.v('import_a')), '42501', 'C2 an import never changes family');
select t.fails_with(format('delete from public.import_batch where id = %L', t.v('import_a')),
  '42501', 'an import''s record is never deleted by a phone');
select t.fails_with(format(
  $$insert into public.import_batch (id, family_id, created_by) values (gen_random_uuid(), %L, %L)$$,
  t.v('family_a'), :'bob'), '42501', 'a parent cannot start an import in the other''s name');

select t.sign_in(:'gina');
select t.fails_with(format(
  $$insert into public.import_batch (id, family_id, created_by) values (gen_random_uuid(), %L, %L)$$,
  t.v('family_a'), :'gina'), '42501', 'a guest cannot import');

select t.sign_in(:'carol');
select t.check((select count(*) from public.import_batch) = 0,
  'C2 another family''s import is not visible');
select t.changes(format('update public.import_batch set undone_at = now() where id = %L',
  t.v('import_a')), 0, 'C2 another family''s import cannot be undone');
select t.fails_with(format(
  $$insert into public.import_batch (id, family_id, created_by) values (gen_random_uuid(), %L, %L)$$,
  t.v('family_a'), :'carol'), '42501', 'C2 C5 nobody imports into another family');
select t.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id, import_id)
    values (gen_random_uuid(), %L, %L, 'nappy', now(), 'Europe/Athens', %L, %L)$$,
  t.v('family_b'), t.v('child_b'), :'carol', t.v('import_a')), '23503',
  'C2 C5 an entry cannot belong to another family''s import');

reset role;
select t.fails_with(format($$update public.memory set photo_names = '"smile.jpg"' where id = %L$$,
  t.v('memory_1')), '23514', 'photo names are a list');
delete from public.family where id = t.v('family_a');
select t.check((select count(*) from public.import_batch) = 0,
  'deleting a family deletes its imports');

\echo 'All import checks passed.'
