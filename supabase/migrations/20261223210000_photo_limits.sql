-- Limits on photos: at most three on a memory, and 50 MB of a family's files on the server at once. A file over
-- the limit waits on its phone and is tried again: files leave as the other parent's phone gets them.

-- As before, and a memory takes three photos. The phone that sent one too many hears of it.
create or replace function public.prepare_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  if exists (select 1 from public.deleted_record d where d.id in (new.id, new.memory_id)) then
    return null;
  end if;
  -- One at a time per memory: two parents adding at once would both see room for one more.
  perform pg_advisory_xact_lock(hashtextextended(new.memory_id::text, 0));
  if (select count(*) from public.photo p where p.memory_id = new.memory_id and p.id <> new.id) >= 3 then
    raise exception 'the memory has three photos' using errcode = '23514';
  end if;
  new.author_id := coalesce(auth.uid(), new.author_id);
  new.created_at := now();
  new.delivered_at := null;
  return new;
end
$$;

-- Whether the family whose folder [file_name] is in has less than 50 MB on the server.
create function public.has_photo_room(file_name text) returns boolean
language sql stable security definer
set search_path = ''
as $$
  select coalesce(sum((o.metadata ->> 'size')::bigint), 0) < 50 * 1024 * 1024
    from storage.objects o
   where o.bucket_id = 'photos' and starts_with(o.name, split_part(file_name, '/', 1) || '/')
$$;

revoke all on function public.has_photo_room(text) from public, anon;
grant execute on function public.has_photo_room(text) to authenticated;

alter policy "parents store their family's photo files" on storage.objects
  with check (bucket_id = 'photos' and public.is_visible_photo_file(name) and public.has_photo_room(name));
