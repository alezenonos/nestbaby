-- Tests for the note a deleted family leaves, which the nightly job needs before it clears photo files.
-- Run with supabase/tests/run.sh; any failed check stops the run.

\set ON_ERROR_STOP 1
\set QUIET 1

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

insert into public.family (id) values
  ('aaaaaaaa-0000-4000-8000-0000000000ff'), ('bbbbbbbb-0000-4000-8000-0000000000ff');
delete from public.family where id = 'aaaaaaaa-0000-4000-8000-0000000000ff';
select t.check(
  (select array_agg(id::text) = array['aaaaaaaa-0000-4000-8000-0000000000ff']
          and bool_and(deleted_at between now() - interval '1 minute' and now())
     from public.deleted_family),
  'a deleted family leaves its id and the time, and nothing else does');
select t.check(
  (select array_agg(attname::text order by attnum) = array['id', 'deleted_at'] from pg_attribute
    where attrelid = 'public.deleted_family'::regclass and attnum > 0),
  'the note holds no other detail of the family');
select t.check(
  not has_table_privilege('authenticated', 'public.deleted_family', 'select, insert, update, delete')
  and not has_table_privilege('anon', 'public.deleted_family', 'select, insert, update, delete')
  and (select relrowsecurity from pg_class where oid = 'public.deleted_family'::regclass),
  'phones cannot reach the notes');
