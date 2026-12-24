-- Tests for photos that only pass through the server (C2, C4): a file goes once every active parent has the
-- photo, never before, and nobody else can say so.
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

create table t.vars (name text primary key, value uuid);
grant all on t.vars to authenticated;
create function t.v(var_name text) returns uuid
language sql stable as $$ select value from t.vars where name = var_name $$;
grant execute on all functions in schema t to authenticated;

\set alice '00000000-0000-0000-0000-0000000000a1'
\set bob   '00000000-0000-0000-0000-0000000000b1'
\set carol '00000000-0000-0000-0000-0000000000c1'
\set gina  '00000000-0000-0000-0000-0000000000f1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'gina');
insert into t.vars values
  ('family_a', 'aaaaaaaa-0000-4000-8000-0000000000ff'), ('family_b', 'bbbbbbbb-0000-4000-8000-0000000000ff'),
  ('memory_a', 'aaaaaaaa-0000-4000-8000-000000000021'), ('memory_b', 'bbbbbbbb-0000-4000-8000-000000000021'),
  ('photo_1', 'aaaaaaaa-0000-4000-8000-000000000041'), ('photo_2', 'aaaaaaaa-0000-4000-8000-000000000042'),
  ('photo_3', 'aaaaaaaa-0000-4000-8000-000000000043'), ('photo_b', 'bbbbbbbb-0000-4000-8000-000000000041');

insert into public.family (id) values (t.v('family_a')), (t.v('family_b'));
insert into public.family_member (family_id, user_id, role, display_name, relationship) values
  (t.v('family_a'), :'alice', 'owner', 'Alice', null), (t.v('family_a'), :'bob', 'parent', 'Bob', null),
  (t.v('family_a'), :'gina', 'guest', 'Gina', 'grandmother'), (t.v('family_b'), :'carol', 'owner', 'Carol', null);
insert into public.child (id, family_id, name, birth_date) values
  ('aaaaaaaa-0000-4000-8000-000000000001', t.v('family_a'), 'Mia', '2026-10-01'),
  ('bbbbbbbb-0000-4000-8000-000000000001', t.v('family_b'), 'Leo', '2026-09-15');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id) values
  (t.v('memory_a'), t.v('family_a'), 'aaaaaaaa-0000-4000-8000-000000000001', 'First walk', '2026-12-06', :'alice'),
  (t.v('memory_b'), t.v('family_b'), 'bbbbbbbb-0000-4000-8000-000000000001', 'First smile', '2026-12-06', :'carol');
insert into public.photo_key (id, family_id) values
  ('aaaaaaaa-0000-4000-8000-0000000000ee', t.v('family_a')), ('bbbbbbbb-0000-4000-8000-0000000000ee', t.v('family_b'));

-- Adds a photo and its two files, as if a phone had sent them.
create function t.photo(photo text, letter text, author uuid) returns void
language sql as $$
  insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
    select t.v(photo), t.v('family_' || letter), t.v('memory_' || letter), k.id, 'locked', author
      from public.photo_key k where k.family_id = t.v('family_' || letter);
  insert into storage.objects (bucket_id, name)
    select 'photos', t.v('family_' || letter) || '/' || t.v(photo) || '/' || size from unnest(array['small', 'full']) size
$$;
select t.photo('photo_1', 'a', :'alice'), t.photo('photo_2', 'a', :'alice'), t.photo('photo_b', 'b', :'carol');
insert into storage.objects (bucket_id, name) values ('photos', 'notes.txt'),
  ('photos', 'aaaaaaaa-0000-4000-8000-0000000000ff/aaaaaaaa-0000-4000-8000-000000000099/full');

-- What the clean-up is told to delete, as 'photo_1 full, photo_1 small'.
create function t.to_clear() returns text
language sql as $$
  select coalesce(string_agg(v.name || ' ' || split_part(f, '/', 3), ', ' order by v.name, f), '')
    from public.photo_files_to_clear('the token') f join t.vars v on v.value::text = split_part(f, '/', 2)
$$;

-- The hourly start ---------------------------------------------------------------------------

select t.check((select count(*) = 1 and bool_and(schedule = '7 * * * *') from cron.job), 'the clean-up starts every hour');
select t.check((select length(secret) >= 32 from vault.secrets where name = 'photo_cleanup_token'),
  'C2 the token is long and made by the database');
select t.fails_with((select command from cron.job), 'P0001', 'without the function''s address the start fails, and says so');
select vault.create_secret('https://example.test/clear-photos', 'photo_cleanup_url') \g /dev/null
do $$ begin execute (select command from cron.job); end $$;
select t.check((select count(*) = 1 and bool_and(q.url = 'https://example.test/clear-photos'
                       and q.headers ->> 'x-cleanup-token' = s.secret)
                  from net.http_request_queue q, vault.secrets s where s.name = 'photo_cleanup_token'),
  'the start calls the function with the token');
