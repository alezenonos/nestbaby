-- Tests that two families' data never mix. Two families exist side by side, each with a baby,
-- entries and memories; every kind of user then tries to read and change the other family's
-- data, directly and through the functions. Run with supabase/tests/run.sh; any failed check
-- stops the run. run.sh then checks the sync filter against the access rules on this data.
--
-- Family A: alice (owner) and bob (parent); erin joined A as a guest and was removed.
-- Family B: carol (owner).
-- dave has an account but no family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema isolation;
grant usage on schema isolation to anon, authenticated;

create function isolation.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function isolation.fails_with(statement text, expected_state text, what text) returns void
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
create function isolation.changes_nothing(statement text, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform isolation.check(n = 0, what);
end
$$;

-- Signs in as the given user for the rest of the session.
create function isolation.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

grant execute on all functions in schema isolation to anon, authenticated;

create table isolation.vars (name text primary key, value text);
grant all on isolation.vars to anon, authenticated;

create function isolation.v(var_name text) returns text
language sql stable as $$ select value from isolation.vars where name = var_name $$;
grant execute on function isolation.v(text) to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a1'),  -- alice
  ('00000000-0000-0000-0000-0000000000b1'),  -- bob
  ('00000000-0000-0000-0000-0000000000c1'),  -- carol
  ('00000000-0000-0000-0000-0000000000d1'),  -- dave
  ('00000000-0000-0000-0000-0000000000e1');  -- erin

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set carol '00000000-0000-0000-0000-0000000000c1'
\set dave  '00000000-0000-0000-0000-0000000000d1'
\set erin  '00000000-0000-0000-0000-0000000000e1'

insert into isolation.vars values
  ('child_a',  'aaaaaaaa-0000-4000-8000-000000000001'),
  ('entry_a',  'aaaaaaaa-0000-4000-8000-000000000002'),
  ('memory_a', 'aaaaaaaa-0000-4000-8000-000000000003'),
  ('child_b',  'bbbbbbbb-0000-4000-8000-000000000001'),
  ('entry_b',  'bbbbbbbb-0000-4000-8000-000000000002'),
  ('memory_b', 'bbbbbbbb-0000-4000-8000-000000000003');

-- Two families side by side -----------------------------------------------------------------

set role authenticated;

select isolation.sign_in(:'alice');
insert into isolation.vars
select 'family_a', family_id::text
  from public.create_family(isolation.v('child_a')::uuid, 'Mia', '2026-10-01', 'Alex');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (isolation.v('entry_a')::uuid, isolation.v('family_a')::uuid, isolation.v('child_a')::uuid,
        'bottle', '2026-12-01 08:00+02', 'Europe/Nicosia', '{"amount_ml": 120}', :'alice');
insert into public.memory (id, family_id, child_id, title, occurred_on, note, author_id)
values (isolation.v('memory_a')::uuid, isolation.v('family_a')::uuid, isolation.v('child_a')::uuid,
        'First smile', '2026-11-20', 'At grandma''s', :'alice');
insert into isolation.vars values ('code_bob', public.create_invitation(isolation.v('family_a')::uuid));

select isolation.sign_in(:'bob');
select isolation.check(
  (select refusal is null from public.accept_invitation(isolation.v('code_bob'), 'Bob')),
  'bob joins family A');

select isolation.sign_in(:'alice');
insert into isolation.vars
values ('code_erin', public.create_invitation(isolation.v('family_a')::uuid, 'guest'));
select isolation.sign_in(:'erin');
select isolation.check(
  (select refusal is null from public.accept_invitation(isolation.v('code_erin'), 'Erin', 'aunt')),
  'erin joins family A');

select isolation.sign_in(:'carol');
insert into isolation.vars
select 'family_b', family_id::text
  from public.create_family(isolation.v('child_b')::uuid, 'Leo', '2026-09-15', 'Chris');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (isolation.v('entry_b')::uuid, isolation.v('family_b')::uuid, isolation.v('child_b')::uuid,
        'nappy', '2026-12-01 09:00+02', 'Europe/Athens', '{"kind": "wet"}', :'carol');
insert into public.memory (id, family_id, child_id, title, occurred_on, note, author_id)
values (isolation.v('memory_b')::uuid, isolation.v('family_b')::uuid, isolation.v('child_b')::uuid,
        'Rolled over', '2026-11-28', null, :'carol');
insert into isolation.vars values ('code_b', public.create_invitation(isolation.v('family_b')::uuid));

-- A live invitation for family A that no one has used.
select isolation.sign_in(:'alice');
insert into isolation.vars
values ('code_a', public.create_invitation(isolation.v('family_a')::uuid, 'guest'));

-- Erin is removed from family A, as the owner's removal will do.
reset role;
update public.family_member set status = 'removed'
 where user_id = :'erin' and family_id = isolation.v('family_a')::uuid;

-- Reading -----------------------------------------------------------------------------------

set role authenticated;

-- Each active member sees their own family's rows and none of the other family's.
select isolation.sign_in(:'alice');
select isolation.check(
  (select count(*) from public.family) = 1
  and (select count(*) from public.family_member) = 3
  and (select count(*) from public.child) = 1
  and (select count(*) from public.entry) = 1
  and (select count(*) from public.memory) = 1,
  'alice sees family A''s family, three memberships, baby, entry and memory');
select isolation.sign_in(:'bob');
select isolation.check(
  (select count(*) from public.entry where id = isolation.v('entry_a')::uuid) = 1
  and (select count(*) from public.memory where id = isolation.v('memory_a')::uuid) = 1,
  'bob, a parent, sees family A''s entry and memory');
select isolation.sign_in(:'carol');
select isolation.check(
  (select count(*) from public.family) = 1
  and (select count(*) from public.family_member) = 1
  and (select count(*) from public.entry where id = isolation.v('entry_b')::uuid) = 1,
  'carol sees family B''s family, membership and entry');

select isolation.check(
  (select count(*) from public.family where id <> isolation.v(f)::uuid)
  + (select count(*) from public.family_member where family_id <> isolation.v(f)::uuid)
  + (select count(*) from public.child where family_id <> isolation.v(f)::uuid)
  + (select count(*) from public.entry where family_id <> isolation.v(f)::uuid)
  + (select count(*) from public.memory where family_id <> isolation.v(f)::uuid) = 0,
  format('C2 %s sees no row of another family in any synced table', who))
  from (values (:'alice'::uuid, 'alice', 'family_a'), (:'bob'::uuid, 'C2 bob', 'family_a'),
               (:'carol'::uuid, 'C2 carol', 'family_b')) as u(id, who, f),
  lateral isolation.sign_in(u.id);

-- Signed in with no family, or removed from one: nothing at all.
select isolation.check(
  (select count(*) from public.family) + (select count(*) from public.family_member)
  + (select count(*) from public.child) + (select count(*) from public.entry)
  + (select count(*) from public.memory) = 0,
  format('C2 %s sees no family data at all', who))
  from (values (:'dave'::uuid, 'C2 dave, who has no family'),
               (:'erin'::uuid, 'C2 erin, removed from family A')) as u(id, who),
  lateral isolation.sign_in(u.id);

-- Nobody reads invitations directly, not even the owner.
select isolation.sign_in(:'alice');
select isolation.fails_with('select count(*) from public.invitation', '42501',
  'C2 invitations are never readable directly');

-- Carol (family B's owner) against family A ---------------------------------------------------

select isolation.sign_in(:'carol');

select isolation.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
    values (gen_random_uuid(), %L, %L, 'nappy', now(), 'Europe/Athens', %L)$$,
  isolation.v('family_a'), isolation.v('child_a'), :'carol'), '42501',
  'C2 carol cannot log an entry in family A');
