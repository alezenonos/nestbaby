-- Photos on memories: which photos a memory has, the keys that unlock them, and who may store and
-- read the files.
--
-- A phone encrypts every photo with a key of its own before upload, and encrypts that key with the
-- family's key (`locked_key`). The family's key is kept in the vault, encrypted at rest and apart
-- from the files, and is given only to the family's active parents.

-- The families' keys. The secret itself is in the vault under the name 'photo_key:<id>'.
create table public.photo_key (
  id         uuid primary key default gen_random_uuid(),
  family_id  uuid not null references public.family (id) on delete cascade,
  created_at timestamptz not null default now(),
  -- Set when a parent is removed or leaves: the key still opens older photos, new ones get a new key.
  retired_at timestamptz,
  unique (id, family_id)
);

create unique index photo_key_one_in_use on public.photo_key (family_id) where retired_at is null;

-- Reached only through photo_keys(); not synced.
alter table public.photo_key enable row level security;
revoke all on public.photo_key from anon, authenticated;

alter table public.memory add constraint memory_id_family unique (id, family_id);

create table public.photo (
  id          uuid primary key,
  family_id   uuid not null references public.family (id) on delete cascade,
  memory_id   uuid not null,
  key_id      uuid not null,
  locked_key  text not null check (length(locked_key) between 1 and 500),
  -- The file name the photo had in another app, so the same photo is not added twice.
  source_name text check (length(source_name) between 1 and 300),
  author_id   uuid not null,
  created_at  timestamptz not null default now(),
  foreign key (memory_id, family_id) references public.memory (id, family_id) on delete cascade,
  foreign key (key_id, family_id) references public.photo_key (id, family_id)
);

create index photo_family on public.photo (family_id);
create index photo_memory on public.photo (memory_id);

-- Keys ----------------------------------------------------------------------------------------

-- The family's keys, for an active parent only. Makes the first key, or the next one after a key
-- was retired. The family row is locked so two phones asking at once get the same key, and before the
-- membership is checked, so a parent being removed at that moment does not get the next key.
create function public.photo_keys(target_family uuid)
returns table (key_id uuid, secret text, in_use boolean)
language plpgsql security definer
set search_path = ''
as $$
declare
  new_key uuid;
begin
  perform 1 from public.family f where f.id = target_family for no key update;
  if not public.is_family_parent(target_family) then
    raise exception 'only a parent can open the photos' using errcode = 'P0001';
  end if;
  -- After a restore a key's row can be back without its secret; it cannot lock new photos.
  update public.photo_key k set retired_at = now()
   where k.family_id = target_family and k.retired_at is null
     and not exists (select 1 from vault.secrets s where s.name = 'photo_key:' || k.id);
  if not exists (select 1 from public.photo_key k
                  where k.family_id = target_family and k.retired_at is null) then
    insert into public.photo_key (family_id) values (target_family) returning id into new_key;
    perform vault.create_secret(
      encode(extensions.gen_random_bytes(32), 'base64'), 'photo_key:' || new_key);
  end if;
  return query
    select k.id, s.decrypted_secret, k.retired_at is null
      from public.photo_key k
      join vault.decrypted_secrets s on s.name = 'photo_key:' || k.id
     where k.family_id = target_family;
end
$$;

revoke all on function public.photo_keys(uuid) from public, anon;
grant execute on function public.photo_keys(uuid) to authenticated;

-- A parent who is removed or leaves has seen the key, so the next photo gets a new one. The family
-- row is locked first, so a key their phone is making at that moment is retired too.
create function public.retire_photo_key() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  perform 1 from public.family f where f.id = old.family_id for no key update;
  update public.photo_key k set retired_at = now()
   where k.family_id = old.family_id and k.retired_at is null;
  return null;
end
$$;

create trigger family_member_retire_photo_key
  after update of status on public.family_member
  for each row
  when (old.status = 'active' and new.status <> 'active' and old.role <> 'guest')
  execute function public.retire_photo_key();

create trigger family_member_deleted_retire_photo_key
  after delete on public.family_member
  for each row
  when (old.status = 'active' and old.role <> 'guest')
  execute function public.retire_photo_key();

-- A key that is deleted, with its family, leaves the vault too.
create function public.forget_photo_key() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  delete from vault.secrets s where s.name = 'photo_key:' || old.id;
  return null;
end
$$;

create trigger photo_key_forget
  after delete on public.photo_key
  for each row execute function public.forget_photo_key();

-- Photo records -------------------------------------------------------------------------------

-- Deletes win: a photo added on one phone while the other deleted it or its memory is dropped
-- without an error. The server sets the author and the time.
create function public.prepare_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  if exists (select 1 from public.deleted_record d where d.id in (new.id, new.memory_id)) then
    return null;
  end if;
  new.author_id := coalesce(auth.uid(), new.author_id);
  new.created_at := now();
  return new;
end
$$;

create trigger photo_prepare
  before insert on public.photo
  for each row execute function public.prepare_photo();

create trigger photo_remember_delete
  after delete on public.photo
  for each row execute function public.remember_delete();

revoke all on function public.retire_photo_key() from public, anon, authenticated;
revoke all on function public.forget_photo_key() from public, anon, authenticated;
revoke all on function public.prepare_photo() from public, anon, authenticated;

-- Parents only, like memories. A photo is added or removed, never changed.
alter table public.photo enable row level security;
revoke all on public.photo from anon, authenticated;
grant select, insert, delete on public.photo to authenticated;

create policy "parents read photos" on public.photo
  for select to authenticated
  using ((select public.is_family_parent(family_id)));

create policy "parents add photos as themselves" on public.photo
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

create policy "parents remove photos" on public.photo
  for delete to authenticated
  using ((select public.is_family_parent(family_id)));

grant select on public.photo to powersync_role;
alter publication powersync add table public.photo;

-- Files ---------------------------------------------------------------------------------------

-- Two files per photo, '<family id>/<photo id>/small' and '<family id>/<photo id>/full'. The
-- bucket is private and takes encrypted files of at most 3 MB.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
  values ('photos', 'photos', false, 3145728, array['application/octet-stream']);

-- True if this is the name of a file of a photo the signed-in user can see. The lookup runs as that
-- user, so the photo table's own rules decide: other families, guests and removed parents find no
-- record. It goes by the photo's id, so the cost does not grow with the number of photos.
create function public.is_visible_photo_file(file_name text) returns boolean
language sql stable
set search_path = ''
as $$
  select exists (
    select 1 from public.photo p
     where p.id = case
             when split_part(file_name, '/', 2) ~ '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
             then split_part(file_name, '/', 2)::uuid
           end
       and file_name in (p.family_id || '/' || p.id || '/small', p.family_id || '/' || p.id || '/full'))
$$;

revoke all on function public.is_visible_photo_file(text) from public, anon;
grant execute on function public.is_visible_photo_file(text) to authenticated;

-- A file can be stored and read only while its photo's record exists. Clients cannot replace or
-- delete a file; the nightly job removes files whose record is gone.
create policy "parents read their family's photo files" on storage.objects
  for select to authenticated
  using (bucket_id = 'photos' and public.is_visible_photo_file(name));

create policy "parents store their family's photo files" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'photos' and public.is_visible_photo_file(name));
