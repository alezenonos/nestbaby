-- Which growth curves to draw for a baby: the published curves differ for girls and boys.
--
-- Empty until a parent picks, and a parent may empty it again. Access rules need no change: every
-- member of the family reads the baby's profile, and only its parents change it.

alter table public.child add column sex text check (sex in ('girl', 'boy'));
