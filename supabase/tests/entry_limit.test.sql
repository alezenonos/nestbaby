-- Tests for the daily limit on entries: 500 logged and 50,000 imported per family and UTC day (design of 2026-12-25).
-- Run with supabase/tests/run.sh; any failed check stops the run.
--
-- Family 1: alice (owner), bob (parent) and dave (a guest, later removed). Family 2: carol (owner).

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
\set dave  '00000000-0000-0000-0000-0000000000d1'
insert into auth.users (id) values (:'alice'), (:'bob'), (:'carol'), (:'dave');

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
insert into public.family_member (family_id, user_id, role, display_name, relationship, joined_at) values
  (t.id('family', 1), :'dave', 'guest', 'Dana', 'day_carer', now() - interval '60 days');

-- Entries named [first] to [last], that happened at noon UTC [days] days ago, sent by [sender] as a phone sends
-- them: an update when the entry is there already.
create function t.log(first int, last int, days int, sender uuid, family int default 1) returns text
language sql as $$
  select format('insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
                 select t.id(''entry'', n), %L, %L, ''nappy'',
                        (date_trunc(''day'', now() at time zone ''utc'') - make_interval(days => %s, hours => -12))
                          at time zone ''utc'', ''UTC'', %L
                   from generate_series(%s, %s) n
                 on conflict (id) do update set details = ''{"kind": "wet"}''',
                t.id('family', family), t.id('child', family), days, sender, first, last) $$;
-- The same as part of an import, sent as the phone sends imports: an entry that is there already is left alone.
create function t.bring_in(first int, last int, sender uuid) returns text
language sql as $$
  select format('insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id, import_id)
                 select t.id(''old'', n), %L, %L, ''nappy'', now() - interval ''3 days'', ''UTC'', %L, %L
                   from generate_series(%s, %s) n on conflict do nothing',
                t.id('family', 1), t.id('child', 1), sender, t.id('import', 1), first, last) $$;
grant execute on all functions in schema t to authenticated;
set role authenticated;

-- Logged entries --------------------------------------------------------------------------------

select t.sign_in(:'alice');
select t.changes(t.log(1, 500, 3, :'alice'), 500, 'C4 a phone back from offline sends 500 entries of one day');
select t.changes(t.log(501, 1000, 4, :'alice'), 500, 'C4 and 500 of another day, all at once');
select t.sign_in(:'bob');
select t.changes(t.log(1001, 1499, 3, :'bob'), 499, 'what no longer fits its own day counts for today');
select t.changes(t.log(1500, 1500, 0, :'bob'), 1, 'the 500th entry of today is accepted');
select t.fails_with(t.log(1501, 1501, 0, :'bob'), 'PT429', 'the 501st is refused, for now');
select t.sign_in(:'alice');
select t.fails_with(t.log(1501, 1501, 0, :'alice'), 'PT429', 'also from the other parent');
select t.fails_with(t.log(1501, 1501, 3, :'alice'), 'PT429', 'and for a past day that is full');
select t.check((select count(*) from public.entry) = 1500, 'nothing of a refused entry is kept');

select t.changes(t.log(1501, 1501, 30, :'alice'), 1, 'an entry of 30 days ago still counts for its own day');
select t.fails_with(t.log(1502, 1502, 31, :'alice'), 'PT429', 'one of 31 days ago counts for today');
select t.fails_with(t.log(1502, 1502, -1, :'alice'), 'PT429', 'and so does one in the future');

select t.changes(t.log(1500, 1500, 0, :'alice'), 1, 'sending an entry again, or editing it, needs no room');
select t.changes(format('update public.entry set occurred_at = now() where id = %L', t.id('entry', 1)), 1,
                 'nor does moving one to a full day');
select t.changes(format('delete from public.entry where id = %L', t.id('entry', 1500)), 1, 'an entry is deleted');
select t.fails_with(t.log(1502, 1502, 0, :'alice'), 'PT429', 'which makes no room');
select t.changes(t.log(1500, 1500, 0, :'alice'), 0, 'a deleted entry sent again is still skipped, not refused');

select t.sign_in(:'carol');
select t.changes(t.log(2001, 2001, 0, :'carol', 2), 1, 'another family has its own 500');
select t.fails_with('select * from public.entry_count', '42501', 'nobody reads the counts');
select t.fails_with('delete from public.entry_count', '42501', 'or clears them');
select t.fails_with(format('select public.take_entry_room(%L, current_date, ''logged'', 500)', t.id('family', 1)), '42501',
                    'or uses up the room of a family');

-- Imported entries ------------------------------------------------------------------------------

select t.sign_in(:'alice');
insert into public.import_batch (id, family_id, created_by) values (t.id('import', 1), t.id('family', 1), :'alice');
select t.changes(t.bring_in(1, 500, :'alice'), 500, 'an import brings in 500 entries at once, though today is full');
select t.changes(t.bring_in(1, 500, :'alice'), 0, 'sending them again needs no room');
select t.sign_in(:'dave');
select t.fails_with(t.bring_in(503, 503, :'dave'), 'PT429', 'a guest cannot get past the 500 by naming an import');
reset role;
-- As if the import had gone on to one short of its limit.
select t.changes('update public.entry_count set entries = entries + 49499 where kind = ''imported''', 1, 'the 500 were counted');
set role authenticated;
select t.sign_in(:'alice');
select t.changes(t.bring_in(501, 501, :'alice'), 1, 'the 50,000th entry of today is accepted');
select t.fails_with(t.bring_in(400, 502, :'alice'), 'PT429', 'the 50,001st is refused, for now');
reset role;

-- Someone who left ------------------------------------------------------------------------------

update public.family_member set status = 'removed' where user_id = :'dave';
set role authenticated;
select t.sign_in(:'dave');
-- A phone that may no longer read the family sends a plain insert.
select t.changes(replace(t.log(3001, 3500, 40, :'dave'), 'on conflict (id) do update set details = ''{"kind": "wet"}''',
                         ''), 500, 'C4 what a removed member had not sent arrives, though today is full');
select t.fails_with(replace(t.log(3501, 3501, 5, :'dave'),
                            'on conflict (id) do update set details = ''{"kind": "wet"}''', ''),
                    'PT429', 'up to 500 a day');
reset role;
select t.check((select sum(entries) from public.entry_count where family_id = t.id('family', 1) and kind = 'left') = 500
               and not exists (select from public.entry_count where kind = 'logged' and entries > 500),
               'and it takes none of the family''s own room');

-- A new day -------------------------------------------------------------------------------------

-- Today's counts become yesterday's.
update public.entry_count set day = day - 1 where day = (now() at time zone 'utc')::date;
set role authenticated;
select t.sign_in(:'alice');
select t.changes(t.log(1502, 1502, 0, :'alice'), 1, 'C4 the entry that waited is accepted the next day');
select t.changes(t.bring_in(400, 502, :'alice'), 1, 'and the import carries on');
reset role;

delete from public.family where id = t.id('family', 1);
select t.check((select count(*) from public.entry_count) = 1, 'the counts go with their family');
