-- Tests for festive touches: which touches a memory can carry, what a family can turn off, and that only
-- its parents decide. Run with supabase/tests/run.sh; any failed check stops the run.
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

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set carol '00000000-0000-0000-0000-0000000000c1'
\set gina  '00000000-0000-0000-0000-0000000000f1'
\set child_a  'aaaaaaaa-0000-4000-8000-000000000001'
\set memory_a 'aaaaaaaa-0000-4000-8000-000000000021'
\set child_b  'bbbbbbbb-0000-4000-8000-000000000001'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'gina');
grant execute on all functions in schema t to authenticated;

set role authenticated;
select t.sign_in(:'alice');
select family_id as family_a from public.create_family(:'child_a', 'Mia', '2026-10-01', 'Alex') \gset
select t.sign_in(:'carol');
select family_id from public.create_family(:'child_b', 'Leo', '2026-09-15', 'Chris');
reset role;
insert into public.family_member (family_id, user_id, role, display_name, relationship) values
  (:'family_a', :'bob', 'parent', 'Bob', null),
  (:'family_a', :'gina', 'guest', 'Gina', 'grandmother');
set role authenticated;

-- On a memory -------------------------------------------------------------------------------

select t.sign_in(:'alice');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
  values (:'memory_a', :'family_a', :'child_a', 'The tree is up', '2026-12-12', :'alice');
select t.check((select festive is null from public.memory where id = :'memory_a'),
  'a memory has no touch until a parent picks one');
select t.sign_in(:'bob');
select t.changes(format($$update public.memory set festive = %L where id = %L$$, touch, :'memory_a'), 1,
  'either parent picks ' || touch)
  from unnest(array['birthday', 'christmas', 'easter', 'summer']) as touch;
select t.changes(format('update public.memory set festive = null where id = %L', :'memory_a'), 1,
  'a parent takes the touch off');
select t.fails_with(format($$update public.memory set festive = 'carnival' where id = %L$$, :'memory_a'),
  '23514', 'a touch the app does not have is refused');
select t.sign_in(:'gina');
select t.changes(format($$update public.memory set festive = 'summer' where id = %L$$, :'memory_a'), 0,
  'a guest cannot decorate a memory');

-- What is suggested -------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.check((select festive_off = '[]' and easter is null from public.child where id = :'child_a'),
  'everything is suggested until a parent says');
select t.changes(format($$update public.child set festive_off = '["easter", "summer"]', easter = 'orthodox'
  where id = %L$$, :'child_a'), 1, 'a parent turns touches off and picks an Easter');
select t.fails_with(format($$update public.child set festive_off = %L where id = %L$$, wrong, :'child_a'),
  '23514', 'refused as a list of touches: ' || wrong)
  from unnest(array['["carnival"]', '"easter"', '{"easter": true}', '[["easter"]]', '[1]']) as wrong;
select t.fails_with(format($$update public.child set easter = 'lunar' where id = %L$$, :'child_a'),
  '23514', 'an Easter the app does not have is refused');
select t.sign_in(:'gina');
select t.changes(format($$update public.child set festive_off = '[]' where id = %L$$, :'child_a'), 0,
  'a guest cannot change what is suggested');
select t.sign_in(:'carol');
select t.changes(format($$update public.child set festive_off = '[]' where id = %L$$, :'child_a'), 0,
  'C2 C5 another family cannot change what is suggested');

\echo 'All festive touch checks passed.'
