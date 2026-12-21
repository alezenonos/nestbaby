-- Lets a parent undo a family made by mistake. When both parents create the baby's profile, the
-- second one owns a family they cannot leave, so they cannot join the first. The owner can now
-- delete their family while they are its only member and nothing is logged in it.

-- Deletes the caller's family, with its baby's profile and invitations. Owner only, and refused
-- while another member is in it or it holds an entry or a memory.
create function public.delete_family() returns void
language plpgsql security definer
set search_path = ''
as $$
declare
  owned_family uuid;
begin
  select m.family_id into owned_family from public.family_member m
   where m.user_id = auth.uid() and m.role = 'owner' and m.status = 'active';
  if owned_family is null then
    raise exception 'only the family owner can delete the family' using errcode = 'P0001';
  end if;

  -- Someone joining or logging at the same moment either finishes first, and is seen by the checks
  -- below, or waits and finds no family. The invitations are locked first because that is the order
  -- accept_invitation takes them in.
  perform 1 from public.invitation i where i.family_id = owned_family for update;
  perform 1 from public.family f where f.id = owned_family for update;

  if exists (select 1 from public.family_member m
             where m.family_id = owned_family and m.user_id <> auth.uid()
               and m.status = 'active')
     or exists (select 1 from public.entry e where e.family_id = owned_family)
     or exists (select 1 from public.memory r where r.family_id = owned_family) then
    raise exception 'the family is not empty' using errcode = 'P0001';
  end if;

  delete from public.family f where f.id = owned_family;
end
$$;

revoke all on function public.delete_family() from public, anon;
grant execute on function public.delete_family() to authenticated;
