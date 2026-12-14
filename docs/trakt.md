# Trakt sign-in setup

Bitstream never bundles a tracker client secret. Trakt credentials are supplied
at build time and injected into `BuildConfig`, the same way the release keystore
password is. Without them the Connections screen says sync is off; nothing
crashes and no request is made.

## 1. Register a Trakt application

1. Open <https://trakt.tv/oauth/applications> and sign in.
2. Create a new application:
   - **Name**: your build's name, for example `Bitstream`.
   - **Redirect URI**: `urn:ietf:wg:oauth:2.0:oob`
   - Leave the JavaScript (CORS) origin empty.
3. Save it and copy the **Client ID** and **Client Secret**.

The app uses Trakt's device flow, so there is no callback URL to host. The user
gets a short code on screen, enters it at <https://trakt.tv/activate>, and the
app polls until the account is approved.

## 2. Provide the credentials

Put them in `local.properties` at the repository root, which is gitignored:

```properties
sdk.dir=/opt/android-sdk
traktClientId=your_client_id
traktClientSecret=your_client_secret
```

`local.properties` is the default. The build also accepts a Gradle property or
an environment variable with the same name:

```bash
scripts/build.sh -PtraktClientId=... -PtraktClientSecret=...
TRAKT_CLIENTID=... TRAKT_CLIENTSECRET=... scripts/build.sh
```

## 3. Verify

Build and open **Settings > Trakt > Connect Trakt**. The screen shows a code and
an activation link. Approving it signs the device in and turns scrobbling on.

## What is sent

With an account connected, the player sends `scrobble/start`, `scrobble/pause`
and `scrobble/stop` for the current title. The TMDB id is resolved through the
existing metadata client, and an episode is identified by its show's TMDB id
plus season and number. No provider URL, stream link or personal data leaves the
device.