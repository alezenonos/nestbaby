-- Tests for the night plan and how the nights went: one plan a baby, parents only, never another family's.
-- Run with supabase/tests/run.sh; any failed check stops the run. run.sh then checks the sync filter
-- against the access rules on this data.
--
-- alice owns the family and bob is the other parent; gina is their guest; carol has another family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema night;
grant usage on schema night to anon, authenticated;

create function night.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function night.fails_with(statement text, expected_state text, what text) returns void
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
create function night.changes_nothing(statement text, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform night.check(n = 0, what);
end
$$;

-- Signs in as the given user for the rest of the session.
create function night.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

grant execute on all functions in schema night to anon, authenticated;

create table night.vars (name text primary key, value text);
grant all on night.vars to anon, authenticated;

create function night.v(var_name text) returns text
language sql stable as $$ select value from night.vars where name = var_name $$;
grant execute on function night.v(text) to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a6'),  -- alice
  ('00000000-0000-0000-0000-0000000000b6'),  -- bob
  ('00000000-0000-0000-0000-0000000000c6'),  -- carol
  ('00000000-0000-0000-0000-000000000096');  -- gina

\set alice '00000000-0000-0000-0000-0000000000a6'
\set bob   '00000000-0000-0000-0000-0000000000b6'
\set carol '00000000-0000-0000-0000-0000000000c6'
\set gina  '00000000-0000-0000-0000-000000000096'

insert into night.vars values
  ('child',    'eeeeeeee-0000-4000-8000-000000000011'),
  ('rating',   'eeeeeeee-0000-4000-8000-000000000012'),
  ('child_c',  'ffffffff-0000-4000-8000-000000000011'),
  ('rating_c', 'ffffffff-0000-4000-8000-000000000012');

-- How many plans and ratings the signed-in user can read.
create function night.sees() returns text
language sql as $$
  select (select count(*) from public.night_plan) || ' plan, ' ||
         (select count(*) from public.night_rating) || ' rating'
$$;
grant execute on function night.sees() to anon, authenticated;

-- Two families, one of them with a guest ----------------------------------------------------

set role authenticated;

select night.sign_in(:'alice');
insert into night.vars
select 'family', family_id::text
  from public.create_family(night.v('child')::uuid, 'Mia', '2026-10-01', 'Alex');
insert into night.vars values ('code_bob', public.create_invitation(night.v('family')::uuid));
select night.sign_in(:'bob');
select public.accept_invitation(night.v('code_bob'), 'Sam');
select night.sign_in(:'alice');
insert into night.vars
values ('code_gina', public.create_invitation(night.v('family')::uuid, 'guest'));
select night.sign_in(:'gina');
select public.accept_invitation(night.v('code_gina'), 'Maria', 'grandmother');

select night.sign_in(:'carol');
insert into night.vars
select 'family_c', family_id::text
  from public.create_family(night.v('child_c')::uuid, 'Leo', '2026-09-15', 'Chris');
insert into public.night_plan (id, family_id, first_on, first_step, then_step, cot, author_id)
values (night.v('child_c')::uuid, night.v('family_c')::uuid, :'carol', 'song', 'cuddle', 'beside', :'carol');
insert into public.night_rating (id, family_id, child_id, night, effort, author_id)
values (night.v('rating_c')::uuid, night.v('family_c')::uuid, night.v('child_c')::uuid, '2026-12-24', 'easy', :'carol');

select night.sign_in(:'alice');
insert into public.night_plan (id, family_id, first_on, swap_at, first_step, then_step, cot, author_id)
values (night.v('child')::uuid, night.v('family')::uuid, :'alice', '03:00', 'hand', 'cuddle', 'beside', :'alice');
insert into public.night_rating (id, family_id, child_id, night, effort, author_id)
values (night.v('rating')::uuid, night.v('family')::uuid, night.v('child')::uuid, '2026-12-24', 'hard', :'alice');

-- Who reads what ----------------------------------------------------------------------------

select night.check(night.sees() = '1 plan, 1 rating', 'C2 a parent reads their own family''s, and no other');
select night.sign_in(:'bob');
select night.check(night.sees() = '1 plan, 1 rating', 'the other parent reads the same');
select night.sign_in(:'gina');
select night.check(night.sees() = '0 plan, 0 rating', 'C2 a guest reads neither');
select night.sign_in(:'carol');
select night.check(night.sees() = '1 plan, 1 rating', 'C2 another family reads only its own');

-- A guest changes nothing -------------------------------------------------------------------

select night.sign_in(:'gina');
select night.fails_with(
  format('insert into public.night_rating (id, family_id, child_id, night, effort, author_id)
          values (gen_random_uuid(), %L, %L, %L, %L, %L)',
         night.v('family'), night.v('child'), '2026-12-23', 'easy', :'gina'),
  '42501', 'C2 a guest cannot say how a night went');
select night.changes_nothing(
  format('update public.night_plan set first_on = %L where id = %L', :'gina', night.v('child')),
  'C2 a guest cannot change the plan');
select night.changes_nothing(
  format('delete from public.night_plan where id = %L', night.v('child')),
  'C2 a guest cannot remove the plan');

-- Nor another family ------------------------------------------------------------------------

select night.sign_in(:'carol');
select night.changes_nothing(
  format('update public.night_plan set first_step = %L where id = %L', 'song', night.v('child')),
  'C2 a parent cannot change another family''s plan');
select night.changes_nothing(
  format('update public.night_rating set effort = %L where id = %L', 'easy', night.v('rating')),
  'C2 a parent cannot change another family''s nights');
select night.changes_nothing(
  format('delete from public.night_plan where id = %L', night.v('child')),
  'C2 a parent cannot remove another family''s plan');
select night.fails_with(
  format('update public.night_rating set family_id = %L, child_id = %L where id = %L',
         night.v('family'), night.v('child'), night.v('rating_c')),
  '42501', 'C2 a parent cannot move theirs into another family');
delete from public.night_plan where id = night.v('child_c')::uuid;
select night.fails_with(
  format('insert into public.night_plan (id, family_id, first_on, first_step, then_step, cot, author_id)
          values (%L, %L, %L, %L, %L, %L, %L)',
         night.v('child'), night.v('family_c'), :'carol', 'hand', 'song', 'beside', :'carol'),
  '23505', 'C2 a parent cannot take the place of another family''s plan');

-- Both parents set it up, or answer, at the same moment --------------------------------------

select night.sign_in(:'bob');
insert into public.night_plan (id, family_id, first_on, swap_at, first_step, then_step, cot, author_id)
values (night.v('child')::uuid, night.v('family')::uuid, :'bob', '02:00', 'song', 'milk', 'beside', :'bob')
on conflict (id) do update set first_on = excluded.first_on, swap_at = excluded.swap_at,
  first_step = excluded.first_step, then_step = excluded.then_step, author_id = excluded.author_id;
select night.check(
  (select count(*) = 1 and bool_and(first_on = :'bob' and swap_at = '02:00' and author_id = :'alice' and updated_by = :'bob')
     from public.night_plan),
  'the later plan is the one kept, with who made the first');
insert into public.night_rating (id, family_id, child_id, night, effort, author_id)
values (night.v('rating')::uuid, night.v('family')::uuid, night.v('child')::uuid, '2026-12-24', 'some', :'bob')
on conflict (id) do update set effort = excluded.effort;
select night.check((select string_agg(effort, ',') = 'some' from public.night_rating),
  'the later answer about a night is the one kept');
select night.fails_with(
  format('insert into public.night_rating (id, family_id, child_id, night, effort, author_id)
          values (gen_random_uuid(), %L, %L, %L, %L, %L)',
         night.v('family'), night.v('child'), '2026-12-24', 'easy', :'bob'),
  '23505', 'a night has one answer');

-- A swap, and stopping ----------------------------------------------------------------------

update public.night_plan set handed_to = :'alice', handed_at = '2026-12-25T01:30:00Z'
 where id = night.v('child')::uuid;
select night.sign_in(:'alice');
select night.check((select handed_to = :'alice' from public.night_plan), 'the other parent reads the swap');
delete from public.night_plan where id = night.v('child')::uuid;
insert into public.night_plan (id, family_id, first_on, first_step, then_step, cot, author_id)
values (night.v('child')::uuid, night.v('family')::uuid, :'alice', 'hand', 'cuddle', 'beside', :'alice');
select night.check((select count(*) = 1 from public.night_plan), 'a plan that was stopped can be made again');

-- What the server refuses -------------------------------------------------------------------

select night.fails_with(
  format('update public.night_plan set first_step = %L where id = %L', 'wait', night.v('child')),
  '23514', 'only the steps the app offers');
select night.fails_with(
  format('update public.night_plan set then_step = %L where id = %L', 'wait', night.v('child')),
  '23514', 'only the steps the app offers, for the second too');
select night.fails_with(
  format('update public.night_plan set then_step = %L where id = %L', 'far', night.v('child')),
  '23514', 'further away is only a first step');
select night.fails_with(
  format('update public.night_plan set ready = %L where id = %L', 'cry', night.v('child')),
  '23514', 'only the ready-made plans the app offers');
select night.fails_with(
  format('update public.night_plan set cot = %L where id = %L', 'sofa', night.v('child')),
  '23514', 'only the places the app asks about');
update public.night_plan set ready = 'back', first_step = 'far', cot = 'own_room', since = '2026-12-25'
 where id = night.v('child')::uuid;
select night.check((select ready = 'back' and since = '2026-12-25' from public.night_plan),
  'a ready-made plan is kept, with where the baby sleeps and since when');
update public.night_plan set ready = null where id = night.v('child')::uuid;
select night.check((select ready is null from public.night_plan), 'a plan can become the parents'' own');
select night.fails_with(
  format('update public.night_plan set swap_at = %L where id = %L', '15:00', night.v('child')),
  '23514', 'parents swap at night');
update public.night_plan set swap_at = '22:30' where id = night.v('child')::uuid;
update public.night_plan set swap_at = '06:30' where id = night.v('child')::uuid;
select night.check((select swap_at = '06:30' from public.night_plan), 'the earliest and the latest swap are kept');
select night.fails_with(
  format('update public.night_rating set effort = %L where id = %L', 'awful', night.v('rating')),
  '23514', 'only easy, some effort or hard');

-- Signed-out users --------------------------------------------------------------------------

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);
select night.fails_with('select * from public.night_plan', '42501', 'a signed-out user cannot read a plan');
select night.fails_with('select * from public.night_rating', '42501', 'a signed-out user cannot read the nights');
reset role;

\echo 'All night plan checks passed.'
