-- Tests for the sync-proof schema: access rules, server-set fields, invitations and the
-- replication setup. Run with supabase/tests/run.sh; any failed check stops the run.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema tests;
grant usage on schema tests to anon, authenticated;

create function tests.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function tests.fails_with(statement text, expected_state text, what text) returns void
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

create function tests.rows_in(table_name text) returns bigint
language plpgsql as $$
declare n bigint;
begin
  execute format('select count(*) from public.%I', table_name) into n;
  return n;
end
$$;

grant execute on all functions in schema tests to anon, authenticated;

-- Shared values between steps, readable by every role.
create table tests.vars (name text primary key, value text);
grant all on tests.vars to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-00000000000a'),  -- alice
  ('00000000-0000-0000-0000-00000000000b'),  -- bob
  ('00000000-0000-0000-0000-00000000000c'),  -- carol
  ('00000000-0000-0000-0000-00000000000d');  -- dave

\set alice '00000000-0000-0000-0000-00000000000a'
\set bob   '00000000-0000-0000-0000-00000000000b'
\set carol '00000000-0000-0000-0000-00000000000c'
\set dave  '00000000-0000-0000-0000-00000000000d'

-- Replication setup (as the database owner) -------------------------------------------------

select tests.check(
  (select array_agg(tablename::text order by tablename) from pg_publication_tables
    where pubname = 'powersync')
  = array['child', 'entry', 'family', 'family_member', 'memory'],
  'the sync publication holds exactly the five synced tables');

select tests.check(
  (select rolreplication and rolbypassrls and rolcanlogin from pg_roles
    where rolname = 'powersync_role'),
  'the sync role can replicate and read every row');


select tests.check(
  has_table_privilege('powersync_role', 'public.entry', 'select')
  and not has_table_privilege('powersync_role', 'public.entry', 'insert')
  and not has_table_privilege('powersync_role', 'public.invitation', 'select'),
  'the sync role only reads the synced tables');

select tests.check(
  (select relrowsecurity from pg_class where oid = 'public.invitation'::regclass)
  and (select bool_and(relrowsecurity) from pg_class
        where oid in ('public.family'::regclass, 'public.family_member'::regclass,
                      'public.child'::regclass, 'public.entry'::regclass,
                      'public.memory'::regclass)),
  'row-level security is on for every table');

-- Alice creates the family ------------------------------------------------------------------

set role authenticated;
select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);

insert into tests.vars
select 'family', family_id::text from public.create_family(
  '11111111-1111-4111-8111-111111111111', 'Mia', '2026-10-01');
insert into tests.vars values ('child', '11111111-1111-4111-8111-111111111111');

select tests.check(
  (select role = 'owner' and status = 'active' from public.family_member
    where user_id = :'alice'),
  'the creator becomes the active owner');

select tests.check(
  (select count(*) = 1 from public.child where name = 'Mia'),
  'the baby profile is created with the family');

select tests.fails_with(
  $$select public.create_family(gen_random_uuid(), 'Second', '2026-10-01')$$,
  'P0001', 'an account cannot create a second family');

-- Entries: server-set fields and checks -----------------------------------------------------

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id, created_at, updated_at)
values ('22222222-2222-4222-8222-222222222222',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'bottle', '2026-12-18 06:00+02', 'Europe/Nicosia', '{"amount_ml": 120}',
        :'alice', '2000-01-01', '2000-01-01');

