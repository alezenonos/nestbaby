-- What a member logged before leaving stays, even when their phone had not sent it yet.
--
-- A phone keeps new entries until it is online. If the owner removes a member, or a member
-- leaves, before that, the entries arrived after the membership ended and were refused, and the
-- phone dropped them. The membership now remembers when it ended, and a former member may still
-- send entries of their own that happened while they were a member. Nothing else changes for them:
-- they read nothing, change nothing and delete nothing.

alter table public.family_member add column left_at timestamptz;

-- Stamps the moment a membership ends, however it ends (removed by the owner, or left).
create function public.stamp_left_at() returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.left_at := now();
  return new;
end
$$;

create trigger family_member_stamp_left_at
  before update on public.family_member
  for each row
  when (old.status = 'active' and new.status = 'removed')
  execute function public.stamp_left_at();

-- True if the signed-in user was a member of the family at happened_at and has since gone. Security definer for the same reason as is_family_member.
create function public.was_family_member_at(target_family uuid, happened_at timestamptz)
returns boolean
language sql stable security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.family_member
    where family_id = target_family
      and user_id = (select auth.uid())
      and status = 'removed'
      and joined_at <= happened_at
      and left_at >= happened_at
  )
$$;

revoke all on function public.was_family_member_at(uuid, timestamptz) from public, anon;
grant execute on function public.was_family_member_at(uuid, timestamptz) to authenticated;
revoke all on function public.stamp_left_at() from public, anon, authenticated;

drop policy "members log entries as themselves" on public.entry;
create policy "members log entries, former members their unsent ones" on public.entry
  for insert to authenticated
  with check (author_id = (select auth.uid())
              and ((select public.is_family_member(family_id))
                   or public.was_family_member_at(family_id, occurred_at)));
