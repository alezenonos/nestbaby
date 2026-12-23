-- Remembers which families were deleted: a random id and the time, nothing else.
--
-- The nightly job clears the files of deleted photos. A photo or a memory that is deleted leaves a
-- note in deleted_record, but a deleted family takes those notes with it. Without a note of its own,
-- a deleted family looks the same as a database that lost its rows, and then no file may be cleared.
create table public.deleted_family (
  id         uuid primary key,
  deleted_at timestamptz not null default now()
);

-- Server only: not synced, and no client access.
alter table public.deleted_family enable row level security;
revoke all on public.deleted_family from anon, authenticated;

create function public.remember_deleted_family() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  insert into public.deleted_family (id) values (old.id)
    on conflict (id) do update set deleted_at = now();
  return null;
end
$$;

revoke all on function public.remember_deleted_family() from public, anon, authenticated;

create trigger family_remember_deleted
  after delete on public.family
  for each row execute function public.remember_deleted_family();
