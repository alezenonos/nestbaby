-- The night plan: who gets up, what they do first and next, and how each night went.
--
-- Tables of their own, not columns on the baby's row: a guest's phone gets that row whole, and these are
-- for the parents only. The sync configuration has the same rule.

-- One plan a baby, under the baby's own id, so two parents who set it up at once end up with one.
create table public.night_plan (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  -- Who gets up first, and when the other parent takes over; without a time, the same one all night.
  first_on   uuid not null,
  swap_at    time check (swap_at >= '22:30' or swap_at <= '06:30'),
  -- What to do when the baby wakes, and if that does not work.
  first_step text not null check (first_step in ('hand', 'close', 'far', 'song', 'cuddle', 'milk')),
  then_step  text not null check (then_step in ('hand', 'close', 'song', 'cuddle', 'milk')),
  -- The last time the parents swapped during a night: who took over, and when.
  handed_to  uuid,
  handed_at  timestamptz,
  -- The ready-made plan it began as (none: the parents' own), where the baby sleeps, and the day the first
  -- step was chosen.
  ready      text check (ready in ('share', 'close', 'close_milk', 'back')),
  cot        text not null check (cot in ('beside', 'own_room')),
  since      date,
  author_id  uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  updated_by uuid,
  foreign key (id, family_id) references public.child (id, family_id) on delete cascade
);

create index night_plan_family on public.night_plan (family_id);

create trigger night_plan_set_record_times
  before insert or update on public.night_plan
  for each row execute function public.set_record_times();

-- How hard a night was, one answer for the family.
create table public.night_rating (
  id         uuid primary key,
  family_id  uuid not null references public.family (id) on delete cascade,
  child_id   uuid not null,
  -- The day the night began.
  night      date not null,
  effort     text not null check (effort in ('easy', 'some', 'hard')),
  author_id  uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  updated_by uuid,
  unique (child_id, night),
  foreign key (child_id, family_id) references public.child (id, family_id) on delete cascade
);

create index night_rating_family on public.night_rating (family_id);

create trigger night_rating_set_record_times
  before insert or update on public.night_rating
  for each row execute function public.set_record_times();

-- Access rules ------------------------------------------------------------------------------

alter table public.night_plan enable row level security;
revoke all on public.night_plan from anon, authenticated;
grant select, insert, update, delete on public.night_plan to authenticated;

create policy "parents read the night plan" on public.night_plan
  for select to authenticated
  using ((select public.is_family_parent(family_id)));

create policy "parents set up the night plan as themselves" on public.night_plan
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

create policy "parents change the night plan" on public.night_plan
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

create policy "parents stop using the night plan" on public.night_plan
  for delete to authenticated
  using ((select public.is_family_parent(family_id)));

alter table public.night_rating enable row level security;
revoke all on public.night_rating from anon, authenticated;
grant select, insert, update on public.night_rating to authenticated;

create policy "parents read how the nights went" on public.night_rating
  for select to authenticated
  using ((select public.is_family_parent(family_id)));

create policy "parents say how a night went as themselves" on public.night_rating
  for insert to authenticated
  with check ((select public.is_family_parent(family_id)) and author_id = (select auth.uid()));

create policy "parents change how a night went" on public.night_rating
  for update to authenticated
  using ((select public.is_family_parent(family_id)))
  with check ((select public.is_family_parent(family_id)));

-- Replication for the sync service ----------------------------------------------------------

grant select on public.night_plan, public.night_rating to powersync_role;
alter publication powersync add table public.night_plan;
alter publication powersync add table public.night_rating;
