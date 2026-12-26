-- Tests for guest accounts: what a guest can read and change, the two-parent limit, guest codes,
-- removing a member and leaving. Run with supabase/tests/run.sh; any failed check stops the run.
-- run.sh then checks the sync filter against the access rules on this data, guests included.
--
-- alice owns the family; bob is the other parent; gina and dan join as guests; frank joins as a
-- parent after bob left; erin has an account but no family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema guests;
grant usage on schema guests to anon, authenticated;

create function guests.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given SQLSTATE.
create function guests.fails_with(statement text, expected_state text, what text) returns void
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
create function guests.changes_nothing(statement text, what text) returns void
language plpgsql as $$
declare n bigint;
begin
  execute statement;
  get diagnostics n = row_count;
  perform guests.check(n = 0, what);
end
$$;

-- Signs in as the given user for the rest of the session.
create function guests.sign_in(user_id uuid) returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id)::text, false)
$$;

grant execute on all functions in schema guests to anon, authenticated;

create table guests.vars (name text primary key, value text);
grant all on guests.vars to anon, authenticated;

create function guests.v(var_name text) returns text
language sql stable as $$ select value from guests.vars where name = var_name $$;
grant execute on function guests.v(text) to anon, authenticated;

insert into auth.users (id) values
  ('00000000-0000-0000-0000-0000000000a2'),  -- alice
  ('00000000-0000-0000-0000-0000000000b2'),  -- bob
  ('00000000-0000-0000-0000-0000000000d2'),  -- dan
  ('00000000-0000-0000-0000-0000000000e2'),  -- erin
  ('00000000-0000-0000-0000-0000000000f2'),  -- frank
  ('00000000-0000-0000-0000-000000000092');  -- gina

\set alice '00000000-0000-0000-0000-0000000000a2'
\set bob   '00000000-0000-0000-0000-0000000000b2'
\set dan   '00000000-0000-0000-0000-0000000000d2'
\set erin  '00000000-0000-0000-0000-0000000000e2'
\set frank '00000000-0000-0000-0000-0000000000f2'
\set gina  '00000000-0000-0000-0000-000000000092'

insert into guests.vars values
  ('child',       'cccccccc-0000-4000-8000-000000000001'),
  ('entry_alice', 'cccccccc-0000-4000-8000-000000000002'),
  ('memory',      'cccccccc-0000-4000-8000-000000000003'),
  ('entry_gina',  'cccccccc-0000-4000-8000-000000000004'),
  ('entry_unsent', 'cccccccc-0000-4000-8000-000000000005'),
  ('entry_left',  'cccccccc-0000-4000-8000-000000000006'),
  ('entry_named', 'cccccccc-0000-4000-8000-000000000007');

-- How many rows of each synced table the signed-in user can read, as "family member child entry
-- memory".
create function guests.sees() returns text
language sql as $$
  select concat_ws(' ', (select count(*) from public.family),
                        (select count(*) from public.family_member),
                        (select count(*) from public.child),
                        (select count(*) from public.entry),
                        (select count(*) from public.memory))
$$;
grant execute on function guests.sees() to anon, authenticated;

-- The family and its two parents ------------------------------------------------------------

set role authenticated;

select guests.sign_in(:'alice');
insert into guests.vars
select 'family', family_id::text
  from public.create_family(guests.v('child')::uuid, 'Mia', '2026-10-01', 'Alex');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (guests.v('entry_alice')::uuid, guests.v('family')::uuid, guests.v('child')::uuid,
        'bottle', '2026-12-01 08:00+02', 'Europe/Nicosia', '{"amount_ml": 120}', :'alice');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values (guests.v('memory')::uuid, guests.v('family')::uuid, guests.v('child')::uuid,
        'First smile', '2026-11-20', :'alice');

select guests.fails_with(
  format('select public.create_invitation(%L, %L)', guests.v('family'), 'owner'),
  'P0001', 'a code can only make a parent or a guest');