select tests.check(
  (select created_at > now() - interval '1 minute' and updated_at = created_at
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'the server sets created_at and updated_at, ignoring the phone''s values');

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('55555555-5555-4555-8555-555555555555',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'nappy', now(), 'Europe/Nicosia', '{}', :'bob');
select tests.check(
  (select author_id = :'alice' from public.entry
    where id = '55555555-5555-4555-8555-555555555555'),
  'a parent cannot log an entry in another person''s name: the sender is the author');
delete from public.entry where id = '55555555-5555-4555-8555-555555555555';

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'sleep', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'an entry type outside the first release is rejected');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'bottle', now(),
            'Europe/Nicosia', '[1]', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'entry details must be an object');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, ended_at,
            time_zone, details, author_id) values (gen_random_uuid(), %L, %L, 'bottle',
            now(), now() - interval '1 hour', 'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'an entry cannot end before it starts');

insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values ('33333333-3333-4333-8333-333333333333',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'First smile', '2026-11-20', :'alice');

select tests.fails_with(
  $$insert into public.family_member (family_id, user_id, role)
    select family_id, '00000000-0000-0000-0000-00000000000c', 'parent'
    from public.family_member limit 1$$,
  '42501', 'a member cannot add people to the family directly');

-- Bob, not yet a member, sees and changes nothing -------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

select tests.check(
  tests.rows_in('family') + tests.rows_in('family_member') + tests.rows_in('child')
  + tests.rows_in('entry') + tests.rows_in('memory') = 0,
  'a non-member sees no family data');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'bottle', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'bob'),
  '42501', 'a non-member cannot log into the family');

update public.entry set details = '{"amount_ml": 1}'
  where id = '22222222-2222-4222-8222-222222222222';
delete from public.entry where id = '22222222-2222-4222-8222-222222222222';

reset role;
select tests.check(
  (select details = '{"amount_ml": 120}' from public.entry
    where id = '22222222-2222-4222-8222-222222222222'),
  'a non-member cannot change or delete an entry');
set role authenticated;

select tests.fails_with(
  'select * from public.invitation', '42501',
  'invitations cannot be read directly');

-- Invitations -------------------------------------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);
select tests.fails_with(
  format('select public.create_invitation(%L)',
         (select value from tests.vars where name = 'family')),
  'P0001', 'only the owner can invite');

select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
insert into tests.vars
select 'code', public.create_invitation((select value::uuid from tests.vars where name = 'family'));
insert into tests.vars
select 'revoked_code',
       public.create_invitation((select value::uuid from tests.vars where name = 'family'));

reset role;
select tests.check(
  (select count(*) = 0 from public.invitation i, tests.vars v
    where v.name = 'code' and i.code_hash = v.value),
  'only a hash of the code is stored');
-- Make a third invitation that has already expired.
insert into tests.vars
select 'expired_code', 'EXPIREDC';
insert into public.invitation (family_id, code_hash, created_by, expires_at)
select (select value::uuid from tests.vars where name = 'family'),
       encode(extensions.digest('EXPIREDC', 'sha256'), 'hex'), :'alice', now() - interval '1 minute';
set role authenticated;

select public.revoke_invitation(
  (select value from tests.vars where name = 'revoked_code'));

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

select tests.fails_with(
  format('select public.accept_invitation(%L)', 'WRONG123'),
  'P0001', 'an unknown code is refused');
select tests.fails_with(
  format('select public.accept_invitation(%L)',
         (select value from tests.vars where name = 'revoked_code')),
  'P0001', 'a revoked code is refused');
select tests.fails_with(
  format('select public.accept_invitation(%L)',
         (select value from tests.vars where name = 'expired_code')),
  'P0001', 'an expired code is refused');

select tests.check(
  public.accept_invitation(lower((select value from tests.vars where name = 'code')))
  = (select value::uuid from tests.vars where name = 'family'),
  'the second parent joins with the code, typed in any case');

select tests.check(
  (select role = 'parent' from public.family_member where user_id = :'bob'),
  'the second parent joins as a parent');

select tests.check(
  tests.rows_in('entry') = 1 and tests.rows_in('memory') = 1 and tests.rows_in('child') = 1
  and tests.rows_in('family_member') = 2,
  'the second parent now sees the family''s data');

select set_config('request.jwt.claims', json_build_object('sub', :'carol')::text, false);
select tests.fails_with(
  format('select public.accept_invitation(%L)',
         (select value from tests.vars where name = 'code')),
  'P0001', 'a code works only once');

-- Edits, attribution and deletes ------------------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

update public.entry
   set details = '{"amount_ml": 150}', author_id = :'bob', created_at = '2000-01-01'
 where id = '22222222-2222-4222-8222-222222222222';

