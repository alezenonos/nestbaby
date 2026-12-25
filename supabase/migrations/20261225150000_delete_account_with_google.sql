-- Lets someone who signs in with Google delete their account. Before this, delete_account asked for a
-- password typed in the last 5 minutes, and an account made with Google has no password.
--
-- A sign-in through Google in the last 5 minutes now counts too ('oauth' in the session's token). An
-- emailed code still does not. Nothing else changes: the function keeps its grants.
create or replace function public.delete_account(deletes_log boolean) returns void
language plpgsql security definer
set search_path = ''
as $$
begin
  if not exists (
    select 1 from jsonb_array_elements(auth.jwt() -> 'amr') as sign_in
     where sign_in ->> 'method' in ('password', 'oauth')
       and to_timestamp((sign_in ->> 'timestamp')::bigint) > now() - interval '5 minutes'
  ) then
    raise exception 'sign in again' using errcode = 'P0001';
  end if;
  perform public.remove_account(auth.uid(), deletes_log);
end
$$;
