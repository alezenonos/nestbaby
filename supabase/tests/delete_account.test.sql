-- Tests for deleting an account: what goes and what stays in each kind of family, who may ask, and
-- that a phone with old news about the family cannot delete more, or less, than it said. Expected
-- results come from docs/superpowers/specs/2026-12-22-delete-account-design.md. Run with
-- supabase/tests/run.sh; any failed check stops the run.
--
-- alice (owner), bob (parent) and gina (guest) share a family. dora is alone in hers with a guest,
-- hugo. erin has an account but no family.

\set ON_ERROR_STOP 1
\set QUIET 1
set client_min_messages = notice;

-- Helpers -----------------------------------------------------------------------------------

create schema gone;
grant usage on schema gone to anon, authenticated;

create function gone.check(ok boolean, what text) returns void
language plpgsql as $$
begin
  if ok is distinct from true then
    raise exception 'FAILED: %', what;
  end if;
  raise notice 'ok: %', what;
end
$$;

-- Runs a statement as the current role and passes only if it fails with the given message or SQLSTATE.
create function gone.fails_with(statement text, expected text, what text) returns void
language plpgsql as $$
begin
  begin
    execute statement;
  exception when others then
    if expected in (sqlstate, sqlerrm) then
      raise notice 'ok: %', what;
      return;
    end if;
    raise exception 'FAILED: % (got % %, expected %)', what, sqlstate, sqlerrm, expected;
  end;
  raise exception 'FAILED: % (statement succeeded)', what;
end
$$;

-- Signs in as the given user, who typed their password, or signed in another way, this long ago.
create function gone.sign_in(user_id uuid, ago interval default '0', how text default 'password') returns void
language sql as $$
  select set_config('request.jwt.claims', json_build_object('sub', user_id, 'amr', json_build_array(
    json_build_object('method', how, 'timestamp', extract(epoch from now() - ago)::bigint)
  ))::text, false)
$$;

grant execute on all functions in schema gone to anon, authenticated;

create table gone.vars (name text primary key, value text);
grant all on gone.vars to anon, authenticated;

create function gone.v(var_name text) returns uuid
language sql stable as $$ select value::uuid from gone.vars where name = var_name $$;
create function gone.code(var_name text) returns text
language sql stable as $$ select value from gone.vars where name = var_name $$;
grant execute on function gone.v(text), gone.code(text) to anon, authenticated;

\set alice '00000000-0000-0000-0000-0000000000a5'
\set bob   '00000000-0000-0000-0000-0000000000b5'
\set gina  '00000000-0000-0000-0000-000000000095'
\set dora  '00000000-0000-0000-0000-0000000000d5'
\set hugo  '00000000-0000-0000-0000-000000000085'
\set erin  '00000000-0000-0000-0000-0000000000e5'

insert into auth.users (id) values (:'alice'), (:'bob'), (:'gina'), (:'dora'), (:'hugo'), (:'erin');

insert into gone.vars values
  ('child', 'aaaaaaaa-0000-4000-8000-000000000001'),
  ('entry_a', 'aaaaaaaa-0000-4000-8000-000000000002'),
  ('entry_b', 'aaaaaaaa-0000-4000-8000-000000000003'),
  ('entry_g', 'aaaaaaaa-0000-4000-8000-000000000004'),
  ('memory_a', 'aaaaaaaa-0000-4000-8000-000000000005'),
  ('late', 'aaaaaaaa-0000-4000-8000-000000000006'),
  ('child_d', 'dddddddd-0000-4000-8000-000000000001'),
  ('entry_d', 'dddddddd-0000-4000-8000-000000000002'),
  ('entry_x', 'dddddddd-0000-4000-8000-000000000003'),
  ('memory_d', 'dddddddd-0000-4000-8000-000000000004'),
  ('import_d', 'dddddddd-0000-4000-8000-000000000005');

create function gone.log_nappy(entry text, family text, child text, author uuid) returns void
language sql as $$
  insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id)
  values (gone.v(entry), gone.v(family), gone.v(child), 'nappy', now(), 'Europe/Nicosia', author)
$$;
grant execute on function gone.log_nappy(text, text, text, uuid) to authenticated;

-- Two families in use -----------------------------------------------------------------------

