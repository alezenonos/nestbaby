-- The baby's health profile: allergies and conditions, in the parents' own words.
--
-- A table of its own, not columns on the baby's row: a guest's phone gets that row whole, and a guest may
-- read only what the parents share. The rule below is the sync configuration's as well: a guest gets what
-- is shared with everyone in the family and has not ended.

create table public.health_item (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  child_id   uuid not null,
  kind       text not null check (kind in ('allergy', 'condition')),
  name       text not null check (length(name) between 1 and 100),
  -- What someone looking after the baby should do.
  note       text check (length(note) <= 500),
  -- Which cream, and when to put it on.
  cream      text check (length(cream) <= 100),
  cream_when text check (length(cream_when) <= 200),
  -- Who may read it. For the parents only unless they say otherwise.
  audience   text not null default 'parents' check (audience in ('parents', 'everyone')),
  -- When it got better; empty while it is current.
  ended_on   date,
  author_id  uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  updated_by uuid,
  -- The import that brought it back from a saved copy; empty for what was added in the app.
  import_id  uuid,
  foreign key (import_id, family_id) references public.import_batch (id, family_id),
  foreign key (child_id, family_id) references public.child (id, family_id) on delete cascade
);

create index health_item_family on public.health_item (family_id);

create trigger health_item_set_record_times
  before insert or update on public.health_item
  for each row execute function public.set_record_times();

-- Deletes win over a late edit, as for entries and memories.
create trigger health_item_remember_delete
  after delete on public.health_item
  for each row execute function public.remember_delete();

create trigger health_item_a_skip_deleted_insert
  before insert on public.health_item
  for each row execute function public.skip_deleted_insert();

-- Access rules ------------------------------------------------------------------------------

alter table public.health_item enable row level security;
revoke all on public.health_item from anon, authenticated;
grant select, insert, update, delete on public.health_item to authenticated;

create policy "parents read the health profile, a guest what is shared and current" on public.health_item
  for select to authenticated
  using ((select public.is_family_parent(family_id))
         or ((select public.is_family_member(family_id)) and audience = 'everyone' and ended_on is null));

create policy "parents add to the health profile as themselves" on public.health_item
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

create policy "parents edit the health profile" on public.health_item
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

create policy "parents delete from the health profile" on public.health_item
  for delete to authenticated
  using ((select public.is_family_parent(family_id)));

-- An empty family ---------------------------------------------------------------------------

-- As before, and a family with something in its health profile is not empty either.
create or replace function public.delete_family() returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  owned_family uuid;
begin
  select m.family_id into owned_family from public.family_member m
   where m.user_id = auth.uid() and m.role = 'owner' and m.status = 'active';
  if owned_family is null then
    raise exception 'only the family owner can delete the family' using errcode = 'P0001';
  end if;

  -- Someone joining or logging at the same moment either finishes first, and is seen by the checks
  -- below, or waits and finds no family. The invitations are locked first because that is the order
  -- accept_invitation takes them in.
  perform 1 from public.invitation i where i.family_id = owned_family for update;
  perform 1 from public.family f where f.id = owned_family for update;

  if exists (select 1 from public.family_member m
             where m.family_id = owned_family and m.user_id <> auth.uid()
               and m.status = 'active')
     or exists (select 1 from public.entry e where e.family_id = owned_family)
     or exists (select 1 from public.memory r where r.family_id = owned_family)
     or exists (select 1 from public.health_item h where h.family_id = owned_family) then
    raise exception 'the family is not empty' using errcode = 'P0001';
  end if;

  delete from public.family f where f.id = owned_family;
end
$$;

-- Replication for the sync service ----------------------------------------------------------

grant select on public.health_item to powersync_role;
alter publication powersync add table public.health_item;
