-- Bringing in history from another app: one record per import, so an import can be undone and
-- brought back without touching anything else.
--
-- Imported entries and memories are ordinary rows that point at their import. Undoing marks the
-- import as undone; the phones then leave its rows out. Nothing is deleted, because a deleted
-- row never comes back (deletes win) and the same file could not be imported again.

create table public.import_batch (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  created_by uuid not null,
  created_at timestamptz not null default now(),
  undone_at  timestamptz,
  -- Lets a row reference (import, family) together, so it can only belong to its own family's.
  unique (id, family_id)
);

create index import_batch_family on public.import_batch (family_id);

-- `import_id` is empty for what was logged in the app. A memory's `photo_names` are the names of
-- its photo files in the other app, kept so the photos can be attached later.
alter table public.entry
  add column import_id uuid,
  add constraint entry_import_fkey
    foreign key (import_id, family_id) references public.import_batch (id, family_id);

alter table public.memory
  add column import_id uuid,
  add column photo_names jsonb
    constraint memory_photo_names_check check (jsonb_typeof(photo_names) = 'array'),
  add constraint memory_import_fkey
    foreign key (import_id, family_id) references public.import_batch (id, family_id);

-- The server's clock says when an import was made, whatever the phone sends.
create function public.set_import_time() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.created_at := now();
  return new;
end
$$;

create trigger import_batch_set_time
  before insert on public.import_batch
  for each row execute function public.set_import_time();

revoke all on function public.set_import_time() from public, anon, authenticated;

-- Every member reads the family's imports, guests too: their phones must hide the same rows. Only
-- parents import, undo and bring back, and undoing is the only change there is.
alter table public.import_batch enable row level security;
revoke all on public.import_batch from anon, authenticated;
grant select, insert on public.import_batch to authenticated;
grant update (undone_at) on public.import_batch to authenticated;

create policy "members read their family's imports" on public.import_batch
  for select to authenticated
  using ((select public.is_family_member(family_id)));

create policy "parents import as themselves" on public.import_batch
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and created_by = (select auth.uid()));

create policy "parents undo and bring back imports" on public.import_batch
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

-- Phones need the imports to know which rows to leave out.
grant select on public.import_batch to powersync_role;
alter publication powersync add table public.import_batch;