-- A phone that does not know about guests sends no role and no relationship.
insert into guests.vars values ('code_bob', public.create_invitation(guests.v('family')::uuid));
select guests.check(
  public.invitation_for(guests.v('family')::uuid) = 'parent',
  'an invitation made for a parent says so');
select guests.sign_in(:'bob');
select guests.check(
  (select family_id = guests.v('family')::uuid and refusal is null
     from public.accept_invitation(guests.v('code_bob'), 'Sam')),
  'a code made without a role still lets the other parent join');
select guests.check(
  (select role = 'parent' and relationship is null from public.family_member
    where user_id = :'bob'),
  'a code made without a role makes a parent, with no relationship');

-- Two parents at most -----------------------------------------------------------------------

select guests.sign_in(:'alice');
select guests.fails_with(
  format('select public.create_invitation(%L, %L)', guests.v('family'), 'parent'),
  'P0001', 'a family with two parents cannot invite a third');
select guests.fails_with(
  format('select public.create_invitation(%L)', guests.v('family')),
  'P0001', 'a code without a role is a parent code, so it is refused as well');

-- A parent code made before the limit existed, still unused, must not add a third parent.
reset role;
insert into public.invitation (family_id, code_hash, created_by, expires_at)
values (guests.v('family')::uuid, encode(extensions.digest('OLDPARENT2', 'sha256'), 'hex'),
        :'alice', now() + interval '1 hour');
set role authenticated;
select guests.sign_in(:'erin');
select guests.check(
  (select family_id is null and refusal = 'invitation is not valid'
     from public.accept_invitation('OLDPARENT2', 'Eve')),
  'an older parent code does not add a third parent');
select guests.check(guests.sees() = '0 0 0 0 0', 'the refused third parent sees nothing');

select guests.sign_in(:'bob');
select guests.fails_with(
  format('select public.create_invitation(%L, %L)', guests.v('family'), 'guest'),
  'P0001', 'only the owner can invite a guest');

-- A guest joins -----------------------------------------------------------------------------

select guests.sign_in(:'alice');
insert into guests.vars
values ('code_gina', public.create_invitation(guests.v('family')::uuid, 'guest'));

select guests.sign_in(:'gina');
select guests.check(
  (select family_id is null and refusal = 'relationship needed'
     from public.accept_invitation(guests.v('code_gina'), 'Maria')),
  'a guest code sent without a relationship is answered, and joins nobody');
select guests.fails_with(
  format('select * from public.accept_invitation(%L, %L, %L)', guests.v('code_gina'), 'Maria', 'nanny'),
  'P0001', 'a relationship outside the list is refused');
select guests.check(guests.sees() = '0 0 0 0 0', 'someone who has not joined yet sees nothing');
select guests.check(
  (select family_id = guests.v('family')::uuid and refusal is null
     from public.accept_invitation(guests.v('code_gina'), 'Maria', 'grandmother')),
  'the guest code still works after being sent without a relationship');

reset role;
select guests.check(
  (select count(*) = 0 from public.invitation_attempt where user_id = :'gina'),
  'asking for the relationship does not count as a wrong attempt');
select guests.check(
  (select role = 'guest' and relationship = 'grandmother' and display_name = 'Maria'
          and status = 'active'
     from public.family_member where user_id = :'gina'),
  'a guest code makes a guest, never a parent, with the relationship they picked');
select guests.fails_with(
  format($$insert into public.family_member (family_id, user_id, role, display_name)
            values (%L, %L, 'guest', 'Eve')$$, guests.v('family'), :'erin'),
  '23514', 'a guest must have a relationship');
select guests.fails_with(
  format($$insert into public.family_member (family_id, user_id, role, display_name, relationship)
            values (%L, %L, 'parent', 'Eve', 'aunt')$$, guests.v('family'), :'erin'),
  '23514', 'a parent has no relationship');
set role authenticated;

