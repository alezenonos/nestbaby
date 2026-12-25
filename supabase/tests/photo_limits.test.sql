-- Tests for the limits on photos: at most three on a memory, and 200 MB of a family's files on the server at once.
-- Run with supabase/tests/run.sh; any failed check stops the run.
--
-- Family A: alice (owner) and bob (parent). Family B: carol (owner).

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
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol');

-- Families a and b, each with memories 1 and 2 and a key; photos are named by a number.
create function t.id(kind text, n int) returns uuid
language sql immutable as $$ select md5(kind || n)::uuid $$;
insert into public.family (id) values (t.id('family', 1)), (t.id('family', 2));
insert into public.child (id, family_id, name, birth_date) values
  (t.id('child', 1), t.id('family', 1), 'Mia', '2026-10-01'),
  (t.id('child', 2), t.id('family', 2), 'Leo', '2026-09-15');
insert into public.family_member (family_id, user_id, role, display_name) values
  (t.id('family', 1), :'alice', 'owner', 'Alex'),
  (t.id('family', 1), :'bob', 'parent', 'Bob'),
  (t.id('family', 2), :'carol', 'owner', 'Chris');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id) values
  (t.id('memory', 1), t.id('family', 1), t.id('child', 1), 'First walk', '2026-12-06', :'alice'),
  (t.id('memory', 2), t.id('family', 1), t.id('child', 1), 'First smile', '2026-12-07', :'alice'),
  (t.id('memory', 3), t.id('family', 2), t.id('child', 2), 'First word', '2026-12-07', :'carol');
insert into public.photo_key (id, family_id) values
  (t.id('key', 1), t.id('family', 1)), (t.id('key', 2), t.id('family', 2));

-- As the phone sends a photo's record: an insert, or an update when it was sent before.
create function t.add_photo(photo int, family int, memory int, sender uuid) returns text
language sql as $$
  select format('insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
                 values (%L, %L, %L, %L, ''locked'', %L) on conflict do nothing',
                t.id('photo', photo), t.id('family', family), t.id('memory', memory), t.id('key', family), sender) $$;
create function t.add_file(family int, photo int, size text) returns text
language sql as $$
  select format('insert into storage.objects (bucket_id, name) values (''photos'', %L)',
                t.id('family', family) || '/' || t.id('photo', photo) || '/' || size) $$;
grant execute on all functions in schema t to authenticated;
set role authenticated;

-- Photos on a memory ----------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.changes(t.add_photo(1, 1, 1, :'alice'), 1, 'a first photo');
select t.changes(t.add_photo(2, 1, 1, :'alice'), 1, 'a second photo');
select t.sign_in(:'bob');
select t.changes(t.add_photo(3, 1, 1, :'bob'), 1, 'a third photo, from the other parent');
select t.fails_with(t.add_photo(4, 1, 1, :'bob'), '23514', 'a fourth photo is refused');
select t.changes(t.add_photo(3, 1, 1, :'bob'), 0, 'sending the third again is not a fourth');
select t.changes(t.add_photo(4, 1, 2, :'bob'), 1, 'another memory has room of its own');
select t.changes(format('delete from public.photo where id = %L', t.id('photo', 1)), 1, 'a photo is removed');
select t.changes(t.add_photo(5, 1, 1, :'bob'), 1, 'and makes room for another');

-- Files on the server ---------------------------------------------------------------------------

reset role;
select t.check((select file_size_limit = 10 * 1024 * 1024 from storage.buckets where id = 'photos'),
  'a file may be 10 MB, for a photo at the size the camera took it');
set role authenticated;

select t.changes(t.add_file(1, 2, 'small'), 1, 'a file goes to an empty store');
reset role;
-- The store writes the size once the file is there.
update storage.objects set metadata = jsonb_build_object('size', 200 * 1024 * 1024 - 1);
set role authenticated;
select t.changes(t.add_file(1, 2, 'full'), 1, 'below 200 MB another file fits');
reset role;
update storage.objects set metadata = '{"size": 1}' where metadata is null;
set role authenticated;
select t.fails_with(t.add_file(1, 3, 'small'), '42501', 'at 200 MB no file is accepted');
select t.sign_in(:'alice');
select t.fails_with(t.add_file(1, 3, 'small'), '42501', 'nor from the other parent');
select t.sign_in(:'carol');
select t.changes(t.add_photo(6, 2, 3, :'carol'), 1, 'another family adds a photo');
select t.changes(t.add_file(2, 6, 'small'), 1, 'and its file, for each family has its own 200 MB');
reset role;
delete from storage.objects where name like '%small' and name like t.id('family', 1) || '%';
set role authenticated;
select t.sign_in(:'bob');
select t.changes(t.add_file(1, 3, 'small'), 1, 'once files have left there is room again');
