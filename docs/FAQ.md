# FAQ

## Do I need a Spotify account?

No. Without an account, Melo plays the YouTube Music catalog and the audio files on your phone, and Spotify tracks of imported playlists play from their closest YouTube Music match. With an account, it also shows your Spotify library and playlists. Spotify supplies the catalogue and your library; every Spotify track plays from its YouTube Music match, with a Free or a Premium account alike. If something fails with your account, Settings → Diagnostic report gives a text to attach to a bug report.

## Do I need the official Spotify app installed?

No. Melo does not use the installed app, and it contains no part of it.

## Where do I get the APK?

From the [latest release](https://github.com/aarush-io/melo/releases/latest). Each release lists the SHA-256 of the APK and a signing-certificate report. You can also build it yourself from the source: see [Build from source](BUILDING.md). A build you made yourself is signed with a different key, so uninstall the other one first (this erases the session and downloads).

## How do application updates work?

Melo checks GitHub at startup. See [Application updates](UPDATES.md) for the details. A newer release opens a dialog with release notes and a download button. Android confirms the installation. If you dismiss the dialog, the same release is offered again at the first startup at least 24 hours later. Settings → Check for updates checks immediately.

## Does it work on x86 emulators or 32-bit phones?

Yes. Melo runs on every Android ABI: 64-bit and 32-bit ARM, x86 and x86_64.

## How do I sign in?

Enter the email address of your Spotify account, then the code Spotify emails you. If your Spotify account is linked to Google, "Sign in with Google" opens Google's page instead. Signing in with a password is also available. The session is kept encrypted on the device and restored at each launch. Settings → Spotify account → Sign out erases it.

## Does Melo have podcasts and audiobooks?

Yes. Podcasts from YouTube have their own tab, which you can show, hide or move with the navigation bar options in Settings → Appearance. Audiobooks are free public-domain books read by LibriVox volunteers; Melo remembers where you stopped in each one. Music search and pages stay free of podcast episodes.

## What is Canvas?

The short looping video some tracks have in place of their cover. Melo looks for it on Spotify, Apple Music, Tidal and a community index, and caches what it finds. Settings → Appearance turns animated artwork off, or keeps it off mobile data (the default).

## What languages is Melo in?

English, French, German, Spanish, Italian and Brazilian Portuguese. Melo follows the phone's language, or the one you choose in Settings → Language. Lyrics can be translated into the app's language or another one.

## What are AutoMix, crossfade and bit-perfect output?

Settings → Playback → Transitions offers a plain crossfade of a chosen length, or AutoMix, which analyses each track's beats and vocals and times every transition from the music itself. AutoMix downloads its two models (about 31 MB) the first time you turn it on; until then songs crossfade normally. With a USB DAC, Melo can send the audio to it unchanged, at the track's own sample rate, bypassing Android's mixer; the equalizer, normalization and transitions are then skipped.

## What are add-ons?

Add-ons are servers that offer extra catalogues, such as lossless sources, for search and playback. Add them in Settings → Add-ons with the address their author gives you. With download quality set to Lossless and Direct Source Stream on, downloads keep an add-on's file when one holds the track and allows downloads. Melo does not run or vouch for any add-on. To write one, see the [add-on developer guide](ADDONS.md).

## Can I scrobble my listening?

Yes. Settings → Scrobbling connects Last.fm, Libre.fm, ListenBrainz or sonosphere.fm. Scrobbles made offline are sent when the connection returns.

## Are my changes synced with the official app?

Yes. Saved tracks, albums, followed artists and playlists use the same services as the official app. Pins are the exception: they stay on the device.

## Can I use my YouTube Music playlists?

Yes. Connect a Google account in Settings → Accounts: your YouTube Music playlists appear in the library and stay synced with the account, and new playlists can be created there. The YouTube Music catalog still plays without an account.

## Can I move a playlist from Spotify to YouTube Music?

Yes. On the playlist's page, ⋮ → Convert to…, then choose Spotify, YouTube Music or a multi-service playlist. Melo looks up each track on the destination, highlights the matches it is not sure of, and lets you change or leave out any track before creating the playlist.

## How does offline playback work?

Download an album, a playlist or a track from its page. Recently played and upcoming tracks are also kept in a cache you can size in Settings → Cached storage. Audio stays in the app's private storage. The offline mode switch stops all network access from the app.

## Why was a track skipped?

YouTube refused to play it, and Melo moves on rather than stopping. A message says why: a copyright claim (with the claimant when YouTube names one), not available in your country, age-restricted, private, needs YouTube Music Premium, paid content, removed, or no match found. A song whose search failed because the connection dropped is not skipped for good; it is tried again later.

## Nothing loads, or Google sign-in fails. What can I do?

Update to the latest release first: since 1.4.1, Melo works in countries YouTube Music does not list, on a SIM from one of them or through a VPN. If it still fails, Settings → Diagnostic report gives a text to attach to a bug report. It records which request failed and why, without your account details.

## Does Melo send crash reports?

Yes, to Firebase Crashlytics, so crashes can be found and fixed. A report holds the error, the device model, and the Android and app versions, never account details, track names, artists or searches. It is on by default; Settings → Privacy → Send crash reports turns it off and deletes any report not yet sent. Usage analytics are a separate choice, off unless you turn them on. See the [privacy policy](https://github.com/aarush-io/melo/blob/main/PRIVACY.md).

## Can I use Melo to save MP3 files or skip Premium?

No. Melo never writes decrypted audio and does not unlock anything your account does not have.

## Where is the protocol documentation?

In [`protocol/`](../protocol/). It can be read without the code.
