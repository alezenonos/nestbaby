-- Tests for deleting a family that is still empty: only its owner can, only while they are its only
-- member and nothing is logged, and afterwards they can join another family. Run with
-- supabase/tests/run.sh; any failed check stops the run.
--
-- alice and bob are the same baby's parents and each created a family; gina is a guest; erin has an
-- account but no family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema empty;
grant usage on schema empty to anon, authenticated;

create function empty.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function empty.fails_with(statement text, expected_state text, what text) returns void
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

-- Runs a statement as the current role and passes only if it changes no row.
create function empty.changes_nothing(statement text, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform empty.check(n = 0, what);
end
$$;

-- Signs in as the given user for the rest of the session.
create function empty.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

grant execute on all functions in schema empty to anon, authenticated;

create table empty.vars (name text primary key, value text);
grant all on empty.vars to anon, authenticated;

create function empty.v(var_name text) returns text
language sql stable as $$ select value from empty.vars where name = var_name $$;
grant execute on function empty.v(text) to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a3'),  -- alice
  ('00000000-0000-0000-0000-0000000000b3'),  -- bob
  ('00000000-0000-0000-0000-0000000000e3'),  -- erin
  ('00000000-0000-0000-0000-000000000093');  -- gina

\set alice '00000000-0000-0000-0000-0000000000a3'
\set bob   '00000000-0000-0000-0000-0000000000b3'
\set erin  '00000000-0000-0000-0000-0000000000e3'
\set gina  '00000000-0000-0000-0000-000000000093'

insert into empty.vars values
  ('child_a', 'dddddddd-0000-4000-8000-000000000001'),
  ('entry_a', 'dddddddd-0000-4000-8000-000000000002'),
  ('child_b', 'eeeeeeee-0000-4000-8000-000000000001'),
  ('entry_b', 'eeeeeeee-0000-4000-8000-000000000002'),
  ('memory_b', 'eeeeeeee-0000-4000-8000-000000000003'),
  ('allergy_b', 'eeeeeeee-0000-4000-8000-000000000004');

-- Two families for one baby -----------------------------------------------------------------

set role authenticated;

select empty.sign_in(:'alice');
insert into empty.vars
select 'family_a', family_id::text
  from public.create_family(empty.v('child_a')::uuid, 'Mia', '2026-10-01', 'Alex');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (empty.v('entry_a')::uuid, empty.v('family_a')::uuid, empty.v('child_a')::uuid,
        'nappy', '2026-12-01 08:00+02', 'Europe/Nicosia', '{}', :'alice');
insert into empty.vars values ('code_a', public.create_invitation(empty.v('family_a')::uuid));

select empty.sign_in(:'bob');
insert into empty.vars
select 'family_b', family_id::text
  from public.create_family(empty.v('child_b')::uuid, 'Mia', '2026-10-01', 'Sam');
select empty.fails_with(
  format('select * from public.accept_invitation(%L, %L)', empty.v('code_a'), 'Sam'),
  'P0001', 'a parent who made a second family cannot use the first one''s code');

-- When it is refused ------------------------------------------------------------------------

select empty.sign_in(:'erin');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C2 someone in no family has none to delete');

select empty.sign_in(:'alice');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C4 a family with an entry is not deleted');

select empty.sign_in(:'bob');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values (empty.v('memory_b')::uuid, empty.v('family_b')::uuid, empty.v('child_b')::uuid,
        'First smile', '2026-11-20', :'bob');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C4 a family with a memory is not deleted');
delete from public.memory where id = empty.v('memory_b')::uuid;
insert into public.health_item (id, family_id, child_id, kind, name, author_id)
values (empty.v('allergy_b')::uuid, empty.v('family_b')::uuid, empty.v('child_b')::uuid, 'allergy', 'Egg', :'bob');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C4 a family with something in the health profile is not deleted');
delete from public.health_item where id = empty.v('allergy_b')::uuid;

insert into empty.vars
values ('code_gina', public.create_invitation(empty.v('family_b')::uuid, 'guest', 'grandmother'));
select empty.sign_in(:'gina');
select public.accept_invitation(empty.v('code_gina'), 'Maria');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C2 a member who is not the owner cannot delete the family');
select empty.sign_in(:'bob');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C2 a family with another member is not deleted');
select public.remove_member(:'gina');

reset role;
select empty.check((select count(*) = 2 from public.family), 'after the refusals both families are there');
set role authenticated;

-- Deleting it, then joining the other parent ------------------------------------------------

select empty.sign_in(:'bob');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (empty.v('entry_b')::uuid, empty.v('family_b')::uuid, empty.v('child_b')::uuid,
        'nappy', '2026-12-01 09:00+02', 'Europe/Nicosia', '{}', :'bob');
delete from public.entry where id = empty.v('entry_b')::uuid;
insert into empty.vars values ('code_b', public.create_invitation(empty.v('family_b')::uuid));
select public.delete_family();
select empty.check(
  (select count(*) = 0 from public.family) and (select count(*) = 0 from public.family_member)
  and (select count(*) = 0 from public.child),
  'an owner alone in a family, its only entry and memory deleted again, can delete it');

reset role;
select empty.check(
  (select count(*) = 0 from public.family where id = empty.v('family_b')::uuid)
  and (select count(*) = 0 from public.family_member where family_id = empty.v('family_b')::uuid)
  and (select count(*) = 0 from public.child where family_id = empty.v('family_b')::uuid)
  and (select count(*) = 0 from public.invitation where family_id = empty.v('family_b')::uuid)
  and (select count(*) = 0 from public.deleted_record where family_id = empty.v('family_b')::uuid),
  'nothing of the deleted family is left');
select empty.check(
  (select count(*) = 1 from public.family_member where family_id = empty.v('family_a')::uuid)
  and (select count(*) = 1 from public.child where family_id = empty.v('family_a')::uuid)
  and (select count(*) = 1 from public.entry where family_id = empty.v('family_a')::uuid),
  'C2 the other family is untouched');
set role authenticated;

select empty.sign_in(:'erin');
select empty.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation(empty.v('code_b'), 'Eve')),
  'a code of the deleted family does not work');

select empty.sign_in(:'bob');
select empty.check(
  (select family_id = empty.v('family_a')::uuid and refusal is null
     from public.accept_invitation(empty.v('code_a'), 'Sam')),
  'the parent can then join the other parent''s family');
select empty.check(
  (select count(*) = 1 from public.entry), 'and sees what was logged there');
select empty.fails_with('select public.delete_family()', 'P0001',
  'C2 the other parent cannot delete the family');

-- Signed-out users --------------------------------------------------------------------------

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);
select empty.fails_with('select public.delete_family()', '42501',
  'a signed-out user cannot call delete');
reset role;

\echo 'All delete family checks passed.'
