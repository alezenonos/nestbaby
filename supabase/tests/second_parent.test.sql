-- Tests for a second parent who joins a family that one parent has logged for months: sixty memories with a photo
-- each, none of them on the server yet. sync_parity.py then checks on the same data what the phones download.
-- Run with supabase/tests/run.sh; any failed check stops the run.
--
-- One family: alice (owner), joined later by bob (parent). Erin has no family.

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

create function t.id(kind text, n int) returns uuid
language sql immutable as $$ select md5(kind || n)::uuid $$;

create table t.vars (name text primary key, value text);
grant all on t.vars to authenticated;

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set erin  '00000000-0000-0000-0000-0000000000e1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'erin');
insert into public.family (id) values (t.id('family', 1));
insert into public.child (id, family_id, name, birth_date) values
  (t.id('child', 1), t.id('family', 1), 'Mia', '2026-06-01');
insert into public.family_member (family_id, user_id, role, display_name) values
  (t.id('family', 1), :'alice', 'owner', 'Alex');
grant execute on all functions in schema t to authenticated;

-- Alone --------------------------------------------------------------------------------------

set role authenticated;
select t.sign_in(:'alice');
insert into t.vars select 'key', key_id::text from public.photo_keys(t.id('family', 1));
select t.changes($$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
  select t.id('memory', n), t.id('family', 1), t.id('child', 1), 'Memory ' || n, date '2026-06-01' + n, auth.uid()
    from generate_series(1, 60) n$$, 60, 'the only parent writes sixty memories');
select t.changes($$insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
  select t.id('photo', n), t.id('family', 1), t.id('memory', n), v.value::uuid, 'locked ' || n, auth.uid()
    from generate_series(1, 60) n, t.vars v where v.name = 'key'$$, 60, 'and adds a photo to each');

select t.sign_in(:'bob');
select t.check((select count(*) = 0 from public.memory) and (select count(*) = 0 from public.photo),
  'C2 before joining, the other parent sees none of it');

-- Joined -------------------------------------------------------------------------------------

select t.sign_in(:'alice');
insert into t.vars values ('code', public.create_invitation(t.id('family', 1)));
select t.sign_in(:'bob');
select t.check(
  (select refusal is null from public.accept_invitation((select value from t.vars where name = 'code'), 'Sam')),
  'the other parent joins with the code');
select t.check((select count(*) = 60 from public.memory), 'they see every older memory');
select t.check((select count(*) = 60 and bool_and(delivered_at is null and memory_id is not null) from public.photo),
  'and every older photo, none of which counts as handed over');
select t.check((select array_agg(key_id::text) = array[(select value from t.vars where name = 'key')]
                  from public.photo_keys(t.id('family', 1))), 'and get the key that the older photos are locked with');

-- The first phone now sends the files of the older photos.
select t.sign_in(:'alice');
select t.changes($$insert into storage.objects (bucket_id, name)
  select 'photos', t.id('family', 1) || '/' || t.id('photo', n) || '/' || size
    from generate_series(1, 60) n, unnest(array['small', 'full']) size$$, 120,
  'the store takes the older photos'' files');
select public.photo_received(array(select id from public.photo)) \g /dev/null
select t.sign_in(:'bob');
select t.check((select count(*) = 120 from storage.objects), 'the parent who joined can fetch every file');
select t.sign_in(:'erin');
select t.check((select count(*) = 0 from storage.objects), 'C2 someone outside the family can fetch none');

-- The clean-up -------------------------------------------------------------------------------

reset role;
update vault.secrets set secret = 'the token' where name = 'photo_cleanup_token';
select t.check((select count(*) = 0 from public.photo_files_to_clear('the token')),
  'C4 no file goes before the parent who joined has it');
set role authenticated;
select t.sign_in(:'bob');
select public.photo_received(array(select t.id('photo', n) from generate_series(1, 50) n)) \g /dev/null
reset role;
select t.check((select count(*) = 100 from public.photo_files_to_clear('the token')),
  'C4 the files of the fifty photos both have go, and the other ten wait');