select isolation.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
    values (gen_random_uuid(), %L, %L, 'nappy', now(), 'Europe/Athens', %L)$$,
  isolation.v('family_b'), isolation.v('child_a'), :'carol'), '23503',
  'C1 C2 carol cannot log an entry in her own family against family A''s baby');
select isolation.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
    values (%L, %L, %L, 'nappy', now(), 'Europe/Athens', %L)
    on conflict (id) do update set details = '{"overwritten": true}'$$,
  isolation.v('entry_a'), isolation.v('family_b'), isolation.v('child_b'), :'carol'), '42501',
  'C2 carol cannot overwrite family A''s entry by reusing its id in an upsert');
select isolation.changes_nothing(format(
  $$update public.entry set details = '{"overwritten": true}' where id = %L$$,
  isolation.v('entry_a')), 'C2 carol''s edit of family A''s entry changes nothing');
select isolation.changes_nothing(format(
  $$delete from public.entry where id = %L$$, isolation.v('entry_a')),
  'C2 carol''s delete of family A''s entry removes nothing');
select isolation.fails_with(format(
  $$update public.entry set family_id = %L, child_id = %L where id = %L$$,
  isolation.v('family_a'), isolation.v('child_a'), isolation.v('entry_b')), '42501',
  'C1 C2 carol cannot move her own entry into family A');