-- Every relationship of the list is accepted by the table, and nothing else.
reset role;
select guests.check(
  (select bool_and(pg_get_constraintdef(c.oid) like '%' || r || '%')
     from pg_constraint c,
          unnest(array['grandfather', 'grandmother', 'day_carer', 'aunt', 'uncle', 'godfather',
                       'godmother']) r
    where c.conrelid = 'public.family_member'::regclass and c.conname = 'family_member_relationship_check'),
  'the relationship list is grandfather, grandmother, day carer, aunt, uncle, godfather, godmother');
set role authenticated;

-- What a guest sees and does ----------------------------------------------------------------

select guests.sign_in(:'gina');
select guests.check(guests.sees() = '1 1 1 1 0',
  'a guest sees the family, the baby, the log and one member; no memories');
select guests.check(
  (select user_id = :'gina' from public.family_member),
  'the one member a guest sees is themselves, so no other name reaches them');

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (guests.v('entry_gina')::uuid, guests.v('family')::uuid, guests.v('child')::uuid,
        'nappy', '2026-12-02 09:00+02', 'Europe/Nicosia', '{}', :'gina');
select guests.check(
  (select author_id = :'gina' from public.entry where id = guests.v('entry_gina')::uuid),
  'a guest logs an entry, in their own name');

update public.entry set details = '{"wet": true}' where id = guests.v('entry_gina')::uuid;
select guests.check(
  (select details = '{"wet": true}' from public.entry where id = guests.v('entry_gina')::uuid),
  'a guest changes their own entry');

-- The same change sent as an upsert of the whole row, as a phone may send it.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
select id, family_id, child_id, type, occurred_at, time_zone, '{"wet": false}', author_id
  from public.entry where id = guests.v('entry_gina')::uuid
on conflict (id) do update set details = excluded.details;
select guests.check(
  (select details = '{"wet": false}' from public.entry where id = guests.v('entry_gina')::uuid),
  'a guest changes their own entry by upsert');

select guests.changes_nothing(
  format($$update public.entry set details = '{"amount_ml": 1}' where id = %L$$,
         guests.v('entry_alice')),
  'a guest cannot change a parent''s entry');
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id)
           select id, family_id, child_id, type, occurred_at, time_zone, '{"amount_ml": 1}', author_id
             from public.entry where id = %L
           on conflict (id) do update set details = excluded.details$$, guests.v('entry_alice')),
  '42501', 'a guest cannot change a parent''s entry by upsert');
select guests.changes_nothing(
  format('delete from public.entry where id = %L', guests.v('entry_alice')),
  'a guest cannot delete a parent''s entry');

select guests.changes_nothing(
  format($$update public.child set name = 'Changed' where id = %L$$, guests.v('child')),
  'a guest cannot edit the baby''s profile');

insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values ('78787878-7878-4878-8878-787878787879', guests.v('family')::uuid, guests.v('child')::uuid,
        'cream', now(), 'Europe/Nicosia', '{"name": "Barrier cream"}', :'gina');
select guests.check(
  (select count(*) = 1 from public.entry where id = '78787878-7878-4878-8878-787878787879'),
  'a guest can log a cream');
delete from public.entry where id = '78787878-7878-4878-8878-787878787879';

select guests.changes_nothing(
  format($$update public.child set sex = 'girl' where id = %L$$, guests.v('child')),
  'a guest cannot pick the baby''s growth curves');
select guests.changes_nothing(
  format($$update public.child set due_date = '2026-12-24' where id = %L$$, guests.v('child')),
  'a guest cannot change the due date');

select guests.fails_with(
  format($$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
            values (gen_random_uuid(), %L, %L, 'x', '2026-12-01', %L)$$,
         guests.v('family'), guests.v('child'), :'gina'),
  '42501', 'a guest cannot write a memory');
select guests.changes_nothing(
  format($$update public.memory set title = 'Changed' where id = %L$$, guests.v('memory')),
  'a guest cannot change a memory');
select guests.changes_nothing(
  format('delete from public.memory where id = %L', guests.v('memory')),
  'a guest cannot delete a memory');

