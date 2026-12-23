-- Local stand-in for what the hosted backend provides before any migration runs:
-- the client roles, the auth schema with auth.uid() and auth.users, and pgcrypto in the
-- extensions schema. Only for running the tests on a plain Postgres; never applied to the
-- hosted project, which has the real ones.

do $$
begin
  if not exists (select from pg_roles where rolname = 'anon') then
    create role anon nologin;
  end if;
  if not exists (select from pg_roles where rolname = 'authenticated') then
    create role authenticated nologin;
  end if;
end
$$;

create schema if not exists extensions;
create extension if not exists pgcrypto with schema extensions;
grant usage on schema extensions to anon, authenticated;

create schema if not exists auth;
grant usage on schema auth to anon, authenticated;

create table if not exists auth.users (
  id uuid primary key
);

-- Same contract as the hosted function: the signed-in user's id from the request's token
-- claims, or null when signed out.
create or replace function auth.uid() returns uuid
language sql stable
as $$
  select nullif(
    coalesce(
      current_setting('request.jwt.claim.sub', true),
      nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'sub'
    ),
    ''
  )::uuid
$$;

-- Same contract as the hosted function: every claim of the request's token, or null when signed out.
create or replace function auth.jwt() returns jsonb
language sql stable
as $$
  select nullif(current_setting('request.jwt.claims', true), '')::jsonb
$$;

-- The hosted project grants the client roles access to new tables in public by default;
-- reproduce that so the tests prove row-level security, not missing grants, keeps data out.
grant usage on schema public to anon, authenticated;
alter default privileges in schema public grant all on tables to anon, authenticated;
alter default privileges in schema public grant all on functions to anon, authenticated;
