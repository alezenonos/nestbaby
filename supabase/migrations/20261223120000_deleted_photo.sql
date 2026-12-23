-- Remembers which photos were deleted, however that happened: on its own, with its memory, its family
-- or an account. Holds a random id and the time, nothing else.
--
-- The nightly job clears a photo's files only with such a note, so a database that lost its rows never
-- leads to a delete. deleted_record cannot serve: its notes go when the family goes.
create table public.deleted_photo (
  id         uuid primary key,
  deleted_at timestamptz not null default now()
);

-- Server only: not synced, and no client access.
alter table public.deleted_photo enable row level security;
revoke all on public.deleted_photo from anon, authenticated;

create function public.note_deleted_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  -- A photo can be deleted twice only when a restore brought it back in between.
  insert into public.deleted_photo (id) values (old.id)
    on conflict (id) do update set deleted_at = now();
  return null;
end
$$;

revoke all on function public.note_deleted_photo() from public, anon, authenticated;

create trigger photo_note_deleted
  after delete on public.photo
  for each row execute function public.note_deleted_photo();
