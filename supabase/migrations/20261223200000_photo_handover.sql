-- Photos only pass through the server: a file goes as soon as every active parent's phone has the photo. The
-- photo's record stays, and says so.

-- When every parent had it. Synced like the rest of the record, so phones stop asking for the files.
alter table public.photo add column delivered_at timestamptz;

-- Which parent has which photo in full. Server only: not synced, and no client access.
create table public.photo_receipt (
  photo_id uuid not null references public.photo (id) on delete cascade,
  user_id  uuid not null references auth.users (id) on delete cascade,
  received_at timestamptz not null default now(),
  primary key (photo_id, user_id)
);

create index photo_receipt_user on public.photo_receipt (user_id);

alter table public.photo_receipt enable row level security;
revoke all on public.photo_receipt from anon, authenticated;

-- A parent's phone says which photos it has in full, those it added included. Photos of other families are
-- passed over in silence.
create function public.photo_received(photo_ids uuid[]) returns void
language sql security definer
set search_path = ''
as $$
  insert into public.photo_receipt (photo_id, user_id)
    select p.id, auth.uid() from public.photo p
     where p.id = any (photo_ids) and p.delivered_at is null and public.is_family_parent(p.family_id)
    on conflict do nothing
$$;

revoke all on function public.photo_received(uuid[]) from public, anon;
grant execute on function public.photo_received(uuid[]) to authenticated;

-- Since when every active parent of [family] has [photo]; null while one of them does not.
create function public.photo_with_all_since(photo uuid, family uuid) returns timestamptz
language sql stable
set search_path = ''
as $$
  select max(r.received_at) from public.photo_receipt r
   where r.photo_id = photo
     and not exists (
       select 1 from public.family_member m
        where m.family_id = family and m.status = 'active' and m.role <> 'guest'
          and not exists (select 1 from public.photo_receipt o where o.photo_id = photo and o.user_id = m.user_id))
$$;

revoke all on function public.photo_with_all_since(uuid, uuid) from public, anon, authenticated;

-- The names of the files to delete, at most 1,000 at a time: of photos that every active parent has, and of
-- deleted photos. Asked for by the clean-up function with the token in the vault. A name is given again until
-- its file is gone. A file with neither a record nor a note of a delete stays: the database may have lost rows.
create function public.photo_files_to_clear(token text) returns setof text
language plpgsql security definer
set search_path = ''
as $$
begin
  if not exists (select 1 from vault.decrypted_secrets s
                  where s.name = 'photo_cleanup_token' and s.decrypted_secret = token) then
    raise exception 'wrong token' using errcode = 'P0001';
  end if;
  update public.photo p set delivered_at = now()
   where p.delivered_at is null and public.photo_with_all_since(p.id, p.family_id) is not null;
  return query
    select o.name from storage.objects o
     where o.bucket_id = 'photos'
       and o.name ~ '^[0-9a-f-]{36}/[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/(small|full)$'
       and (exists (select 1 from public.photo p
                     where p.id::text = split_part(o.name, '/', 2) and p.delivered_at is not null)
         or (exists (select 1 from public.deleted_photo d where d.id::text = split_part(o.name, '/', 2))
             and not exists (select 1 from public.photo p where p.id::text = split_part(o.name, '/', 2))))
     limit 1000;
end
$$;

revoke all on function public.photo_files_to_clear(text) from public, anon, authenticated;
grant execute on function public.photo_files_to_clear(text) to service_role;

-- As before, and a new photo is never handed over yet, whatever the phone sends.
create or replace function public.prepare_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  if exists (select 1 from public.deleted_record d where d.id in (new.id, new.memory_id)) then
    return null;
  end if;
  new.author_id := coalesce(auth.uid(), new.author_id);
  new.created_at := now();
  new.delivered_at := null;
  return new;
end
$$;

-- As before, but not once the photo was handed over: a late upload would bring its file back.
create or replace function public.is_visible_photo_file(file_name text) returns boolean
language sql stable
set search_path = ''
as $$
  select exists (
    select 1 from public.photo p
     where p.id = case
             when split_part(file_name, '/', 2) ~ '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
             then split_part(file_name, '/', 2)::uuid
           end
       and p.delivered_at is null
       and file_name in (p.family_id || '/' || p.id || '/small', p.family_id || '/' || p.id || '/full'))
$$;

-- The hourly start ----------------------------------------------------------------------------

-- The hosted database has both extensions; the tests' plain one has stand-ins for them.
do $$
begin
  if exists (select 1 from pg_available_extensions where name = 'pg_cron') then
    create extension if not exists pg_cron with schema pg_catalog;
  end if;
  if exists (select 1 from pg_available_extensions where name = 'pg_net') then
    create extension if not exists pg_net with schema extensions;
  end if;
  -- What the clean-up function is called with, so that nobody else can start it. Never leaves the server.
  if not exists (select 1 from vault.secrets where name = 'photo_cleanup_token') then
    perform vault.create_secret(encode(extensions.gen_random_bytes(32), 'hex'), 'photo_cleanup_token');
  end if;
end
$$;

-- Calls the clean-up function (supabase/functions/clear-photos). Its address is in the vault too, as
-- photo_cleanup_url, because it differs per project.
create function public.start_photo_cleanup() returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  address text := (select decrypted_secret from vault.decrypted_secrets where name = 'photo_cleanup_url');
begin
  if address is null then
    raise exception 'photo_cleanup_url is not in the vault' using errcode = 'P0001';
  end if;
  perform net.http_post(
    url := address,
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-cleanup-token',
      (select decrypted_secret from vault.decrypted_secrets where name = 'photo_cleanup_token')),
    timeout_milliseconds := 60000);
end
$$;

revoke all on function public.start_photo_cleanup() from public, anon, authenticated;

select cron.schedule('clear-photos', '7 * * * *', 'select public.start_photo_cleanup()');
