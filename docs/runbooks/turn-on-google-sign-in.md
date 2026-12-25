# Turn on "Continue with Google"

The button is in the app only when the build has a Google client ID. Until these steps are done, every
build shows the email screens only. The order matters: the server must be ready before a build shows the button.

## 1. The server's deletion rule

Run the migration `20261225150000_delete_account_with_google.sql`. Someone who only signs in with Google has
no password, and without it they could not delete their account.

## 2. A Google Cloud project

At <https://console.cloud.google.com>, make a project named NestBaby. Under **Google Auth Platform**, fill
in **Branding** (app name, support email), choose **External** under **Audience**, and publish the app so
that anyone can sign in, not only test users. Add no scopes: the name and email come by default.

## 3. Two kinds of client ID

Under **Clients**, make:

1. A **Web application** client. This is the one the app and the server use. It needs no addresses.
2. An **Android** client for each key that signs the app, with the package name `com.alezenonos.nestbaby` and
   that key's SHA-1 fingerprint. They are pasted nowhere; Google checks them when the app asks. The keys are the
   debug key (`./gradlew signingReport`), the upload key, and Google Play's app signing key or keys (Play Console,
   Manage Play app signing). If one key does two of these jobs, one client covers both.

## 4. The sign-in service

In Supabase, under **Authentication > Sign In / Providers > Google**, switch Google on and paste the Web client
ID under the client IDs. Leave **Skip nonce checks** off. The app needs no client secret.

## 5. The build

Save the Web client ID as the repository secret `NESTBABY_GOOGLE_WEB_CLIENT_ID`; for a build on your own
machine, put `nestbaby.googleWebClientId` in `~/.gradle/gradle.properties`. The ID is not a password, but
keeping it out of the repository means a fork does not ask Google in NestBaby's name.

## 6. Try it on a phone

No automatic test can answer Google's sheet, so check by hand, with an account that may be thrown away:

1. Continue with Google with a new address: "One last thing" asks for the name and the tick box.
2. Close the app on that screen and open it again: it still asks.
3. Continue with Google with the address of an existing account: the same family opens, with no second account.
4. Close Google's sheet without choosing: nothing happens and no error shows.
5. Delete the throwaway account: it asks for Google again. Choose another account first; it must refuse.

If nothing happens after choosing an account, the fingerprint of the key that signed the app is probably
missing (step 3).
