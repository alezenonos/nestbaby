-- Cream: a new kind of entry for a cream put on the baby, by its name only.
--
-- Entries of every other kind stay as they are. Access rules need no change: they are about whose
-- family an entry belongs to, not its kind.

alter table public.entry drop constraint entry_type_check;
alter table public.entry add constraint entry_type_check check (type in (
  'bottle', 'breastfeed', 'solids', 'nappy', 'medicine', 'temperature', 'vaccine', 'growth', 'cream'));
