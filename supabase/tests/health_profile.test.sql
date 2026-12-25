-- Tests for the baby's health profile: only parents change it, a guest reads only what is shared and
-- still current, and a delete wins over a late edit. Run with supabase/tests/run.sh; any failed check
-- stops the run. run.sh then checks the sync filter against the access rules on this data.
--
-- alice owns the family and bob is the other parent; gina is their guest; carol has another family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema health;
grant usage on schema health to anon, authenticated;

create function health.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function health.fails_with(statement text, expected_state text, what text) returns void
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
create function health.changes_nothing(statement text, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform health.check(n = 0, what);
end
$$;

-- Signs in as the given user for the rest of the session.
create function health.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

grant execute on all functions in schema health to anon, authenticated;

create table health.vars (name text primary key, value text);
grant all on health.vars to anon, authenticated;

create function health.v(var_name text) returns text
language sql stable as $$ select value from health.vars where name = var_name $$;
grant execute on function health.v(text) to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a5'),  -- alice
  ('00000000-0000-0000-0000-0000000000b5'),  -- bob
  ('00000000-0000-0000-0000-0000000000c5'),  -- carol
  ('00000000-0000-0000-0000-000000000095');  -- gina

\set alice '00000000-0000-0000-0000-0000000000a5'
\set bob   '00000000-0000-0000-0000-0000000000b5'
\set carol '00000000-0000-0000-0000-0000000000c5'
\set gina  '00000000-0000-0000-0000-000000000095'

insert into health.vars values
  ('child',   'eeeeeeee-0000-4000-8000-000000000001'),
  ('egg',     'eeeeeeee-0000-4000-8000-000000000002'),
  ('milk',    'eeeeeeee-0000-4000-8000-000000000003'),
  ('rash',    'eeeeeeee-0000-4000-8000-000000000004'),
  ('reflux',  'eeeeeeee-0000-4000-8000-000000000005'),
  ('dry',     'eeeeeeee-0000-4000-8000-000000000006'),
  ('child_c', 'ffffffff-0000-4000-8000-000000000001'),
  ('nuts_c',  'ffffffff-0000-4000-8000-000000000002');

-- The names the signed-in user can read, in order.
create function health.sees() returns text
language sql as $$
  select coalesce(string_agg(name, ', ' order by name), 'nothing') from public.health_item
$$;
grant execute on function health.sees() to anon, authenticated;

-- Two families, one of them with a guest ----------------------------------------------------

set role authenticated;

select health.sign_in(:'alice');
insert into health.vars
select 'family', family_id::text
  from public.create_family(health.v('child')::uuid, 'Mia', '2026-10-01', 'Alex');
insert into health.vars values ('code_bob', public.create_invitation(health.v('family')::uuid));
select health.sign_in(:'bob');
select public.accept_invitation(health.v('code_bob'), 'Sam');
select health.sign_in(:'alice');
insert into health.vars
values ('code_gina', public.create_invitation(health.v('family')::uuid, 'guest'));
select health.sign_in(:'gina');
select public.accept_invitation(health.v('code_gina'), 'Maria', 'grandmother');

select health.sign_in(:'carol');
insert into health.vars
select 'family_c', family_id::text
  from public.create_family(health.v('child_c')::uuid, 'Leo', '2026-09-15', 'Chris');
insert into public.health_item (id, family_id, child_id, kind, name, audience, author_id)
values (health.v('nuts_c')::uuid, health.v('family_c')::uuid, health.v('child_c')::uuid,
        'allergy', 'Tree nuts', 'everyone', :'carol');

select health.sign_in(:'alice');
insert into public.health_item (id, family_id, child_id, kind, name, note, audience, author_id)
values (health.v('egg')::uuid, health.v('family')::uuid, health.v('child')::uuid,
        'allergy', 'Egg', 'Call us straight away', 'everyone', :'alice'),
       (health.v('milk')::uuid, health.v('family')::uuid, health.v('child')::uuid,
        'allergy', 'Milk', null, 'parents', :'alice');
insert into public.health_item (id, family_id, child_id, kind, name, cream, cream_when, audience, author_id)
values (health.v('rash')::uuid, health.v('family')::uuid, health.v('child')::uuid,
        'condition', 'Nappy rash', 'Barrier cream', 'At every nappy change', 'everyone', :'alice');
-- Nothing said about who sees it: for the parents only.
insert into public.health_item (id, family_id, child_id, kind, name, author_id)
values (health.v('reflux')::uuid, health.v('family')::uuid, health.v('child')::uuid,
        'condition', 'Reflux', :'alice');
-- Shared, and better by now.
insert into public.health_item (id, family_id, child_id, kind, name, audience, ended_on, author_id)
values (health.v('dry')::uuid, health.v('family')::uuid, health.v('child')::uuid,
        'condition', 'Dry skin', 'everyone', '2026-11-20', :'alice');

-- Who reads what ----------------------------------------------------------------------------

select health.check(health.sees() = 'Dry skin, Egg, Milk, Nappy rash, Reflux',
  'C2 a parent reads the whole profile of their family, and no other');
select health.sign_in(:'bob');
select health.check(health.sees() = 'Dry skin, Egg, Milk, Nappy rash, Reflux',
  'the other parent reads the same');
select health.sign_in(:'gina');
select health.check(health.sees() = 'Egg, Nappy rash',
  'C2 a guest reads only what is shared and still current');
select health.sign_in(:'carol');
select health.check(health.sees() = 'Tree nuts', 'C2 another family reads only its own');

-- Sharing changes what a guest reads --------------------------------------------------------

select health.sign_in(:'bob');
update public.health_item set audience = 'parents' where id = health.v('egg')::uuid;
update public.health_item set ended_on = '2026-12-01' where id = health.v('rash')::uuid;
select health.sign_in(:'gina');
select health.check(health.sees() = 'nothing',
  'C2 a guest stops reading what is no longer shared, and what is better');
select health.sign_in(:'bob');
update public.health_item set audience = 'everyone' where id in (health.v('egg')::uuid, health.v('reflux')::uuid);
select health.sign_in(:'gina');
select health.check(health.sees() = 'Egg, Reflux', 'a guest reads what a parent has shared since');

-- A guest changes nothing -------------------------------------------------------------------

select health.fails_with(
  format('insert into public.health_item (id, family_id, child_id, kind, name, audience, author_id)
          values (gen_random_uuid(), %L, %L, %L, %L, %L, %L)',
         health.v('family'), health.v('child'), 'allergy', 'Fish', 'everyone', :'gina'),
  '42501', 'C2 a guest cannot add to the profile');
select health.changes_nothing(
  format('update public.health_item set note = %L where id = %L', 'Fine now', health.v('egg')),
  'C2 a guest cannot change what they read');
select health.changes_nothing(
  format('delete from public.health_item where id = %L', health.v('egg')),
  'C2 a guest cannot delete what they read');

-- Nor another family ------------------------------------------------------------------------

select health.sign_in(:'carol');
select health.fails_with(
  format('insert into public.health_item (id, family_id, child_id, kind, name, author_id)
          values (gen_random_uuid(), %L, %L, %L, %L, %L)',
         health.v('family'), health.v('child'), 'allergy', 'Fish', :'carol'),
  '42501', 'C2 a parent cannot add to another family''s profile');
select health.fails_with(
  format('update public.health_item set family_id = %L, child_id = %L where id = %L',
         health.v('family'), health.v('child'), health.v('nuts_c')),
  '42501', 'C2 a parent cannot move theirs into another family');
select health.changes_nothing(
  format('delete from public.health_item where id = %L', health.v('egg')),
  'C2 a parent cannot delete another family''s');

-- What the server sets and refuses ----------------------------------------------------------

select health.sign_in(:'bob');
update public.health_item set author_id = :'bob', note = 'Rash on the face' where id = health.v('egg')::uuid;
select health.check(
  (select author_id = :'alice' and updated_by = :'bob' and note = 'Rash on the face'
     from public.health_item where id = health.v('egg')::uuid),
  'an edit keeps who wrote it and records who changed it');
select health.fails_with(
  format('update public.health_item set kind = %L where id = %L', 'worry', health.v('egg')),
  '23514', 'only an allergy or a condition');
select health.fails_with(
  format('update public.health_item set audience = %L where id = %L', 'world', health.v('egg')),
  '23514', 'shared with the parents or with everyone in the family, nothing else');
select health.fails_with(
  format('update public.health_item set name = %L where id = %L', '', health.v('egg')),
  '23514', 'one without a name is refused');
select health.fails_with(
  format('update public.health_item set name = %L where id = %L', repeat('a', 101), health.v('egg')),
  '23514', 'a name over 100 characters is refused');
select health.fails_with(
  format('update public.health_item set note = %L where id = %L', repeat('a', 501), health.v('egg')),
  '23514', 'a note over 500 characters is refused');
select health.fails_with(
  format('update public.health_item set cream = %L where id = %L', repeat('a', 101), health.v('egg')),
  '23514', 'a cream over 100 characters is refused');
select health.fails_with(
  format('update public.health_item set cream_when = %L where id = %L', repeat('a', 201), health.v('egg')),
  '23514', 'a time for the cream over 200 characters is refused');
update public.health_item
   set name = repeat('a', 100), note = repeat('a', 500), cream = repeat('a', 100), cream_when = repeat('a', 200)
 where id = health.v('milk')::uuid;
select health.check(
  (select length(name) = 100 and length(note) = 500 from public.health_item where id = health.v('milk')::uuid),
  'the longest texts the app offers are kept');

-- Deletes win -------------------------------------------------------------------------------

delete from public.health_item where id = health.v('milk')::uuid;
select health.sign_in(:'alice');
insert into public.health_item (id, family_id, child_id, kind, name, author_id)
values (health.v('milk')::uuid, health.v('family')::uuid, health.v('child')::uuid, 'allergy', 'Milk', :'alice');
select health.check(
  (select count(*) = 0 from public.health_item where id = health.v('milk')::uuid),
  'an edit sent late does not bring back what the other parent deleted');

-- Signed-out users --------------------------------------------------------------------------

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);
select health.fails_with('select * from public.health_item', '42501',
  'a signed-out user cannot read a profile');
reset role;

\echo 'All health profile checks passed.'
