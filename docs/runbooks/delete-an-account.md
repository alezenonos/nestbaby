# Deleting an account for someone who asks by email

| | |
|---|---|
| Created | 2026-12-23 |
| Last edited | 2026-12-23 |

People can delete their account in the app. This is for a request sent to the contact address on the
[delete account page](../legal/delete-account.md). The privacy policy promises it within 30 days.

Never delete the user from the backend's dashboard: that would leave their family without an owner, or
leave a family nobody can reach. Use the function below, which applies the same rules as the app.

1. **Check it is them.** A sender address can be faked. Reply to the address on the account, not to any
   other address in the message, and wait for a yes. Say what will be deleted (step 2 tells you).
2. **Look first.** In the backend's SQL editor, with their address in place of the example:

   ```sql
   select u.id, m.role, m.status, m.family_id,
          (select count(*) from public.family_member o
            where o.family_id = m.family_id and o.user_id <> u.id
              and o.role in ('owner', 'parent') and o.status = 'active') as other_parents
     from auth.users u left join public.family_member m on m.user_id = u.id and m.status = 'active'
    where u.email = 'person@example.com';
   ```

   No row: there is no such account; tell them so. If `role` is `owner` or `parent` and
   `other_parents` is 0, they are the only parent and the whole log goes too. Otherwise the log stays.
3. **Delete.** Put the `id` from step 2 in, and `true` when the log goes or `false` when it stays:

   ```sql
   select public.remove_account('00000000-0000-0000-0000-000000000000', false);
   ```

   "the family has changed" means the second value does not match the family: nothing was deleted, so
   start again from step 2. This cannot be undone.
4. **Check** that step 2's query now finds no row, then tell them it is done and that encrypted backups
   expire within 40 days.
5. **Keep the email** until 40 days have passed, so the deletion can be repeated if a backup is
   restored ([restore runbook](restore-from-backup.md)).