set role authenticated;

select gone.sign_in(:'alice');
insert into gone.vars select 'family', family_id::text
  from public.create_family(gone.v('child'), 'Mia', '2026-10-01', 'Alex');
insert into gone.vars values ('code_bob', public.create_invitation(gone.v('family')));
select gone.sign_in(:'bob');
select public.accept_invitation(gone.code('code_bob'), 'Sam');
select gone.sign_in(:'alice');
insert into gone.vars
values ('code_gina', public.create_invitation(gone.v('family'), 'guest', 'grandmother'));
select gone.sign_in(:'gina');
select public.accept_invitation(gone.code('code_gina'), 'Maria');
select gone.log_nappy('entry_g', 'family', 'child', :'gina');
select gone.sign_in(:'bob');
select gone.log_nappy('entry_b', 'family', 'child', :'bob');
select gone.sign_in(:'alice');
select gone.log_nappy('entry_a', 'family', 'child', :'alice');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
values (gone.v('memory_a'), gone.v('family'), gone.v('child'), 'First smile', '2026-11-20', :'alice');
insert into gone.vars values ('code_open', public.create_invitation(gone.v('family'), 'guest', 'aunt'));

select gone.sign_in(:'dora');
insert into gone.vars select 'family_d', family_id::text
  from public.create_family(gone.v('child_d'), 'Leo', '2026-10-02', 'Dora');
insert into gone.vars
values ('code_hugo', public.create_invitation(gone.v('family_d'), 'guest', 'grandfather'));
select gone.sign_in(:'hugo');
select public.accept_invitation(gone.code('code_hugo'), 'Hugo');
select gone.sign_in(:'dora');
select gone.log_nappy('entry_d', 'family_d', 'child_d', :'dora');
insert into public.import_batch (id, family_id, created_by)
values (gone.v('import_d'), gone.v('family_d'), :'dora');
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, author_id, import_id)
values (gone.v('entry_x'), gone.v('family_d'), gone.v('child_d'), 'nappy', now(), 'Europe/Nicosia',
        :'dora', gone.v('import_d'));
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id, import_id)
values (gone.v('memory_d'), gone.v('family_d'), gone.v('child_d'), 'First tooth', '2026-11-20', :'dora',
        gone.v('import_d'));

-- When it is refused ------------------------------------------------------------------------

select gone.sign_in(:'erin', '6 minutes');
select gone.fails_with('select public.delete_account(false)', 'sign in again',
  'a password typed more than 5 minutes ago is not enough');
select set_config('request.jwt.claims', json_build_object('sub', :'erin')::text, false);
select gone.fails_with('select public.delete_account(false)', 'sign in again',
  'a session that does not say when the password was typed is not enough');
select set_config('request.jwt.claims', json_build_object('sub', :'erin', 'amr', json_build_array(
  json_build_object('method', 'otp', 'timestamp', extract(epoch from now())::bigint)))::text, false);
select gone.fails_with('select public.delete_account(false)', 'sign in again',
  'signing in with an emailed code is not enough');
select gone.sign_in(:'erin', '6 minutes', 'oauth');
select gone.fails_with('select public.delete_account(false)', 'sign in again',
  'a Google sign-in more than 5 minutes ago is not enough');
select gone.sign_in(:'dora');
select gone.fails_with('select public.delete_account(false)', 'the family has changed',
  'C4 an only parent told that the log stays does not lose it');
select gone.fails_with('select public.delete_account(null)', 'the family has changed',
  'C4 an only parent told nothing does not lose the log');
select gone.sign_in(:'alice');
select gone.fails_with('select public.delete_account(true)', 'the family has changed',
  'an owner told that the log goes is refused while another parent keeps it');
select gone.fails_with(format('select public.remove_account(%L, false)', :'bob'), '42501',
  'C2 nobody signed in can delete someone else''s account');

reset role;
select gone.check((select count(*) = 6 from auth.users) and (select count(*) = 2 from public.family)
  and (select count(*) = 5 from public.entry) and (select count(*) = 2 from public.memory),
  'C4 after the refusals everything is there');

-- An owner is never taken out while others are in it, whatever asks.
select gone.fails_with(
  format('update public.family_member set status = ''removed'' where user_id = %L', :'alice'),
  'the owner cannot leave the family', 'a family is not left without its owner');

