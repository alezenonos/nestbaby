-- Deletes win, whatever form a late edit arrives in.
--
-- A phone may send an edit as an upsert of the whole row. Without a record of the delete, an
-- edit queued on one phone while the other deleted the row would recreate it. Each delete now
-- leaves a marker, and an insert of a marked id is dropped without an error, so the late
-- change is discarded and the phone falls back to the server's state.

create table public.deleted_record (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  deleted_at timestamptz not null default now()
);

create index deleted_record_family on public.deleted_record (family_id);

-- Server only: not synced, and no client access.
alter table public.deleted_record enable row level security;
revoke all on public.deleted_record from anon, authenticated;

-- Security definer because clients cannot touch the marker table themselves.
create function public.remember_delete() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  -- When the whole family is being deleted there is nothing left to protect, and no marker.
  insert into public.deleted_record (id, family_id)
    select old.id, old.family_id
     where exists (select 1 from public.family f where f.id = old.family_id)
    on conflict (id) do nothing;
  return old;
end
$$;

create function public.skip_deleted_insert() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  if exists (select 1 from public.deleted_record d where d.id = new.id) then
    return null;
  end if;
  return new;
end
$$;

revoke all on function public.remember_delete() from public, anon, authenticated;
revoke all on function public.skip_deleted_insert() from public, anon, authenticated;

create trigger entry_remember_delete
  after delete on public.entry
  for each row execute function public.remember_delete();

create trigger memory_remember_delete
  after delete on public.memory
  for each row execute function public.remember_delete();

-- Named to run before the record-times trigger (triggers fire in name order).
create trigger entry_a_skip_deleted_insert
  before insert on public.entry
  for each row execute function public.skip_deleted_insert();

create trigger memory_a_skip_deleted_insert
  before insert on public.memory
  for each row execute function public.skip_deleted_insert();
