-- Tests for the backend schema: access rules, server-set fields, families, display names,
-- invitations and the replication setup. Run with supabase/tests/run.sh; any failed check stops the run.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema tests;
grant usage on schema tests to anon, authenticated;

create function tests.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function tests.fails_with(statement text, expected_state text, what text) returns void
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

create function tests.rows_in(table_name text) returns bigint
language plpgsql as $$
declare n bigint;
begin
  execute format('select count(*) from public.%I', table_name) into n;
  return n;
end
$$;

grant execute on all functions in schema tests to anon, authenticated;

-- Shared values between steps, readable by every role.
create table tests.vars (name text primary key, value text);
grant all on tests.vars to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-00000000000a'),  -- alice
  ('00000000-0000-0000-0000-00000000000b'),  -- bob
  ('00000000-0000-0000-0000-00000000000c'),  -- carol
  ('00000000-0000-0000-0000-00000000000d');  -- dave

\set alice '00000000-0000-0000-0000-00000000000a'
\set bob   '00000000-0000-0000-0000-00000000000b'
\set carol '00000000-0000-0000-0000-00000000000c'
\set dave  '00000000-0000-0000-0000-00000000000d'

-- Replication setup (as the database owner) -------------------------------------------------

select tests.check(
  (select array_agg(tablename::text order by tablename) from pg_publication_tables
    where pubname = 'powersync')
  = array['child', 'entry', 'family', 'family_member', 'health_item', 'import_batch', 'memory', 'night_plan',
          'night_rating', 'photo'],
  'the sync publication holds exactly the ten synced tables');

-- The hosted publication once gained tables by hand. Re-applying the reset puts the list back.
alter publication powersync add table public.invitation, public.deleted_record;
\ir ../migrations/20261218195500_reset_sync_publication.sql
select tests.check(
  (select array_agg(tablename::text order by tablename) from pg_publication_tables
    where pubname = 'powersync')
  = array['child', 'entry', 'family', 'family_member', 'memory'],
  'resetting the sync publication removes tables added by hand');
-- That migration predates imports, so re-applying it drops them too; put them back.
alter publication powersync add table public.import_batch, public.photo, public.health_item,
  public.night_plan, public.night_rating;

select tests.check(
  (select rolreplication and rolbypassrls and rolcanlogin from pg_roles
    where rolname = 'powersync_role'),
  'the sync role can replicate and read every row');


select tests.check(
  has_table_privilege('powersync_role', 'public.entry', 'select')
  and not has_table_privilege('powersync_role', 'public.entry', 'insert')
  and not has_table_privilege('powersync_role', 'public.invitation', 'select'),
  'the sync role only reads the synced tables');

select tests.check(
  (select relrowsecurity from pg_class where oid = 'public.invitation'::regclass)
  and (select bool_and(relrowsecurity) from pg_class
        where oid in ('public.family'::regclass, 'public.family_member'::regclass,
                      'public.child'::regclass, 'public.entry'::regclass,
                      'public.memory'::regclass)),
  'row-level security is on for every table');

-- Alice creates the family ------------------------------------------------------------------

set role authenticated;
select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);

insert into tests.vars
select 'family', family_id::text from public.create_family(
  '11111111-1111-4111-8111-111111111111', 'Mia', '2026-10-01', '  Alex ');
insert into tests.vars values ('child', '11111111-1111-4111-8111-111111111111');

select tests.check(
  (select role = 'owner' and status = 'active' from public.family_member
    where user_id = :'alice'),
  'the creator becomes the active owner');

select tests.check(
  (select count(*) = 1 from public.child where name = 'Mia'),
  'the baby profile is created with the family');

select tests.check(
  (select display_name = 'Alex' from public.family_member where user_id = :'alice'),
  'the creator''s display name is stored, trimmed');

select tests.fails_with(
  $$select public.create_family(gen_random_uuid(), 'Second', '2026-10-01', 'Alex')$$,
  'P0001', 'an account cannot create a second family');

-- Entries: server-set fields and checks -----------------------------------------------------

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id, created_at, updated_at)
values ('22222222-2222-4222-8222-222222222222',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'bottle', '2026-12-18 06:00+02', 'Europe/Nicosia', '{"amount_ml": 120}',
        :'alice', '2000-01-01', '2000-01-01');

select tests.check(
  (select created_at > now() - interval '1 minute' and updated_at = created_at
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'the server sets created_at and updated_at, ignoring the phone''s values');

-- Who last changed an entry is set by the server, whatever the phone sends.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id, updated_by)
values ('66666666-6666-4666-8666-666666666666',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'vaccine', now(), 'Europe/Nicosia', '{"name": "MMR"}', :'alice', :'bob');

