# Changelog

## Melo 1.4.1

### Fixes

- Sign-in, Home and search work again in countries YouTube Music does not list, on a SIM from one of them or through a VPN. Melo now sends YouTube a country and a language it accepts, instead of one it answers every request for with an error.
- Songs that would not play since 1.3 play again ([#22](https://github.com/aarush-io/melo/issues/22)): when a phone's audio decoder fails mid-track, as some Samsung ones do, Melo moves to Android's own decoder and keeps playing.
- A song whose YouTube Music search failed on a bad connection is tried again later, instead of being skipped as not found.
- A crash when saving or reading a large library ([#23](https://github.com/aarush-io/melo/issues/23)).
- A track that cannot be played is skipped with the reason: a copyright claim (with the claimant when YouTube names one), not available in your country, age-restricted, private, needs Premium, paid content, removed or not found.
- The bitrate shown for lossless add-on tracks is measured from the add-on's own file.
- Speed Dial is no longer clipped under the top bar when no category chips sit above it.

### Smoother scrolling

- Moving between Speed Dial and the artist dial, and scrolling back to the top, no longer drops frames as the tab bar and mini player fold and unfold.
- Lighter glass behind the pages, as in 1.3.1.
- The background blobs update less often, hold still while you touch the screen, and pause while the full player is open.

### Crash reports

- Melo sends crash reports to Firebase Crashlytics so crashes can be found and fixed, along with a few handled failures such as a track YouTube refuses to play or a request it rejects. A report holds the error, the device model, and the Android and app versions; never account details, track names, artists or searches.
- On by default. Settings → Privacy → Send crash reports turns it off and deletes any report not yet sent. A backup does not carry this choice. See the [privacy policy](PRIVACY.md).

### Under the hood

- Firebase BoM 35.2.0.
- YouTube client keys moved into a file of their own.

## Melo 1.4.0

### Playback

- AutoMix: transitions timed and blended from each track's beats and vocals. Its models download the first time it is turned on.
- Crossfade with a chosen length.
- Bit-perfect output to USB DACs, at each track's own sample rate.
- JioSaavn search and streams, as an option beside add-ons.
- More YouTube stream sources, tried in turn when one fails.
- Lossless downloads: with Direct Source Stream on, a download keeps an add-on's file when an add-on that allows downloads holds the track. Settings marks add-ons that keep to playback.
- An [add-on developer guide](docs/ADDONS.md) for anyone writing an add-on.

### Listening

- LibriVox audiobooks that remember where you stopped.
- Lyrics translation and transliteration.
- Scrobbling to Last.fm, Libre.fm, ListenBrainz and sonosphere.fm.

### App

- German, Spanish, Italian and Brazilian Portuguese, beside English and French.
- Android Auto and home-screen widgets.
- Customize For You: choose which Home sections show and drag them into your order. Settings → Home keeps the look: gradients, collage patterns and the reset.
- Switch between Google accounts.
- The mini player can fold into the tab bar as you scroll.
- Add the playing song to a playlist straight from the full player.
- Separate download quality for Wi-Fi and mobile data.
- The lyrics search dialog uses the Glass style.

### Fixes

- A crash when some sheets opened before they had been measured.
- A request that timed out on a connection the network had dropped is retried once on a fresh one, instead of failing.
- The bitrate shown for YouTube streams is the stream's average, not its peak.
- Song rows without an artist no longer start with a stray separator.
- The sort sheet shows the direction card only for sorts that can be flipped.
- Lyrics search: “Found 1 match” in proper singular and plural, and no stray dot when a result has no album.

## Melo 1.3.1

- In the Glass style, the tab bar's selection pill looks like glass all the way between tabs.
- Lossless follows you between Wi-Fi and mobile data mid-track, and reconnects before falling back.
- When one YouTube source cannot play a song, Melo tries the next one instead of skipping it.
- Redesigned update prompt and community invite.
- Live listener count: while Melo is open or playing, it sends a random ID to its server for the public count of listeners.
- The Google and Discord sign-in pages no longer flicker.

## Melo 1.3.0

- A new M logo on the splash screen, notification icon, lyrics share card and headers.
- The Discord status you choose is kept, including while music is paused.
- Quality settings in their own section, with separate choices for Wi-Fi and mobile data.
- Separate APKs for 64-bit and 32-bit ARM phones, beside the universal one.
- The welcome tour replay was removed from Settings.

## Melo 1.2.3

### Fixes

- Fixed a crash when playing a song while you have local playlists saved.

## Melo 1.2.0

### Home

- Speed Dials refresh more smoothly, with improved Lucky and History tiles.
- The Mixes dial can show Spotify playlists when your account is connected.

### Playback

- Play a song on its own and radio recommendations will follow.

### Player

- Track titles and artist names stay visible more reliably.

### Settings

- Account options and settings are easier to find.

## Melo 1.0.0 — Public launch

- Release Melo as a standalone Android app with the in.melo application ID.
- Publish the complete application source and signed ARM64 APK.
- Connect in-app update checks to Melo's public GitHub Releases feed.
- Bring the dot-matrix identity, monochrome interface, colourful artwork, and refined start page together in one release.