select tests.check(
  (select author_id = :'alice' and created_at > '2000-01-02' and updated_at >= created_at
          and details = '{"amount_ml": 150}'
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'an edit keeps the original author and creation time');

-- The same edit sent as an upsert of the whole row, as a phone may send it.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
select id, family_id, child_id, type, occurred_at, time_zone, '{"amount_ml": 160}', author_id
  from public.entry where id = '22222222-2222-4222-8222-222222222222'
on conflict (id) do update set details = excluded.details;

select tests.check(
  (select author_id = :'alice' and details = '{"amount_ml": 160}'
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'the other parent can edit an entry by upsert, and the author stays');

select tests.fails_with(
  format($$update public.entry set family_id = gen_random_uuid() where id = %L$$,
         '22222222-2222-4222-8222-222222222222'),
  '42501', 'an entry cannot be moved to another family');

select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
delete from public.entry where id = '22222222-2222-4222-8222-222222222222';

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);
update public.entry set details = '{"amount_ml": 90}'
  where id = '22222222-2222-4222-8222-222222222222';
select tests.check(tests.rows_in('entry') = 0,
  'a delete wins: a later edit from the other phone does not bring the entry back');

-- The same late edit sent as an upsert of the whole row, as a phone may send it.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('22222222-2222-4222-8222-222222222222',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'bottle', '2026-12-18 06:00+02', 'Europe/Nicosia', '{"amount_ml": 90}', :'bob')
on conflict (id) do update set details = excluded.details;
select tests.check(tests.rows_in('entry') = 0,
  'a delete wins: a later upsert from the other phone does not bring the entry back');

delete from public.memory where id = '33333333-3333-4333-8333-333333333333';
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values ('33333333-3333-4333-8333-333333333333',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'First smile, edited', '2026-11-20', :'bob')
on conflict (id) do update set title = excluded.title;
select tests.check(tests.rows_in('memory') = 0,
  'a delete wins for memories too');

select tests.fails_with('select * from public.deleted_record', '42501',
  'deletion markers cannot be read directly');

-- A child from another family cannot be used ------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'dave')::text, false);
insert into tests.vars
select 'other_family', family_id::text from public.create_family(
  '44444444-4444-4444-8444-444444444444', 'Leo', '2026-09-01');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'other_family'),
         '11111111-1111-4111-8111-111111111111', :'dave'),
  '23503', 'an entry must use a child of its own family');

-- Removed members and signed-out users ------------------------------------------------------

reset role;
update public.family_member set status = 'removed' where user_id = :'bob';
set role authenticated;
select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

select tests.check(
  tests.rows_in('family') + tests.rows_in('family_member') + tests.rows_in('child')
  + tests.rows_in('entry') + tests.rows_in('memory') = 0,
  'a removed member sees nothing');

select tests.fails_with(
  format($$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
            values (gen_random_uuid(), %L, %L, 'x', '2026-12-01', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'bob'),
  '42501', 'a removed member cannot write');

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);

select tests.fails_with(format('select count(*) from public.%I', t), '42501',
         format('a signed-out user cannot read %s', t))
  from unnest(array['family', 'family_member', 'child', 'entry', 'memory', 'invitation']) t;
select tests.fails_with(
  $$select public.create_family(gen_random_uuid(), 'x', '2026-01-01')$$, '42501',
  'a signed-out user cannot call the family functions');

reset role;

-- Deleting a whole family (as account deletion will) removes its rows and leaves no markers.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
select gen_random_uuid(), f.value::uuid, c.value::uuid, 'nappy', now(), 'Europe/Nicosia', :'alice'
  from tests.vars f, tests.vars c where f.name = 'family' and c.name = 'child';
delete from public.family where id = (select value::uuid from tests.vars where name = 'family');
select tests.check(
  (select count(*) = 0 from public.child c, tests.vars v
    where v.name = 'family' and c.family_id = v.value::uuid)
  and (select count(*) = 0 from public.deleted_record d, tests.vars v
        where v.name = 'family' and d.family_id = v.value::uuid),
  'a family can be deleted with everything in it');

\echo 'All sync-proof schema checks passed.'