select tests.check(
  (select updated_by = :'alice' from public.entry
    where id = '66666666-6666-4666-8666-666666666666'),
  'a new entry records its sender as the last to change it, ignoring the phone''s value');
delete from public.entry where id = '66666666-6666-4666-8666-666666666666';

-- Growth design: a parent logs weight, length and head size as one entry.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('77777777-7777-4777-8777-777777777777',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'growth', now(), 'Europe/Nicosia', '{"grams": 5240, "length_mm": 580}', :'alice');
select tests.check(
  (select details ->> 'grams' = '5240' from public.entry
    where id = '77777777-7777-4777-8777-777777777777'),
  'a parent can log growth');
delete from public.entry where id = '77777777-7777-4777-8777-777777777777';

-- Health profile design: a cream put on the baby is an entry, by its name only.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('78787878-7878-4878-8878-787878787878',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'cream', now(), 'Europe/Nicosia', '{"name": "Barrier cream"}', :'alice');
select tests.check(
  (select details = '{"name": "Barrier cream"}'::jsonb from public.entry
    where id = '78787878-7878-4878-8878-787878787878'),
  'a parent can log a cream');
delete from public.entry where id = '78787878-7878-4878-8878-787878787878';

-- Growth design: a parent picks which curves the baby has, and can take the answer back.
update public.child set sex = 'girl'
  where id = (select value::uuid from tests.vars where name = 'child');
select tests.check(
  (select sex = 'girl' from public.child
    where id = (select value::uuid from tests.vars where name = 'child')),
  'a parent can pick the baby''s growth curves');
select tests.fails_with($$update public.child set sex = 'other'$$, '23514',
  'growth curves can only be a girl''s or a boy''s');
update public.child set sex = null
  where id = (select value::uuid from tests.vars where name = 'child');

-- Health profile design: a parent gives the due date of a baby born early, and can take it out.
select tests.check(
  (select due_date is null from public.child
    where id = (select value::uuid from tests.vars where name = 'child')),
  'a baby has no due date until a parent gives one');
update public.child set due_date = '2026-12-24'
  where id = (select value::uuid from tests.vars where name = 'child');
select tests.check(
  (select due_date = '2026-12-24' from public.child
    where id = (select value::uuid from tests.vars where name = 'child')),
  'a parent can give the due date');
update public.child set due_date = null
  where id = (select value::uuid from tests.vars where name = 'child');

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('55555555-5555-4555-8555-555555555555',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'nappy', now(), 'Europe/Nicosia', '{}', :'bob');
select tests.check(
  (select author_id = :'alice' from public.entry
    where id = '55555555-5555-4555-8555-555555555555'),
  'a parent cannot log an entry in another person''s name: the sender is the author');
delete from public.entry where id = '55555555-5555-4555-8555-555555555555';

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'sleep', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'an entry type outside the first release is rejected');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'bottle', now(),
            'Europe/Nicosia', '[1]', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'entry details must be an object');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, ended_at,
            time_zone, details, author_id) values (gen_random_uuid(), %L, %L, 'bottle',
            now(), now() - interval '1 hour', 'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'alice'),
  '23514', 'an entry cannot end before it starts');

insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values ('33333333-3333-4333-8333-333333333333',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'First smile', '2026-11-20', :'alice');

select tests.fails_with(
  $$insert into public.family_member (family_id, user_id, role)
    select family_id, '00000000-0000-0000-0000-00000000000c', 'parent'
    from public.family_member limit 1$$,
  '42501', 'a member cannot add people to the family directly');

-- Bob, not yet a member, sees and changes nothing -------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

select tests.check(
  tests.rows_in('family') + tests.rows_in('family_member') + tests.rows_in('child')
  + tests.rows_in('entry') + tests.rows_in('memory') = 0,
  'C2 a non-member sees no family data');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'bottle', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'bob'),
  '42501', 'C2 a non-member cannot log into the family');

update public.entry set details = '{"amount_ml": 1}'
  where id = '22222222-2222-4222-8222-222222222222';
delete from public.entry where id = '22222222-2222-4222-8222-222222222222';

reset role;
select tests.check(
  (select details = '{"amount_ml": 120}' from public.entry
    where id = '22222222-2222-4222-8222-222222222222'),
  'C2 a non-member cannot change or delete an entry');
set role authenticated;

