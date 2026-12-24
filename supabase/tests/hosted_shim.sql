-- Local stand-in for what the hosted backend provides before any migration runs:
-- the client and server roles, the auth schema with auth.uid() and auth.users, and pgcrypto in the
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
  if not exists (select from pg_roles where rolname = 'service_role') then
    create role service_role nologin bypassrls;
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

-- The vault, with the hosted function's and view's names. Nothing is encrypted here: the tests
-- check who can reach a key, not the hosted encryption.
create schema if not exists vault;
create table if not exists vault.secrets (
  id     uuid primary key default gen_random_uuid(),
  name   text unique,
  secret text not null
);
create or replace view vault.decrypted_secrets as
  select id, name, secret, secret as decrypted_secret from vault.secrets;
create or replace function vault.create_secret(new_secret text, new_name text default null,
  new_description text default '', new_key_id uuid default null) returns uuid
language sql
as $$ insert into vault.secrets (name, secret) values (new_name, new_secret) returning id $$;

-- File storage: the columns the access rules use, with the client role's hosted grants.
create schema if not exists storage;
create table if not exists storage.buckets (
  id                 text primary key,
  name               text not null,
  public             boolean default false,
  file_size_limit    bigint,
  allowed_mime_types text[]
);
create table if not exists storage.objects (
  id        uuid primary key default gen_random_uuid(),
  bucket_id text references storage.buckets (id),
  name      text,
  metadata  jsonb,
  unique (bucket_id, name)
);
alter table storage.objects enable row level security;
grant usage on schema storage to anon, authenticated;
grant select, insert, update, delete on storage.objects to anon, authenticated;

-- The hourly schedule and the outgoing requests, with the hosted functions' names: they only note what they
-- were asked, so the tests can read it.
create schema if not exists cron;
create table if not exists cron.job (jobname text primary key, schedule text, command text);
create or replace function cron.schedule(job_name text, schedule text, command text) returns bigint
language sql
as $$ insert into cron.job values (job_name, schedule, command) returning 1::bigint $$;
create schema if not exists net;
create table if not exists net.http_request_queue (url text, headers jsonb);
create or replace function net.http_post(url text, body jsonb default '{}', params jsonb default '{}',
  headers jsonb default '{}', timeout_milliseconds int default 5000) returns bigint
language sql
as $$ insert into net.http_request_queue values (url, headers) returning 1::bigint $$;
