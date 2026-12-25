-- A daily limit on new entries, so that no family can fill the database: 500 logged and 50,000 imported per family.
--
-- An entry counts for the day it happened, so a phone that was offline can send many days at once. When that day is
-- full, or is not one of the last 30, the entry counts for today. When today is full too, the server refuses it for
-- now: the code makes the answer HTTP 429, which every version of the app takes as "try again later", so the entry
-- stays on the phone. Days are UTC days.

-- How many entries each family added, by day. A count rather than the entries themselves, because deleting an entry
-- or moving its time must not make room for more.
create table public.entry_count (
  family_id uuid not null references public.family (id) on delete cascade,
  day       date not null,
  imported  boolean not null,
  entries   int not null,
  primary key (family_id, day, imported)
);

-- Server only: not synced, and no client access.
alter table public.entry_count enable row level security;
revoke all on public.entry_count from anon, authenticated;

-- Counts one more entry, if the family has room for it on that day. Two phones sending at once take turns on the row.
create function public.take_entry_room(for_family uuid, on_day date, is_imported boolean, room int) returns boolean
language plpgsql
set search_path = ''
as $$
begin
  insert into public.entry_count as c (family_id, day, imported, entries)
    values (for_family, on_day, is_imported, 1)
    on conflict (family_id, day, imported) do update set entries = c.entries + 1 where c.entries < room;
  return found;
end
$$;

-- Security definer because clients cannot touch the counts themselves.
create function public.count_new_entry() returns trigger
language plpgsql security definer
set search_path = ''
as $$
declare
  today    date := (now() at time zone 'utc')::date;
  happened date := (new.occurred_at at time zone 'utc')::date;
begin
  if new.import_id is not null then
    if public.take_entry_room(new.family_id, today, true, 50000) then
      return null;
    end if;
  elsif (happened between today - 30 and today - 1 and public.take_entry_room(new.family_id, happened, false, 500))
        or public.take_entry_room(new.family_id, today, false, 500) then
    return null;
  end if;
  raise exception 'the family has reached its daily limit of entries' using errcode = 'PT429';
end
$$;

revoke all on function public.take_entry_room(uuid, date, boolean, int) from public, anon, authenticated;
revoke all on function public.count_new_entry() from public, anon, authenticated;

-- After the insert, so that an entry sent again, which becomes an update, is not counted twice.
create trigger entry_count_new
  after insert on public.entry
  for each row execute function public.count_new_entry();