select tests.fails_with(
  'select * from public.invitation', '42501',
  'invitations cannot be read directly');

-- Invitations -------------------------------------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);
select tests.fails_with(
  format('select public.create_invitation(%L)',
         (select value from tests.vars where name = 'family')),
  'P0001', 'only the owner can invite');

select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
insert into tests.vars
select 'revoked_code',
       public.create_invitation((select value::uuid from tests.vars where name = 'family'));
select public.revoke_invitation(
  (select value from tests.vars where name = 'revoked_code'));
insert into tests.vars
select 'old_code',
       public.create_invitation((select value::uuid from tests.vars where name = 'family'));
insert into tests.vars
select 'code', public.create_invitation((select value::uuid from tests.vars where name = 'family'));

reset role;
select tests.check(
  (select count(*) = 0 from public.invitation i, tests.vars v
    where v.name = 'code' and i.code_hash = v.value),
  'only a hash of the code is stored');
select tests.check(
  (select count(*) = 1 from public.invitation
    where used_at is null and revoked_at is null and expires_at > now()),
  'creating a code withdraws the family''s earlier unused codes');
-- Make another invitation that has already expired.
insert into tests.vars
select 'expired_code', 'EXPIREDC';
insert into public.invitation (family_id, code_hash, created_by, expires_at)
select (select value::uuid from tests.vars where name = 'family'),
       encode(extensions.digest('EXPIREDC', 'sha256'), 'hex'), :'alice', now() - interval '1 minute';
set role authenticated;

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

-- A code that does not work is answered, not raised, so the attempt can be counted.
select tests.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation('WRONG123', 'Sam')),
  'an unknown code is refused');
select tests.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation((select value from tests.vars where name = 'revoked_code'), 'Sam')),
  'a revoked code is refused');
select tests.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation((select value from tests.vars where name = 'old_code'), 'Sam')),
  'a code withdrawn by a newer one is refused');
select tests.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation((select value from tests.vars where name = 'expired_code'), 'Sam')),
  'an expired code is refused');

select tests.fails_with(
  format('select * from public.accept_invitation(%L, %L)',
         (select value from tests.vars where name = 'code'), '   '),
  'P0001', 'joining needs a display name');

select tests.check(
  (select family_id = (select value::uuid from tests.vars where name = 'family')
          and refusal is null
     from public.accept_invitation(
       lower((select value from tests.vars where name = 'code')), 'Sam')),
  'the second parent joins with the code, typed in any case, after four wrong attempts');

select tests.check(
  (select role = 'parent' and display_name = 'Sam' from public.family_member
    where user_id = :'bob'),
  'the second parent joins as a parent, with their display name');

select tests.check(
  tests.rows_in('entry') = 1 and tests.rows_in('memory') = 1 and tests.rows_in('child') = 1
  and tests.rows_in('family_member') = 2,
  'the second parent now sees the family''s data');

select tests.fails_with(
  format('select * from public.accept_invitation(%L, %L)', 'WRONG123', 'Sam'),
  'P0001', 'a parent already in a family cannot use a code');

-- Display names
select public.set_display_name(' Samuel ');
select tests.check(
  (select display_name = 'Samuel' from public.family_member where user_id = :'bob'),
  'a parent can change their own display name');
select tests.fails_with(
  $$select public.set_display_name('')$$, 'P0001', 'a display name cannot be blank');
select tests.fails_with(
  format('select public.set_display_name(%L)', repeat('x', 51)),
  'P0001', 'a display name is at most 50 characters');
select tests.fails_with(
  format($$update public.family_member set display_name = 'Hacked' where user_id = %L$$, :'alice'),
  '42501', 'memberships cannot be edited directly');
select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
select tests.check(
  (select display_name = 'Samuel' from public.family_member where user_id = :'bob'),
  'the other parent sees the new display name');

-- Wrong attempts are limited to five an hour per account.
select set_config('request.jwt.claims', json_build_object('sub', :'carol')::text, false);
select tests.check(
  (select refusal = 'invitation is not valid'
     from public.accept_invitation((select value from tests.vars where name = 'code'), 'Carol')),
  'a code works only once');
select public.accept_invitation('WRONG' || n, 'Carol') from generate_series(2, 5) n;
select tests.check(
  (select family_id is null and refusal = 'too many attempts'
     from public.accept_invitation('WRONG6', 'Carol')),
  'the sixth wrong attempt within an hour is refused as too many');
select tests.fails_with(
  'select * from public.invitation_attempt', '42501',
  'attempts cannot be read directly');
