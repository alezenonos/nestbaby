-- Who last changed an entry or memory.
--
-- The server records it from the signed-in user on every insert and update, whatever the phone
-- sends, so a phone cannot name someone else. Rows that already exist keep it empty: nobody
-- knows who last changed them, and the app shows no name rather than a guess.

alter table public.entry
  add column updated_by uuid;

alter table public.memory
  add column updated_by uuid;

-- Same as before, plus updated_by. The triggers on entry and memory already call this function.
create or replace function public.set_record_times() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if tg_op = 'INSERT' then
    new.created_at := now();
    new.author_id := coalesce(auth.uid(), new.author_id);
  else
    new.created_at := old.created_at;
    new.author_id := old.author_id;
  end if;
  new.updated_at := now();
  new.updated_by := coalesce(auth.uid(), new.updated_by);
  return new;
end
$$;

revoke all on function public.set_record_times() from public, anon, authenticated;