select isolation.fails_with(format(
  $$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
    values (gen_random_uuid(), %L, %L, 'x', '2026-12-01', %L)$$,
  isolation.v('family_a'), isolation.v('child_a'), :'carol'), '42501',
  'C2 carol cannot add a memory to family A');
select isolation.fails_with(format(
  $$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
    values (%L, %L, %L, 'x', '2026-12-01', %L)
    on conflict (id) do update set note = 'overwritten'$$,
  isolation.v('memory_a'), isolation.v('family_b'), isolation.v('child_b'), :'carol'), '42501',
  'C2 carol cannot overwrite family A''s memory by reusing its id in an upsert');
select isolation.changes_nothing(format(
  $$update public.memory set note = 'overwritten' where id = %L$$, isolation.v('memory_a')),
  'C2 carol''s edit of family A''s memory changes nothing');
select isolation.changes_nothing(format(
  $$delete from public.memory where id = %L$$, isolation.v('memory_a')),
  'C2 carol''s delete of family A''s memory removes nothing');
select isolation.fails_with(format(
  $$update public.memory set family_id = %L, child_id = %L where id = %L$$,
  isolation.v('family_a'), isolation.v('child_a'), isolation.v('memory_b')), '42501',
  'C1 C2 carol cannot move her own memory into family A');

select isolation.changes_nothing(format(
  $$update public.child set name = 'Renamed' where id = %L$$, isolation.v('child_a')),
  'C2 carol''s edit of family A''s baby changes nothing');
select isolation.fails_with(format(
  $$update public.child set family_id = %L where id = %L$$,
  isolation.v('family_a'), isolation.v('child_b')), '42501',
  'C1 C2 carol cannot move her own baby into family A');
select isolation.fails_with(format(
  $$insert into public.family_member (family_id, user_id, role, display_name)
    values (%L, %L, 'parent', 'Chris')$$, isolation.v('family_a'), :'carol'), '42501',
  'C2 carol cannot add herself to family A directly');

select isolation.fails_with(format(
  $$select public.create_invitation(%L)$$, isolation.v('family_a')), 'P0001',
  'C2 carol cannot create an invitation to family A');
select isolation.fails_with(format(
  $$select public.invitation_status(%L)$$, isolation.v('family_a')), 'P0001',
  'C2 carol cannot see family A''s invitation status');
select isolation.fails_with(format(
  $$select public.invitation_for(%L)$$, isolation.v('family_a')), 'P0001',
  'C2 carol cannot see whom family A''s invitation is for');
select isolation.fails_with(format(
  $$select public.cancel_invitation(%L)$$, isolation.v('family_a')), 'P0001',
  'C2 carol cannot withdraw family A''s invitation');
select isolation.fails_with(format(
  $$select public.revoke_invitation(%L)$$, isolation.v('code_a')), 'P0001',
  'C2 carol cannot revoke family A''s invitation even with its code');
select isolation.fails_with(format(
  $$select * from public.accept_invitation(%L, 'Chris')$$, isolation.v('code_a')), 'P0001',
  'C2 carol cannot join family A while she belongs to family B');

