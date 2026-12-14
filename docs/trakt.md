# Trakt sign-in setup

Bitstream never bundles a tracker client id. The Trakt client id is supplied at
build time and injected into `BuildConfig`, the same way the release keystore
password is. Without it the Connections screen says sync is off; nothing crashes
and no request is made.

Trakt does **not** issue a client secret to normal apps any more. The document
at <https://developer.trakt.tv/docs/pkce> calls the secret deprecated for user
sign-in, and the device flow endpoints only require `client_id`. There is no
secret to obtain.

## 1. Register a Trakt application

Creating an app now needs a verified GitHub account, connected once from the
Trakt developer panel.

1. Open <https://app.trakt.tv/settings/apps/api/new> (the old
   `trakt.tv/oauth/applications` redirects here).
2. Fill in:
   - **Name**: your build's name, for example `Bitstream`.
   - **Description**: a short sentence about the app.
   - **Permissions**: enable **Scrobble**. Enable **Checkin** too if offered.
   - **Redirect URI**: `urn:ietf:wg:oauth:2.0:oob`
3. Save it, then open the app from <https://app.trakt.tv/settings/apps>.
4. Copy the **Client ID**. There is no Client Secret for a normal app.

The app uses Trakt's device flow, so there is no callback to host. The user gets
a short code on screen, enters it at <https://auth.trakt.tv/activate>, and the
app polls until the account is approved. The redirect URI is only echoed when a
token is refreshed.

## 2. Provide the client id

Put it in `local.properties` at the repository root, which is gitignored:

```properties
sdk.dir=/opt/android-sdk
traktClientId=your_client_id
```

`local.properties` is the default. The build also accepts a Gradle property or
an environment variable with the same name:

```bash
scripts/build.sh -PtraktClientId=...
TRAKT_CLIENTID=... scripts/build.sh
```

The property name is case-sensitive: `traktClientId`.

## 3. Verify

Build and open **Settings > Trakt > Connect Trakt**. The screen shows a code and
an activation link. Approving it signs the device in and turns scrobbling on.

## Auth hosts

OAuth routes live on `https://auth.trakt.tv` (device code, device token, token
refresh, revoke). The data API stays on `https://api.trakt.tv` (scrobble,
`users/me`). Access tokens last 7 days and refresh tokens are single-use, so the
client always stores the new pair a refresh returns.

## What is sent

With an account connected, the player sends `scrobble/start`, `scrobble/pause`
and `scrobble/stop` for the current title. The TMDB id is resolved through the
existing metadata client, and an episode is identified by its show's TMDB id
plus season and number. No provider URL, stream link or personal data leaves the
device.