-- Tests for a nappy's photo when two things happen at once: a photo is added while the nappy is corrected to one that
-- is not dirty. Whichever comes first, no photo is left on it. The races need sessions of their own, so they run through
-- dblink.
-- Run with supabase/tests/run.sh; any failed check stops the run.
--
-- One family: alice (owner) and bob (parent).

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

create schema t;
create extension dblink schema t;

create function t.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Opens a session of its own, signed in as this user.
create function t.open(session text, user_id uuid) returns void
language plpgsql as $$
begin
  perform t.dblink_connect(session, format('host=%s port=%s dbname=%s user=%s application_name=%s',
    split_part(current_setting('unix_socket_directories'), ',', 1), current_setting('port'),
    current_database(), session_user, session));
  perform t.dblink_exec(session, format('set request.jwt.claims = %L',
    json_build_object('sub', user_id)::text));
  perform t.dblink_exec(session, 'set role authenticated');
end
$$;

-- Waits until the session's statement has either finished or is stuck behind a lock.
create function t.settle(session text) returns void
language plpgsql as $$
begin
  for i in 1..200 loop
    perform pg_stat_clear_snapshot();
    if t.dblink_is_busy(session) = 0 or exists (
      select 1 from pg_stat_activity a
       where a.datname = current_database() and a.application_name = session
          and a.wait_event_type = 'Lock') then
      return;
    end if;
    perform pg_sleep(0.05);
  end loop;
  raise exception 'FAILED: session % neither finished nor waits', session;
end
$$;

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
create function t.id(kind text, n int) returns uuid
language sql immutable as $$ select md5(kind || n)::uuid $$;
insert into auth.users (id) values (:'alice'), (:'bob');
insert into public.family (id) values (t.id('family', 1));
insert into public.child (id, family_id, name, birth_date) values
  (t.id('child', 1), t.id('family', 1), 'Mia', '2026-10-01');
insert into public.family_member (family_id, user_id, role, display_name) values
  (t.id('family', 1), :'alice', 'owner', 'Alice'),
  (t.id('family', 1), :'bob', 'parent', 'Bob');
insert into public.photo_key (id, family_id) values (t.id('key', 1), t.id('family', 1));
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
  select t.id('entry', n), t.id('family', 1), t.id('child', 1), 'nappy', '2026-12-20T08:00:00Z', 'UTC',
         '{"kind":"dirty","rash":false}', :'alice' from generate_series(1, 2) as n;

create function t.add_photo(n int, sender uuid) returns text
language sql as $$
  select format('insert into public.photo (id, family_id, entry_id, key_id, locked_key, author_id)
                 values (%L, %L, %L, %L, ''locked'', %L)',
                t.id('photo', n), t.id('family', 1), t.id('entry', n), t.id('key', 1), sender) $$;
create function t.not_dirty(n int) returns text
language sql as $$
  select format('update public.entry set details = %L where id = %L',
                '{"kind":"wet","rash":false}', t.id('entry', n)) $$;

select t.open('alice', :'alice');
select t.open('bob', :'bob');

-- The correction arrives while the photo is being added. --------------------------------------------
select t.dblink_exec('alice', 'begin');
select t.dblink_exec('alice', t.add_photo(1, :'alice'));
select t.dblink_send_query('bob', t.not_dirty(1));
select t.settle('bob');
select t.dblink_exec('alice', 'commit');
select * from t.dblink_get_result('bob') as r (result text) \g /dev/null
select * from t.dblink_get_result('bob') as r (result text) \g /dev/null
select t.check((select details ->> 'kind' from public.entry where id = t.id('entry', 1)) = 'wet', 'the nappy is wet');
select t.check((select count(*) from public.photo) = 0, 'a photo added just before the correction goes');

-- The photo arrives while the nappy is being corrected. ---------------------------------------------
select t.dblink_exec('bob', 'begin');
select t.dblink_exec('bob', t.not_dirty(2));
select t.dblink_send_query('alice', t.add_photo(2, :'alice'));
select t.settle('alice');
select t.dblink_exec('bob', 'commit');
select * from t.dblink_get_result('alice') as r (result text) \g /dev/null
select * from t.dblink_get_result('alice') as r (result text) \g /dev/null
select t.check((select count(*) from public.photo) = 0, 'a photo added just after the correction is dropped');
