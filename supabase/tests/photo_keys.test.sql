-- Tests for the family's photo key when two things happen at once, and after a restore (C2): a
-- parent who is removed while their phone asks for the key never ends up with the key in use.
-- The races need sessions of their own, so they run through dblink.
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
\set family 'aaaaaaaa-0000-4000-8000-0000000000ff'
insert into auth.users (id) values (:'alice'), (:'bob');
insert into public.family (id) values (:'family');
insert into public.family_member (family_id, user_id, role, status, display_name) values
  (:'family', :'alice', 'owner', 'active', 'Alice'),
  (:'family', :'bob', 'parent', 'active', 'Bob');

select t.open('alice', :'alice');
select t.open('bob', :'bob');

-- Bob's phone asks while his removal is under way. ------------------------------------------------
select t.dblink_exec('alice', 'begin');
select * from t.dblink('alice', format('select count(*) from public.photo_keys(%L)', :'family'))
  as r (n bigint) \g /dev/null
select * from t.dblink('alice', format('select public.remove_member(%L)::text', :'bob'))
  as r (n text) \g /dev/null
select t.dblink_send_query('bob', format('select secret from public.photo_keys(%L)', :'family'));
select t.settle('bob');
select t.dblink_exec('alice', 'commit');
select t.check(
  (select count(*) from t.dblink_get_result('bob', false) as r (secret text)) = 0,
  'C2: a parent whose removal finishes while they wait for the key gets no key');
select * from t.dblink_get_result('bob', false) as r (secret text) \g /dev/null

-- Bob's phone makes the first key just before he is removed. --------------------------------------
delete from public.photo_key;
update public.family_member set status = 'active' where user_id = :'bob';
select t.dblink_exec('bob', 'begin');
select t.check(
  (select count(*) from t.dblink('bob', format('select secret from public.photo_keys(%L)', :'family'))
    as r (secret text)) = 1,
  'a parent gets the first key');
select t.dblink_send_query('alice', format('select public.remove_member(%L)::text', :'bob'));
select t.settle('alice');
select t.dblink_exec('bob', 'commit');
select * from t.dblink_get_result('alice') as r (n text) \g /dev/null
select * from t.dblink_get_result('alice') as r (n text) \g /dev/null
select t.check(
  (select count(*) = 1 and bool_and(retired_at is not null) from public.photo_key),
  'C2: a key made while its maker is being removed is retired');

-- A restore brings back the key's row but not its secret. -----------------------------------------
delete from public.photo_key;
select * from t.dblink('alice', format('select key_id from public.photo_keys(%L)', :'family'))
  as r (key_id uuid) \g /dev/null
delete from vault.secrets;
select t.check(
  (select count(*) = 1 and bool_and(in_use) and bool_and(length(secret) = 44)
     from t.dblink('alice', format('select secret, in_use from public.photo_keys(%L)', :'family'))
       as r (secret text, in_use boolean)),
  'a key whose secret is gone is replaced by a new one');
select t.check(
  (select count(*) = 2 and count(*) filter (where retired_at is null) = 1 from public.photo_key),
  'the key without a secret is kept as retired, for a later repair');

select t.dblink_disconnect('alice');
select t.dblink_disconnect('bob');