-- Bob (family A's parent) against family B ----------------------------------------------------

select isolation.sign_in(:'bob');

select isolation.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
    values (gen_random_uuid(), %L, %L, 'nappy', now(), 'Europe/Nicosia', %L)$$,
  isolation.v('family_b'), isolation.v('child_b'), :'bob'), '42501',
  'C2 bob cannot log an entry in family B');
select isolation.changes_nothing(format(
  $$update public.entry set details = '{"overwritten": true}' where id = %L$$,
  isolation.v('entry_b')), 'C2 bob''s edit of family B''s entry changes nothing');
select isolation.changes_nothing(format(
  $$delete from public.memory where id = %L$$, isolation.v('memory_b')),
  'C2 bob''s delete of family B''s memory removes nothing');
select isolation.fails_with(format(
  $$select public.create_invitation(%L)$$, isolation.v('family_b')), 'P0001',
  'C2 bob cannot create an invitation to family B');

-- Dave (no family) and erin (removed) against both families -------------------------------------

select isolation.fails_with(format(
  $$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
    values (gen_random_uuid(), %L, %L, 'nappy', now(), 'Europe/Nicosia', %L)$$,
  isolation.v(u.f || '_' || fam), isolation.v('child_' || fam), u.id), '42501',
  format('C2 %s cannot log an entry in family %s', u.who, upper(fam)))
  from (values (:'dave'::uuid, 'C2 dave', 'family'), (:'erin'::uuid, 'C2 erin', 'family')) as u(id, who, f),
  unnest(array['a', 'b']) as fam,
  lateral isolation.sign_in(u.id);

select isolation.sign_in(:'erin');
select isolation.changes_nothing(format(
  $$update public.entry set details = '{"overwritten": true}' where id = %L$$,
  isolation.v('entry_a')), 'C2 erin''s edit of family A''s entry after removal changes nothing');
select isolation.fails_with(format(
  $$select public.create_invitation(%L)$$, isolation.v('family_a')), 'P0001',
  'C2 erin cannot create an invitation to family A after removal');

-- Family B's code works only for family B.
select isolation.sign_in(:'dave');
select isolation.check(
  (select family_id = isolation.v('family_b')::uuid from public.accept_invitation(isolation.v('code_b'), 'Dee')),
  'C2 family B''s invitation code puts dave in family B and nowhere else');
select isolation.check(
  (select count(*) from public.entry where family_id = isolation.v('family_a')::uuid) = 0
  and (select count(*) from public.entry where id = isolation.v('entry_b')::uuid) = 1,
  'C2 after joining family B, dave sees B''s entry and nothing of family A');

-- Nothing changed ---------------------------------------------------------------------------

reset role;

select isolation.check(
  (select count(*) from public.entry) = 2 and (select count(*) from public.memory) = 2
  and (select count(*) from public.child) = 2,
  'C2 each family still has exactly its own baby, entry and memory');
select isolation.check(
  (select details = '{"amount_ml": 120}' and family_id = isolation.v('family_a')::uuid
     and author_id = :'alice' from public.entry where id = isolation.v('entry_a')::uuid)
  and (select details = '{"kind": "wet"}' and family_id = isolation.v('family_b')::uuid
     from public.entry where id = isolation.v('entry_b')::uuid)
  and (select note = 'At grandma''s' from public.memory where id = isolation.v('memory_a')::uuid)
  and (select name = 'Mia' and family_id = isolation.v('family_a')::uuid
     from public.child where id = isolation.v('child_a')::uuid)
  and (select name = 'Leo' and family_id = isolation.v('family_b')::uuid
     from public.child where id = isolation.v('child_b')::uuid),
  'C2 no entry, memory or baby was changed or moved by the other family''s users');
select isolation.check(
  (select count(*) from public.family_member where user_id = :'carol') = 1
  and (select count(*) from public.family_member
        where family_id = isolation.v('family_a')::uuid and status = 'active') = 2,
  'C2 family A''s membership is still alice and bob only');

\echo 'All family isolation checks passed.'