-- A guest deletes their account -------------------------------------------------------------

set role authenticated;
select gone.sign_in(:'gina', '4 minutes');
select public.delete_account(false);
reset role;
select gone.check((select count(*) = 0 from auth.users where id = :'gina')
  and (select count(*) = 0 from public.family_member where user_id = :'gina'),
  'a guest''s account and name go');
select gone.check((select count(*) = 1 from public.entry where id = gone.v('entry_g')),
  'C4 what the guest logged stays');
select gone.check((select count(*) = 1 from public.family_member
                    where user_id = :'alice' and role = 'owner' and status = 'active'),
  'the owner stays the owner');

-- Their phone's session can outlive the account for a while: it reaches nothing.
set role authenticated;
select gone.check((select count(*) = 0 from public.entry) and (select count(*) = 0 from public.family),
  'C2 a deleted account reads nothing');
select gone.fails_with(
  format('select gone.log_nappy(''late'', ''family'', ''child'', %L)', :'gina'), '42501',
  'C2 a deleted account logs nothing');
select gone.fails_with('select public.delete_account(false)', 'no such account',
  'an account is deleted once');

-- The owner deletes their account while another parent remains ------------------------------

select gone.sign_in(:'alice');
select public.delete_account(false);
reset role;
select gone.check((select count(*) = 0 from auth.users where id = :'alice')
  and (select count(*) = 0 from public.family_member where user_id = :'alice'),
  'the owner''s account and name go');
select gone.check((select count(*) = 3 from public.entry where family_id = gone.v('family'))
  and (select count(*) = 1 from public.memory where family_id = gone.v('family'))
  and (select count(*) = 1 from public.child where family_id = gone.v('family')),
  'C4 the log, the memories and the baby stay');

set role authenticated;
select gone.sign_in(:'erin');
select gone.check((select refusal = 'invitation is not valid'
                     from public.accept_invitation(gone.code('code_open'), 'Eve', 'aunt')),
  'C2 an invite code the old owner made stops working');
select gone.sign_in(:'bob');
select gone.check((select role = 'owner' from public.family_member where user_id = :'bob'),
  'the other parent is the owner');
select gone.check((select count(*) = 3 from public.entry) and (select count(*) = 1 from public.memory),
  'and still sees the whole log');
select gone.check(public.create_invitation(gone.v('family')) is not null,
  'and can invite a second parent');

-- The only parent deletes their account -----------------------------------------------------

select gone.sign_in(:'dora');
select public.delete_account(true);
reset role;
select gone.check((select count(*) = 0 from auth.users where id = :'dora')
  and (select count(*) = 0 from public.family where id = gone.v('family_d'))
  and (select count(*) = 0 from public.family_member where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.child where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.entry where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.memory where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.import_batch where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.invitation where family_id = gone.v('family_d'))
  and (select count(*) = 0 from public.deleted_record where family_id = gone.v('family_d')),
  'nothing of an only parent''s family is left');
select gone.check((select count(*) = 1 from auth.users where id = :'hugo'),
  'their guest keeps their own account');
select gone.check((select count(*) = 3 from public.entry), 'C2 the other family is untouched');

-- Without a family, and by hand for a request that came by email ----------------------------

set role authenticated;
select gone.sign_in(:'erin', '4 minutes', 'oauth');
select public.delete_account(false);
reset role;
select gone.check((select count(*) = 0 from auth.users where id = :'erin')
  and (select count(*) = 0 from public.invitation_attempt where user_id = :'erin'),
  'someone in no family can delete their account, having just signed in with Google again');

select set_config('request.jwt.claims', '', false);
select gone.fails_with(format('select public.remove_account(%L, false)', :'bob'),
  'the family has changed', 'C4 by hand, a log is not deleted by surprise');
select public.remove_account(:'bob', true);
select gone.check((select count(*) = 0 from public.family) and (select count(*) = 1 from auth.users),
  'by hand, an only parent''s account and family go');

set role anon;
select gone.fails_with('select public.delete_account(false)', '42501',
  'a signed-out user cannot call delete');
reset role;

\echo 'All delete account checks passed.'