set role authenticated;
select t.fails_with('select public.start_photo_cleanup()', '42501', 'C2 a phone cannot start the clean-up');
reset role;
update vault.secrets set secret = 'the token' where name = 'photo_cleanup_token';

-- Confirming ---------------------------------------------------------------------------------

select t.check(t.to_clear() = '', 'C4 nothing is deleted while no parent has confirmed');
set role authenticated;
select t.sign_in(:'alice');
select public.photo_received(array[t.v('photo_1'), t.v('photo_2'), t.v('photo_b')]) \g /dev/null
reset role;
select t.check(t.to_clear() = '', 'C4 nothing is deleted while the other parent has not confirmed');
select t.check((select count(*) = 2 from public.photo_receipt), 'C2 a parent cannot confirm for another family');

set role authenticated;
select t.sign_in(:'gina');
select public.photo_received(array[t.v('photo_1')]) \g /dev/null
select t.fails_with('select * from public.photo_receipt', '42501', 'C2 a phone cannot read who has which photo');
select t.fails_with(format('insert into public.photo_receipt (photo_id, user_id) values (%L, %L)',
  t.v('photo_1'), :'bob'), '42501', 'C2 a phone cannot confirm for someone else');
select t.fails_with('select public.photo_files_to_clear(''the token'')', '42501', 'C2 a phone cannot run the clean-up');
reset role;
select t.check((select count(*) = 2 from public.photo_receipt), 'C2 a guest''s confirmation does not count');
select t.fails_with('select public.photo_files_to_clear(''wrong'')', 'P0001', 'C2 the clean-up needs its token');
select t.fails_with('select public.photo_files_to_clear(null)', 'P0001', 'C2 the clean-up refuses a missing token');

set role authenticated;
select t.sign_in(:'bob');
select t.check(public.is_visible_photo_file(t.v('family_a') || '/' || t.v('photo_1') || '/full'),
  'the other parent can fetch a photo that waits');
select public.photo_received(array[t.v('photo_1')]) \g /dev/null
select public.photo_received(array[t.v('photo_1')]) \g /dev/null
reset role;
select t.check(t.to_clear() = 'photo_1 full, photo_1 small', 'C4 a photo both parents have leaves the server, and only that one');
select t.check(t.to_clear() = 'photo_1 full, photo_1 small', 'a delete that failed is asked for again');
delete from storage.objects where name like '%' || t.v('photo_1') || '%';
select t.check(t.to_clear() = '', 'files that are gone are not asked for again');
select t.check((select delivered_at is not null from public.photo where id = t.v('photo_1'))
           and (select delivered_at is null from public.photo where id = t.v('photo_2')),
  'the photo''s record stays and says that it was handed over');

set role authenticated;
select t.sign_in(:'bob');
select t.check(not public.is_visible_photo_file(t.v('family_a') || '/' || t.v('photo_1') || '/full'),
  'a photo that was handed over can no longer be fetched or stored');
select t.fails_with(format('update public.photo set delivered_at = null where id = %L', t.v('photo_1')), '42501',
  'a phone cannot change the mark');
select t.changes(format('insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id, delivered_at)
  values (%L, %L, %L, %L, %L, %L, now())', t.v('photo_3'), t.v('family_a'), t.v('memory_a'),
  'aaaaaaaa-0000-4000-8000-0000000000ee', 'locked', :'bob'), 1, 'a parent adds a photo');
select t.check((select delivered_at is null from public.photo where id = t.v('photo_3')), 'a new photo is never handed over yet');
reset role;

-- Someone leaves -----------------------------------------------------------------------------

update public.family_member set status = 'removed' where user_id = :'bob';
select t.check(t.to_clear() = 'photo_2 full, photo_2 small',
  'C4 when the other parent has left, what the remaining one has is not kept for nobody');
select t.check((select delivered_at is null from public.photo where id = t.v('photo_3')),
  'C4 a photo the remaining parent does not have stays');

-- Deleted ------------------------------------------------------------------------------------

delete from storage.objects where name like '%' || t.v('photo_2') || '%';
delete from public.photo where id = t.v('photo_b');
select t.check(t.to_clear() = 'photo_b full, photo_b small', 'a deleted photo''s files leave the server');
select t.check((select count(*) = 0 from public.photo_files_to_clear('the token') f where f like '%99/full' or f = 'notes.txt'),
  'a file without a record or a note of a delete stays');
delete from auth.users where id = :'bob';
select t.check((select count(*) = 0 from public.photo_receipt where user_id = :'bob'), 'an account''s confirmations go with it');