select tests.fails_with(
  $$select public.set_display_name('Carol')$$, 'P0001',
  'someone in no family has no display name to change');

reset role;
select tests.check(
  (select count(*) = 5 from public.invitation_attempt where user_id = :'carol')
  and (select count(*) = 4 from public.invitation_attempt where user_id = :'bob'),
  'only wrong attempts are counted, and a refusal for too many is not');
update public.invitation_attempt set attempted_at = now() - interval '61 minutes'
 where user_id = :'carol';
set role authenticated;
select tests.check(
  (select refusal = 'invitation is not valid' from public.accept_invitation('WRONG7', 'Carol')),
  'attempts older than an hour no longer count');

-- The owner can see whether an invitation is live and withdraw it, without knowing its code.
select tests.fails_with(
  format('select public.invitation_status(%L)', (select value from tests.vars where name = 'family')),
  'P0001', 'someone outside the family cannot ask whether an invitation is live');
select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);
select tests.fails_with(
  format('select public.invitation_status(%L)', (select value from tests.vars where name = 'family')),
  'P0001', 'only the owner can ask whether an invitation is live');
select tests.fails_with(
  format('select public.cancel_invitation(%L)', (select value from tests.vars where name = 'family')),
  'P0001', 'only the owner can withdraw the invitation');
select tests.fails_with(
  format('select public.invitation_for(%L)', (select value from tests.vars where name = 'family')),
  'P0001', 'only the owner can ask whom an invitation is for');
select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
select tests.check(
  public.invitation_status((select value::uuid from tests.vars where name = 'family')) is null,
  'a used or expired invitation is not live');
select tests.check(
  public.invitation_for((select value::uuid from tests.vars where name = 'family')) is null,
  'a used or expired invitation is for nobody');
select public.create_invitation((select value::uuid from tests.vars where name = 'family'), 'guest');
select tests.check(
  public.invitation_status((select value::uuid from tests.vars where name = 'family'))
    between now() + interval '71 hours 59 minutes' and now() + interval '72 hours',
  'a live invitation answers with when it ends, 72 hours after it was made');
select tests.check(
  public.invitation_for((select value::uuid from tests.vars where name = 'family')) = 'guest',
  'an invitation made for a guest says so');
select public.create_invitation((select value::uuid from tests.vars where name = 'family'), 'guest', 'grandmother');
select tests.check(
  public.invitation_for((select value::uuid from tests.vars where name = 'family')) = 'grandmother',
  'an invitation that carries who the guest is answers with that, not with the one it replaced');
select public.cancel_invitation((select value::uuid from tests.vars where name = 'family'));
select tests.check(
  public.invitation_status((select value::uuid from tests.vars where name = 'family')) is null,
  'a withdrawn invitation is not live');
select tests.check(
  public.invitation_for((select value::uuid from tests.vars where name = 'family')) is null,
  'a withdrawn invitation is for nobody');
reset role;
select tests.check(
  (select count(*) = 0 from public.invitation
    where used_at is null and revoked_at is null and expires_at > now()),
  'withdrawing leaves no working code');
select tests.check(
  (select count(*) = 1 from public.invitation where used_at is not null and revoked_at is null),
  'withdrawing does not touch the invitation that was used');
set role authenticated;

-- Edits, attribution and deletes ------------------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

update public.entry
   set details = '{"amount_ml": 150}', author_id = :'bob', created_at = '2000-01-01'
 where id = '22222222-2222-4222-8222-222222222222';

select tests.check(
  (select author_id = :'alice' and created_at > '2000-01-02' and updated_at >= created_at
          and details = '{"amount_ml": 150}'
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'an edit keeps the original author and creation time');

select tests.check(
  (select updated_by = :'bob' and author_id = :'alice' from public.entry
    where id = '22222222-2222-4222-8222-222222222222'),
  'an edit records who made it as the last to change it');

update public.entry set updated_by = :'alice', details = '{"amount_ml": 155}'
 where id = '22222222-2222-4222-8222-222222222222';
select tests.check(
  (select updated_by = :'bob' from public.entry
    where id = '22222222-2222-4222-8222-222222222222'),
  'a phone cannot name someone else as the last to change an entry');

-- The same edit sent as an upsert of the whole row, as a phone may send it.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
select id, family_id, child_id, type, occurred_at, time_zone, '{"amount_ml": 160}', author_id
  from public.entry where id = '22222222-2222-4222-8222-222222222222'
on conflict (id) do update set details = excluded.details;

select tests.check(
  (select author_id = :'alice' and details = '{"amount_ml": 160}'
     from public.entry where id = '22222222-2222-4222-8222-222222222222'),
  'the other parent can edit an entry by upsert, and the author stays');

select tests.fails_with(
  format($$update public.entry set family_id = gen_random_uuid() where id = %L$$,
         '22222222-2222-4222-8222-222222222222'),
  '42501', 'C1 C2 an entry cannot be moved to another family');

select set_config('request.jwt.claims', json_build_object('sub', :'alice')::text, false);
delete from public.entry where id = '22222222-2222-4222-8222-222222222222';

select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);
update public.entry set details = '{"amount_ml": 90}'
  where id = '22222222-2222-4222-8222-222222222222';