select guests.fails_with(
  format('select public.create_invitation(%L, %L)', guests.v('family'), 'guest'),
  'P0001', 'a guest cannot invite');
select guests.fails_with(
  format('select public.invitation_status(%L)', guests.v('family')),
  'P0001', 'a guest cannot ask whether an invitation is live');
select guests.fails_with(
  format('select public.invitation_for(%L)', guests.v('family')),
  'P0001', 'a guest cannot ask whom an invitation is for');
select guests.fails_with(
  format('select public.cancel_invitation(%L)', guests.v('family')),
  'P0001', 'a guest cannot withdraw an invitation');
select guests.fails_with(
  format('select public.remove_member(%L)', :'bob'),
  'P0001', 'a guest cannot remove a member');

select public.set_display_name('Granny Maria');
select guests.check(
  (select display_name = 'Granny Maria' from public.family_member),
  'a guest can change their own display name');

reset role;
select guests.check(
  (select details = '{"amount_ml": 120}' from public.entry where id = guests.v('entry_alice')::uuid)
  and (select name = 'Mia' from public.child where id = guests.v('child')::uuid)
  and (select title = 'First smile' from public.memory where id = guests.v('memory')::uuid),
  'after the guest''s attempts the parent''s entry, the baby and the memory are unchanged');
set role authenticated;

-- What the parents see of a guest -----------------------------------------------------------

select guests.sign_in(:'bob');
select guests.check(guests.sees() = '1 3 1 2 1', 'a parent sees every member, entry and memory');
select guests.check(
  (select role = 'guest' and relationship = 'grandmother' and display_name = 'Granny Maria'
     from public.family_member where user_id = :'gina'),
  'a parent sees the guest''s name and relationship');
update public.entry set details = '{"wet": true, "dirty": true}'
 where id = guests.v('entry_gina')::uuid;
select guests.check(
  (select details = '{"wet": true, "dirty": true}' and author_id = :'gina' and updated_by = :'bob'
     from public.entry where id = guests.v('entry_gina')::uuid),
  'a parent can change a guest''s entry, which stays the guest''s');
select guests.fails_with(
  format('select public.remove_member(%L)', :'gina'),
  'P0001', 'a parent who is not the owner cannot remove a member');

-- Removing a member -------------------------------------------------------------------------

-- gina and dan joined a day ago, so that an entry can fall between their joining and their going.
reset role;
update public.family_member set joined_at = now() - interval '1 day' where user_id = :'gina';
set role authenticated;

select guests.sign_in(:'alice');
select guests.fails_with(
  format('select public.remove_member(%L)', :'alice'),
  'P0001', 'the owner cannot be removed');
select guests.fails_with(
  format('select public.remove_member(%L)', :'erin'),
  'P0001', 'someone outside the family cannot be removed from it');
select public.remove_member(:'gina');
select guests.check(
  (select status = 'removed' and display_name = 'Granny Maria' from public.family_member
    where user_id = :'gina'),
  'the owner removes a guest; the membership is kept, marked removed');
select guests.check(
  (select author_id = :'gina' from public.entry where id = guests.v('entry_gina')::uuid),
  'a removed guest''s entries stay');
select guests.fails_with(
  format('select public.remove_member(%L)', :'gina'),
  'P0001', 'someone already removed cannot be removed again');

select guests.sign_in(:'gina');
select guests.check(guests.sees() = '0 0 0 0 0', 'C2 a removed guest sees nothing');
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy', now(),
            'Europe/Nicosia', '{}', %L)$$, guests.v('family'), guests.v('child'), :'gina'),
  '42501', 'C2 a removed guest cannot log an entry timed after they were removed');
