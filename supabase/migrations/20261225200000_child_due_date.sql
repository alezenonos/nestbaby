-- The date a baby born early was due, so the growth curves can count from it.
--
-- Empty unless a parent gives it, and a parent may empty it again. Access rules need no change: every
-- member of the family reads the baby's profile (a guest's growth chart needs the date), and only its
-- parents change it. It is not compared with birth_date here: a parent may correct the two one after
-- the other, and a refused change would hold up everything else that phone has to send. The app checks.

alter table public.child add column due_date date;
