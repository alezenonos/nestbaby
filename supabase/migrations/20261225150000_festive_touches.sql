-- Festive touches: an optional decoration on a memory, and what the family wants suggested.
--
-- Every column may stay as it is: a memory has no touch until a parent picks one. Access rules need no
-- change: only parents read and write memories, and only parents change the baby's row, which every
-- member reads.

alter table public.memory
  add column festive text check (festive in ('birthday', 'christmas', 'easter', 'summer'));

-- `festive_off` lists the touches the family does not want suggested, and `easter` which Easter it
-- keeps; empty means both. They sit on the baby, as the choice of growth curves does.
alter table public.child
  add column festive_off jsonb not null default '[]'
    constraint child_festive_off_check check (
      jsonb_typeof(festive_off) = 'array'
      and festive_off <@ '["birthday", "christmas", "easter", "summer"]'
    ),
  add column easter text check (easter in ('orthodox', 'western'));
