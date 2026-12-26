-- A photo can be on an entry of the log (a dirty nappy, to show the doctor) as well as on a memory. The rules stay
-- those of photos: parents only, encrypted on the phone, and off the server once every parent has it.

alter table public.entry add constraint entry_id_family unique (id, family_id);

alter table public.photo
  alter column memory_id drop not null,
  add column entry_id uuid,
  add constraint photo_entry_id_family_id_fkey
    foreign key (entry_id, family_id) references public.entry (id, family_id) on delete cascade,
  add constraint photo_on_one check (num_nonnulls(memory_id, entry_id) = 1);
create index photo_entry on public.photo (entry_id);

-- As before for a memory; an entry takes one photo.
create or replace function public.prepare_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
declare nappy_kind text;
begin
  if exists (select 1 from public.deleted_record d where d.id in (new.id, new.memory_id, new.entry_id)) then
    return null;
  end if;
  -- Sent late, for a nappy that turned out not to be dirty. The lock makes a correction under way finish first, or wait
  -- for this photo and then take it off.
  select e.details ->> 'kind' into nappy_kind from public.entry e
   where e.id = new.entry_id and e.family_id = new.family_id and e.type = 'nappy' for share;
  if nappy_kind not in ('dirty', 'both') then
    return null;
  end if;
  -- One at a time per memory or entry: two parents adding at once would both see room for one more.
  perform pg_advisory_xact_lock(hashtextextended(coalesce(new.memory_id, new.entry_id)::text, 0));
  if (select count(*) from public.photo p where p.memory_id = new.memory_id and p.id <> new.id) >= 3 then
    raise exception 'the memory has three photos' using errcode = '23514';
  end if;
  -- Within the family: another one that names the entry must not learn whether it has a photo.
  if exists (select 1 from public.photo p
              where p.entry_id = new.entry_id and p.family_id = new.family_id and p.id <> new.id) then
    raise exception 'the entry has a photo' using errcode = '23514';
  end if;
  new.author_id := coalesce(auth.uid(), new.author_id);
  new.created_at := now();
  new.delivered_at := null;
  return new;
end
$$;

-- A nappy corrected to one that is not dirty keeps no photo. Here and not only in the app: a guest may correct one
-- they logged, and has no say over photos.
create function public.take_off_nappy_photo() returns trigger
language plpgsql security definer
set search_path = ''
as $$
begin
  delete from public.photo p where p.entry_id = new.id;
  return null;
end
$$;
revoke execute on function public.take_off_nappy_photo() from public, anon, authenticated;
create trigger take_off_nappy_photo after update of details on public.entry
  for each row
  when (new.type = 'nappy' and new.details ->> 'kind' not in ('dirty', 'both'))
  execute function public.take_off_nappy_photo();
