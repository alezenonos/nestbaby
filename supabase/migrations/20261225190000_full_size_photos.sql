-- Room for photos at the size the camera took them, so that memories print sharp at a print studio: a file may be
-- 10 MB (was 3 MB), and a family may have 200 MB on the server at once (was 50 MB). Files still leave as the other
-- parent's phone gets them.

update storage.buckets set file_size_limit = 10 * 1024 * 1024 where id = 'photos';

-- Whether the family whose folder [file_name] is in has less than 200 MB on the server.
create or replace function public.has_photo_room(file_name text) returns boolean
language sql stable security definer
set search_path = ''
as $$
  select coalesce(sum((o.metadata ->> 'size')::bigint), 0) < 200 * 1024 * 1024
    from storage.objects o
   where o.bucket_id = 'photos' and starts_with(o.name, split_part(file_name, '/', 1) || '/')
$$;
