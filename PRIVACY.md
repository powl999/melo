# Melo Privacy Policy

Last updated: December 2, 2026

Melo has no account system of its own and no advertising SDK. It talks directly to the music services you use. This page lists everything the app sends, and where.

## Usage analytics (off unless you agree)

On first launch Melo asks whether you want to share anonymous playback statistics. Analytics stays off unless you choose **Agree and continue**, and you can change your answer anytime in **Settings → Privacy**.

When it is on, Melo sends four events to Firebase Analytics: a playback start, the time the player reported playing, buffering time, and a playback error category. Each event names the catalog it came from, such as Spotify or YouTube Music. Firebase also automatically receives app-lifecycle and engagement signals, a per-install app-instance identifier, app and Android version details, and basic device information. Google Analytics may infer a broad region, such as a country, from network information.

Melo never sends account details, cookies, track or artist names, track IDs, searches, playlists, queue contents or listening history to Firebase. Automatic screen-view reporting, Android Advertising ID collection and ad-personalization signals are disabled. Turning analytics off stops future collection. Data already sent remains subject to Firebase/Google Analytics retention. See [Google’s privacy information](https://policies.google.com/privacy) and [Firebase’s Android data disclosure](https://firebase.google.com/docs/android/play-data-disclosure).

## Crash reports (on unless you turn them off)

So that crashes get found and fixed, Melo sends crash reports to Firebase Crashlytics. This is on by default, including for existing installs, and you can turn it off anytime in **Settings → Privacy → Send crash reports**. Turning it off stops future reports and deletes any report not yet sent.

A report holds the error and its stack trace, the app version, the device model and manufacturer, the Android version, and basic device state at the time (such as free memory and storage, and orientation). Crashlytics adds a random per-install identifier so the same crash on one device is counted once. Melo also reports a few handled failures, such as a track YouTube refuses to play or a request YouTube rejects as malformed, with any web address or track id removed from the message first.

Crash reports never include account details, cookies, track or artist names, searches, playlists or listening history, and Melo sets no user identifier. Reports are used only to fix bugs. The legal basis is Melo's legitimate interest in keeping the app working, balanced by this minimal data and the setting to turn it off. Crashlytics keeps reports for 90 days. See [Firebase’s privacy information](https://firebase.google.com/support/privacy).

## Live listener count

Separately from analytics, Melo tells `api.melo.aarushsagar.com` when you are using it, for a public count of how many people are listening right now. While Melo is on screen or playing music, including in the background, it sends a random installation ID and the platform (Android) about every five minutes. It sends a closing signal once you have left the app and the music has stopped. Installation IDs are HMAC-hashed on the server, and only the hash, the platform and the time of the last signal are kept. They are deleted when the closing signal arrives, or 90 seconds after a missed signal. Public stats contain counts only. Nothing about you or your music is sent, so this runs whether analytics is on or off. Builds made from source without a stats endpoint send nothing.

## What the app sends, and to whom

| Destination | What | When |
| --- | --- | --- |
| Spotify (`*.spotify.com`, `*.scdn.co`, Spotify CDNs) | The same requests as the official Android app: device description for the client token, sign-in, library, catalog, playlists, audio, Canvas videos | When you use your Spotify account |
| YouTube (`music.youtube.com`, `www.youtube.com`, `*.googlevideo.com`, `i.ytimg.com`) | Search text, playlist and video ids, an anonymous visitor identifier issued by YouTube; for a Spotify track, its title and artist to find the match that plays | YouTube Music search, playlists, podcasts and audio, without a Google account |
| YouTube Music with a Google account (`accounts.google.com`, `music.youtube.com`) | Google’s sign-in page, shown in the app. Then the account’s cookies with each library and playlist request | Only if you connect a Google account |
| Spotify embed page (`open.spotify.com`) | A playlist id | Importing a Spotify playlist without a Spotify account |
| GitHub (`raw.githubusercontent.com`) | A request for a public player configuration file, no personal data | Resolving YouTube streams |
| Lyrics services: [lrc.red](https://lrc.red), BetterLyrics (`lyrics-api.boidu.dev`), LyricsPlus (community mirrors), Unison (`unison.boidu.dev`), [LRCLIB](https://lrclib.net), KuGou (`lyrics.kugou.com`) | Title, artist, album and duration of the playing track | Synced lyrics. Each one can be turned off in Settings → Lyrics sources. |
| Google Translate (`translate.googleapis.com`, `inputtools.google.com`) | The lines of the lyrics shown | Only when you translate or transliterate lyrics |
| Canvas sources: Spotify, Apple Music (`music.apple.com`, `amp-api.music.apple.com`), Tidal (`api.tidal.com`, `resources.tidal.com`), a community Canvas index (`vivimusicanvas.mkmdevilmi.workers.dev`) | Title and artist, or the track id, of the playing track | Looping artwork videos on the player |
| Scrobbling: Last.fm, Libre.fm, ListenBrainz, sonosphere.fm | Your session or token for that service, and the title, artist, album and time of each track you play | Only for the services you connect in Settings |
| Discord (`discord.com` and its gateway) | Your Discord session, and the track, artist and artwork shown in your status | Only if you sign in to Discord in Settings |
| JioSaavn (`www.jiosaavn.com`) | Search text, title and artist | Only if JioSaavn search is turned on |
| LibriVox / Internet Archive (`archive.org`) | Search text and audiobook ids | Browsing and playing audiobooks |
| Add-on servers you install | Search text, the title, artist, album and duration of a track, and any token in the add-on’s own address | Only for add-ons you add yourself. Each add-on’s own privacy policy applies. |
| GitHub (`api.github.com`, `github.com`) | A request for the list of releases | Checking for updates and downloading them |
| GitHub (`github.com` release downloads) | A request for AutoMix’s two analysis models, no personal data | Once, when you turn AutoMix on or choose Download in its settings |

Spotify receives a description of the device when the app registers (screen size, Android version, model, brand, manufacturer, volume steps, installer package), as it does from the official app. See [`protocol/02-client-token.md`](protocol/02-client-token.md). Your Spotify credentials are only sent to Spotify’s login service. Audio CDNs never receive them.

Each service’s own privacy policy applies to what it receives.

## What stays on the device

- The session credential, encrypted with an Android Keystore key.
- The Google account’s cookies, if one is connected, encrypted with another Android Keystore key, with its name and picture.
- Scrobbling and Discord sessions, if connected.
- The library, pages, artwork, Canvas and lyrics cache, and AutoMix track analysis.
- Downloaded and cached audio as delivered: encrypted for Spotify, plain for other sources.
- Settings, pins, playlists, listening history, audiobook progress, installed add-ons, YouTube Music matches of Spotify tracks and search history.

Sign out (Settings → Accounts) erases the Spotify credential and stops playback. Disconnecting the Google account erases its cookies, the app’s web cookies and the playlist pages read with it; the playlists stay on YouTube Music. A backup you export contains your settings and playlists, never the analytics or crash-report choice or account credentials. Clearing the app’s data erases everything.

## Permissions

| Permission | Use |
| --- | --- |
| Internet, network and Wi-Fi state | Talk to music services, follow connectivity |
| Foreground service, notifications | Background playback and download progress |
| Wake lock | Keep playing with the screen off |
| Vibrate | Haptic feedback |
| Modify audio settings | Equalizer, bit-perfect USB output and audio routing |
| Bluetooth, nearby Wi-Fi devices, Wi-Fi multicast, location (Android 12 and older only) | Find Cast devices and audio outputs. The name of a Bluetooth car you mark in Settings is kept on the phone. Location is never read; older Android versions require it for device scans. |
| Read audio / storage | Play local files |
| Install packages | Install a Melo update you chose to download |

Questions or corrections? [Open an issue in the Melo repository](https://github.com/aarush-io/melo/issues).
