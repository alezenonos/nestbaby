-- Tests for a photo on an entry of the log (a dirty nappy): it follows the entry, for parents only, one each.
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

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set carol '00000000-0000-0000-0000-0000000000c1'
\set gina  '00000000-0000-0000-0000-0000000000d1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'gina');

-- Families 1 and 2, each with a key; entries, memories and photos are named by a number.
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
insert into public.family_member (family_id, user_id, role, display_name, relationship) values
  (t.id('family', 1), :'gina', 'guest', 'Gina', 'grandmother');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id) values
  (t.id('memory', 1), t.id('family', 1), t.id('child', 1), 'First walk', '2026-12-06', :'alice');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
  select t.id('entry', n), t.id('family', f), t.id('child', f), 'nappy', '2026-12-20T08:00:00Z', 'UTC',
         '{"kind":"dirty","rash":false}', by::uuid
    from (values (1, 1, :'alice'), (2, 1, :'alice'), (3, 1, :'gina'), (4, 2, :'carol')) as e (n, f, by);
insert into public.photo_key (id, family_id) values
  (t.id('key', 1), t.id('family', 1)), (t.id('key', 2), t.id('family', 2));

-- As the phone sends the record of a photo on an entry, on a memory, or on both or neither (null).
create function t.add_photo(photo int, family int, entry int, memory int, sender uuid) returns text
language sql as $$
  select format('insert into public.photo (id, family_id, entry_id, memory_id, key_id, locked_key, author_id)
                 values (%L, %L, %L, %L, %L, ''locked'', %L) on conflict do nothing',
                t.id('photo', photo), t.id('family', family), t.id('entry', entry), t.id('memory', memory),
                t.id('key', family), sender) $$;
create function t.photos(n int) returns bigint
language sql as $$ select count(*) from public.photo where id = t.id('photo', n) $$;
grant execute on all functions in schema t to authenticated;
set role authenticated;

-- One photo on a nappy ----------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.changes(t.add_photo(1, 1, 1, null, :'alice'), 1, 'a parent adds a photo to a nappy');
select t.sign_in(:'bob');
select t.check(t.photos(1) = 1, 'the other parent sees it');
select t.fails_with(t.add_photo(2, 1, 1, null, :'bob'), '23514', 'a second photo on the nappy is refused');
select t.changes(t.add_photo(1, 1, 1, null, :'bob'), 0, 'sending the first again is not a second');
select t.changes(t.add_photo(3, 1, 3, null, :'bob'), 1, 'a parent adds one to a nappy a guest logged');
select t.changes(format('delete from public.photo where id = %L', t.id('photo', 1)), 1, 'a parent deletes the photo');
select t.check((select count(*) from public.entry where id = t.id('entry', 1)) = 1, 'and the nappy stays');
select t.changes(t.add_photo(1, 1, 1, null, :'bob'), 0, 'a deleted photo sent late stays deleted');
select t.check(t.photos(1) = 0, 'and is not back');
select t.changes(t.add_photo(4, 1, 1, null, :'bob'), 1, 'and there is room for another');

-- On a nappy or on a memory -----------------------------------------------------------------------

select t.fails_with(t.add_photo(5, 1, null, null, :'bob'), '23514', 'a photo on nothing is refused');
select t.fails_with(t.add_photo(5, 1, 2, 1, :'bob'), '23514', 'a photo on both a nappy and a memory is refused');
select t.changes(t.add_photo(6, 1, null, 1, :'bob'), 1, 'a photo on a memory still goes in');
select t.changes(t.add_photo(7, 1, null, 1, :'bob'), 1, 'and a second one there');

-- Other people (C2) -------------------------------------------------------------------------------

select t.sign_in(:'gina');
select t.check((select count(*) from public.entry where id = t.id('entry', 1)) = 1, 'C2: a guest sees the nappy');
select t.check((select count(*) from public.photo) = 0, 'C2: but no photo of it');
select t.fails_with(t.add_photo(8, 1, 2, null, :'gina'), '42501', 'C2: a guest cannot add a photo to a nappy');
select t.sign_in(:'carol');
select t.check((select count(*) from public.photo) = 0, 'C2: another family sees no photo');
select t.fails_with(t.add_photo(8, 1, 2, null, :'carol'), '42501', 'C2: nor adds one to a nappy that is not theirs');
select t.fails_with(t.add_photo(8, 2, 1, null, :'carol'), '23503', 'C2: nor names that nappy in a photo of its own');

-- A nappy that is not dirty after all ------------------------------------------------------------

select t.sign_in(:'alice');
select t.changes(t.add_photo(10, 1, 2, null, :'alice'), 1, 'a photo on another dirty nappy');
select t.sign_in(:'gina');
select t.changes(format('update public.entry set details = %L where id = %L',
                        '{"kind":"both","rash":true}', t.id('entry', 3)), 1, 'a guest corrects their nappy to both');
select t.changes(format('update public.entry set details = %L where id = %L',
                        '{"kind":"wet","rash":false}', t.id('entry', 3)), 1, 'then to wet only');
select t.sign_in(:'alice');
select t.check(t.photos(3) = 0, 'which takes its photo off, as a guest cannot do that themselves');
select t.check(t.photos(10) = 1, 'and leaves the photos of other nappies');
select t.changes(format('update public.entry set details = %L where id = %L',
                        '{"kind":"both","rash":true}', t.id('entry', 2)), 1, 'a dirty nappy becomes both');
select t.check(t.photos(10) = 1, 'and keeps its photo');
select t.changes(t.add_photo(11, 1, 3, null, :'alice'), 0, 'a photo sent late for the wet nappy is dropped');
select t.changes(format('update public.entry set details = %L where id = %L',
                        '{"kind":"dirty","rash":false}', t.id('entry', 3)), 1, 'the nappy is dirty again');
select t.changes(t.add_photo(12, 1, 3, null, :'alice'), 1, 'and takes a photo');
select t.changes(format('update public.entry set details = %L where id = %L',
                        '{"kind":"dry","rash":false}', t.id('entry', 2)), 1, 'a nappy corrected to dry');
select t.check(t.photos(10) = 0, 'loses its photo too');

-- Deleting the nappy ------------------------------------------------------------------------------

select t.sign_in(:'gina');
select t.changes(format('delete from public.entry where id = %L', t.id('entry', 3)), 1, 'a guest deletes their nappy');
select t.sign_in(:'alice');
select t.check(t.photos(12) = 0, 'and its photo goes with it');
select t.changes(t.add_photo(9, 1, 3, null, :'alice'), 0, 'a photo sent late for a deleted nappy is dropped');
reset role;
select t.check((select count(*) from public.deleted_photo where id = t.id('photo', 12)) = 1,
               'and the clean-up knows its files can go');
