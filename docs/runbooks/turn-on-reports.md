# Turning on crash reports and usage summaries

| | |
|---|---|
| Created | 2026-12-23 |
| Last edited | 2026-12-25 |

The app can send crash reports and a weekly usage summary, each only after a parent's yes
([design](../superpowers/specs/2026-12-23-private-reports-design.md)). A build without a reports key has
none of it: no question, and nothing sent. These steps turn it on. Do them in this order: the policy must
be true before the first parent is asked. This page names the service because its steps cannot be followed
without it.

The facts about PostHog below are from its own pages, read on 2026-12-23. Check them again if this is
done much later.

## 1. Set up the account

1. Sign up at PostHog and choose **EU Cloud** (stored in Frankfurt). The free plan needs no card.
2. In **Settings, Project, General, IP data capture configuration**, check that **Discard client IP data**
   is on. New EU accounts start with it on.
3. Get the data agreement: at the app's `/legal` page choose **New**, **Data Processing Agreement**, fill in
   the business name and sign the email that arrives. It is offered on the free plan. Keep the signed copy.
4. Copy the **project API key** (it starts with `phc_`). It is public by design: it can send reports, not
   read them. Never use a personal API key (`phx_`) here.

## 2. Publish the policy

The [privacy policy](../legal/privacy-policy.md) covers the reports since its version of 25 December 2026:
what they hold, the consent, the provider, where it stores them and for how long. It must be on `main`
before a release build has the key. If the plan, the provider or what a report holds changes, change the policy first, with its
"Last updated" date and `POLICY_VERSION` in `account/Policy.kt`.

The free plan keeps events, crash reports included, for one year; a monthly clean-up can take up to about
two months more (read on 2026-12-24).

## 3. Fill in the store's data form

In Play Console, **App content, Data safety**, add these to what is already declared:

| Data type | Collected | Shared | Optional | Purpose |
|---|---|---|---|---|
| App activity: App interactions | Yes | No: the service handles it for us | Yes, users choose | Analytics |
| App info and performance: Crash logs | Yes | No | Yes, users choose | Analytics |
| Device or other IDs (the random number) | Yes | No | Yes, users choose | Analytics |

All are encrypted in transit, and users can ask for deletion.

## 4. Add the key and check

1. Add the key as the GitHub Actions secret `NESTBABY_REPORT_KEY`. The next release build has reports. The key
   is optional, so a build without it still passes: check that the job's log shows `NESTBABY_REPORTS_KEY`, the
   name the build reads it by, as `***` and not blank.
2. For a check first, build on your own machine with `nestbaby.reportsKey` in
   `~/.gradle/gradle.properties`, sign in as a parent and switch on **Usage summary** in the Family tab.
3. Set the phone's date a week on and open the app twice. **Last summary sent** appears on the screen, and
   the same event appears in PostHog under **Activity**. Compare them: PostHog must show no address,
   place or anything else the design does not list. If it does, remove the secret and find out why.

## Turning it off

Delete the secret and release again: a build without the key sends nothing. To stop at once, delete the
project in PostHog.

## Deleting someone's reports

They send the random number from the Family tab. Reports make no person in PostHog, so its delete-person
button cannot find them. Use **Settings, Project, Danger zone, Deletion requests** and ask for every event
whose `distinct_id` is that number. It runs in a weekly batch, and its backups expire about two weeks later.