-- What the guest's phone had not sent when they were removed still arrives: "what they logged
-- stays". An insert-or-update needs to read the row, which a former member may not, so the phone
-- sends it again as a plain insert when the first is refused.
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (%L, %L, %L, 'nappy', now() - interval '1 hour',
            'Europe/Nicosia', '{}', %L) on conflict (id) do update set details = excluded.details$$,
         guests.v('entry_unsent'), guests.v('family'), guests.v('child'), :'gina'),
  '42501', 'C2 a removed guest cannot send an insert-or-update, which would read the entry');
select guests.fails_with(
  format($$insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
            values (gen_random_uuid(), %L, %L, 'x', current_date - 1, %L)$$,
         guests.v('family'), guests.v('child'), :'gina'),
  '42501', 'C2 a removed guest still cannot write a memory');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (guests.v('entry_unsent')::uuid, guests.v('family')::uuid, guests.v('child')::uuid, 'nappy',
        now() - interval '1 hour', 'Europe/Nicosia', '{"wet": true}', :'gina');
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy',
            now() - interval '2 days', 'Europe/Nicosia', '{}', %L)$$,
         guests.v('family'), guests.v('child'), :'gina'),
  '42501', 'C2 a removed guest cannot send an entry timed before they joined');
-- Sent under another member's name, it is stored under the sender's own, as for any member.
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (guests.v('entry_named')::uuid, guests.v('family')::uuid, guests.v('child')::uuid, 'nappy',
        now() - interval '2 hours', 'Europe/Nicosia', '{}', :'alice');
select guests.check(guests.sees() = '0 0 0 0 0', 'C2 a removed guest still sees nothing after sending it');
select guests.sign_in(:'alice');
select guests.check(
  (select author_id = :'gina' and details = '{"wet": true}' from public.entry
    where id = guests.v('entry_unsent')::uuid),
  'C4 an entry a removed guest logged before they were removed still reaches the family');
select guests.check(
  (select author_id = :'gina' from public.entry where id = guests.v('entry_named')::uuid),
  'C2 a removed guest cannot send an earlier entry under another member''s name');
select guests.sign_in(:'erin');
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy',
            now() - interval '1 hour', 'Europe/Nicosia', '{}', %L)$$,
         guests.v('family'), guests.v('child'), :'erin'),
  '42501', 'C2 someone who was never in the family cannot send it an earlier entry');
select guests.sign_in(:'gina');
select guests.changes_nothing(
  format($$update public.entry set details = '{}' where id = %L$$, guests.v('entry_gina')),
  'C2 a removed guest cannot change even their own entry');

-- Coming back takes the new code's role and the relationship given with it.
select guests.sign_in(:'alice');
insert into guests.vars
values ('code_gina_again', public.create_invitation(guests.v('family')::uuid, 'guest'));
select guests.sign_in(:'gina');
select guests.check(
  (select refusal is null
     from public.accept_invitation(guests.v('code_gina_again'), 'Maria', 'godmother')),
  'a removed guest can join again with a new code');
select guests.check(
  (select role = 'guest' and relationship = 'godmother' and status = 'active'
     from public.family_member),
  'joining again takes the relationship given this time');
select guests.fails_with(
  format('select * from public.accept_invitation(%L, %L, %L)', 'WRONG123', 'Maria', 'aunt'),
  'P0001', 'a guest already in a family cannot use a code');

-- The owner can say who the guest is when inviting; the code then carries it ---------------

select guests.sign_in(:'alice');
select public.remove_member(:'gina');
select guests.fails_with(
  format('select public.create_invitation(%L, %L, %L)', guests.v('family'), 'guest', 'nanny'),
  'P0001', 'the owner cannot name a relationship outside the list');
insert into guests.vars
values ('code_gina_named', public.create_invitation(guests.v('family')::uuid, 'guest', 'grandmother'));
select guests.sign_in(:'gina');
select guests.check(
  (select family_id = guests.v('family')::uuid and refusal is null
     from public.accept_invitation(guests.v('code_gina_named'), 'Maria')),
  'a code that carries the relationship joins without asking the guest for one');
select guests.check(
  (select role = 'guest' and relationship = 'grandmother' from public.family_member),
  'the guest gets the relationship the owner picked');

