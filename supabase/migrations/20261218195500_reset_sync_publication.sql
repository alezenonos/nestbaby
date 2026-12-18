-- Puts the sync publication back to exactly the five synced tables. The hosted one had gained
-- `invitation` and `deleted_record` by hand; neither should leave the server. Safe to re-run.
alter publication powersync set table
  public.family, public.family_member, public.child, public.entry, public.memory;