select tests.check(tests.rows_in('entry') = 0,
  'C4 a delete wins: a later edit from the other phone does not bring the entry back');

-- The same late edit sent as an upsert of the whole row, as a phone may send it.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details,
                          author_id)
values ('22222222-2222-4222-8222-222222222222',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'bottle', '2026-12-18 06:00+02', 'Europe/Nicosia', '{"amount_ml": 90}', :'bob')
on conflict (id) do update set details = excluded.details;
select tests.check(tests.rows_in('entry') = 0,
  'C4 a delete wins: a later upsert from the other phone does not bring the entry back');

delete from public.memory where id = '33333333-3333-4333-8333-333333333333';
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values ('33333333-3333-4333-8333-333333333333',
        (select value::uuid from tests.vars where name = 'family'),
        (select value::uuid from tests.vars where name = 'child'),
        'First smile, edited', '2026-11-20', :'bob')
on conflict (id) do update set title = excluded.title;
select tests.check(tests.rows_in('memory') = 0,
  'C4 a delete wins for memories too');

select tests.fails_with('select * from public.deleted_record', '42501',
  'deletion markers cannot be read directly');

-- A child from another family cannot be used ------------------------------------------------

select set_config('request.jwt.claims', json_build_object('sub', :'dave')::text, false);
select tests.fails_with(
  $$select public.create_family(gen_random_uuid(), 'Leo', '2026-09-01', ' ')$$,
  'P0001', 'creating a family needs a display name');

insert into tests.vars
select 'other_family', family_id::text from public.create_family(
  '44444444-4444-4444-8444-444444444444', 'Leo', '2026-09-01', 'Dave');

select tests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy', now(),
            'Europe/Nicosia', '{}', %L)$$,
         (select value from tests.vars where name = 'other_family'),
         '11111111-1111-4111-8111-111111111111', :'dave'),
  '23503', 'C1 an entry must use a child of its own family');

-- Removed members and signed-out users ------------------------------------------------------

reset role;
update public.family_member set status = 'removed' where user_id = :'bob';
set role authenticated;
select set_config('request.jwt.claims', json_build_object('sub', :'bob')::text, false);

select tests.check(
  tests.rows_in('family') + tests.rows_in('family_member') + tests.rows_in('child')
  + tests.rows_in('entry') + tests.rows_in('memory') = 0,
  'C2 a removed member sees nothing');

select tests.fails_with(
  format($$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
            values (gen_random_uuid(), %L, %L, 'x', '2026-12-01', %L)$$,
         (select value from tests.vars where name = 'family'),
         (select value from tests.vars where name = 'child'), :'bob'),
  '42501', 'C2 a removed member cannot write');

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);

select tests.fails_with(format('select count(*) from public.%I', t), '42501',
         format('C2 a signed-out user cannot read %s', t))
  from unnest(array['family', 'family_member', 'child', 'entry', 'memory', 'invitation']) t;
select tests.fails_with(
  $$select public.create_family(gen_random_uuid(), 'x', '2026-01-01', 'x')$$, '42501',
  'a signed-out user cannot call the family functions');

reset role;

-- Deleting a whole family (as account deletion will) removes its rows and leaves no markers.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
select gen_random_uuid(), f.value::uuid, c.value::uuid, 'nappy', now(), 'Europe/Nicosia', :'alice'
  from tests.vars f, tests.vars c where f.name = 'family' and c.name = 'child';
delete from public.family where id = (select value::uuid from tests.vars where name = 'family');
select tests.check(
  (select count(*) = 0 from public.child c, tests.vars v
    where v.name = 'family' and c.family_id = v.value::uuid)
  and (select count(*) = 0 from public.deleted_record d, tests.vars v
        where v.name = 'family' and d.family_id = v.value::uuid),
  'a family can be deleted with everything in it');

\echo 'All sync-proof schema checks passed.'