select guests.sign_in(:'alice');
select public.remove_member(:'gina');
insert into guests.vars
values ('code_gina_fixed', public.create_invitation(guests.v('family')::uuid, 'guest', 'aunt'));
select guests.sign_in(:'gina');
select public.accept_invitation(guests.v('code_gina_fixed'), 'Maria', 'godmother');
select guests.check(
  (select relationship = 'aunt' from public.family_member),
  'the guest cannot change the relationship the owner picked');

reset role;
select guests.fails_with(
  format($$insert into public.invitation (family_id, code_hash, created_by, expires_at, role, relationship)
            values (%L, 'x', %L, now(), 'parent', 'aunt')$$, guests.v('family'), :'alice'),
  '23514', 'a parent invitation carries no relationship');
set role authenticated;

-- Leaving -----------------------------------------------------------------------------------

select guests.sign_in(:'alice');
insert into guests.vars
values ('code_dan', public.create_invitation(guests.v('family')::uuid, 'guest'));
select guests.fails_with('select public.leave_family()', 'P0001', 'the owner cannot leave the family');

select guests.sign_in(:'erin');
select guests.fails_with('select public.leave_family()', 'P0001',
  'someone in no family has nothing to leave');

select guests.sign_in(:'dan');
select public.accept_invitation(guests.v('code_dan'), 'Dan', 'day_carer');
select guests.check(guests.sees() = '1 1 1 4 0', 'a second guest joins: guests are not limited');
reset role;
update public.family_member set joined_at = now() - interval '1 day' where user_id = :'dan';
set role authenticated;
select public.leave_family();
select guests.check(guests.sees() = '0 0 0 0 0', 'a guest who left sees nothing');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
values (guests.v('entry_left')::uuid, guests.v('family')::uuid, guests.v('child')::uuid, 'nappy',
        now() - interval '1 hour', 'Europe/Nicosia', '{}', :'dan');
select guests.fails_with(
  format($$insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone,
            details, author_id) values (gen_random_uuid(), %L, %L, 'nappy', now(),
            'Europe/Nicosia', '{}', %L)$$, guests.v('family'), guests.v('child'), :'dan'),
  '42501', 'C2 a guest who left cannot log an entry timed after they left');

select guests.sign_in(:'bob');
select public.leave_family();
select guests.check(guests.sees() = '0 0 0 0 0', 'a parent who left sees nothing');

-- With one parent left, a parent code can be made again; a relationship sent with it is dropped.
select guests.sign_in(:'alice');
select guests.check(
  (select count(*) = 2 from public.family_member where status = 'removed'),
  'the owner sees the two members who left, marked removed');
insert into guests.vars
values ('code_frank', public.create_invitation(guests.v('family')::uuid, 'parent'));
select guests.sign_in(:'frank');
select public.accept_invitation(guests.v('code_frank'), 'Frank', 'uncle');
select guests.check(
  (select role = 'parent' and relationship is null from public.family_member
    where user_id = :'frank'),
  'a parent code makes a parent, whatever relationship is sent with it');
select guests.check(guests.sees() = '1 5 1 5 1',
  'the new parent sees everything: members who left, and the three entries their phones sent late');

-- Signed-out users --------------------------------------------------------------------------

reset role;
set role anon;
select set_config('request.jwt.claims', '', false);
select guests.fails_with(
  format('select public.remove_member(%L)', :'gina'), '42501',
  'a signed-out user cannot remove a member');
select guests.fails_with('select public.leave_family()', '42501',
  'a signed-out user cannot call leave');
select guests.fails_with(
  format('select public.create_invitation(%L, %L, %L)', guests.v('family'), 'guest', 'aunt'), '42501',
  'a signed-out user cannot make a guest code');
select guests.fails_with(
  $$select * from public.accept_invitation('WRONG123', 'x', 'aunt')$$, '42501',
  'a signed-out user cannot use a code');

reset role;

\echo 'All guest account checks passed.'
