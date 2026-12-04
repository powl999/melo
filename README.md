<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/img/readme/melo-logo-dark.png" />
  <img src="docs/assets/img/readme/melo-logo-light.png" alt="Melo" width="340" />
</picture>

### Your music. Your space.

A native YouTube Music client for Android, with Spotify for your library, playlists and recommendations.

[![Latest release](https://img.shields.io/github/v/release/aarush-io/melo?style=for-the-badge&label=release&color=8FE3BC&labelColor=0B0B0C)](https://github.com/aarush-io/melo/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/aarush-io/melo/total?style=for-the-badge&label=downloads&color=8FE3BC&labelColor=0B0B0C)](https://github.com/aarush-io/melo/releases)
[![Listening now](https://api.melo.aarushsagar.com/api/stats/live/badge.svg)](https://api.melo.aarushsagar.com/api/stats/live)
[![License](https://img.shields.io/badge/license-GPL--3.0-8FE3BC?style=for-the-badge&labelColor=0B0B0C)](LICENSE)
[![Discord](https://img.shields.io/badge/Discord-join_us-5865F2?style=for-the-badge&logo=discord&logoColor=white&labelColor=0B0B0C)](https://discord.gg/h3Hzk4seXj)

[**How it works**](#how-it-works) · [**Download**](#download) · [**Screenshots**](#screenshots) · [**Features**](#features) · [**Support**](#support) · [**Contribute**](#contribute) · [**Credits**](#credits) · [**Legal**](#disclaimer-and-legal)

<br />

[![Upstar · #1 Music Players of the Day](https://upstar.dev/badge/aarush-io/melo/day/music-players.svg)](https://upstar.dev/r/aarush-io/melo)
[![Upstar · #3 Android of the Day](https://upstar.dev/badge/aarush-io/melo/day/android.svg)](https://upstar.dev/r/aarush-io/melo)
<a href="https://trendshift.io/repositories/358544?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-358544" target="_blank" rel="noopener noreferrer"><img src="https://trendshift.io/api/badge/trendshift/repositories/358544/daily?language=Kotlin" alt="aarush-io%2Fmelo | Trendshift" width="250" height="55"/></a>

<details>
<summary>More rankings and coverage</summary>

**Rankings**

- [#5 of 108 Music Players for the week](https://upstar.dev/t/music-players/week/2026-11-16)
- [#14 Kotlin on Upstar](https://upstar.dev/r/aarush-io/melo)
- [Live Upstar rankings](https://upstar.dev/r/aarush-io/melo)
- [#18 among new Kotlin repositories (recorded placement)](https://top10earth.com/top-10/top-new-kotlin-repositories)

**Coverage and listings**

- [RepoHype](https://repohype.com/r/aarush-io/melo)
- [The Audio File](https://audio-file.org/2026/11/22/melo-your-music-your-space/)
- [NotesDada](https://www.notesdada.com/2026/11/melo-android-music-player-free-open.html)
- [OpenSourceAlternatives.to](https://www.opensourcealternatives.to/item/melo)
- [FossShelf](https://www.fossshelf.com/tools/melo)
- [Open Source Telegram channel](https://telemoon.app/channel/open_source_friend/posts)
- [GH Trending Explorer](https://gh-trending.bintini.com/repo/aarush-io/melo)
- [RepoRank](https://reporank.net/en/repo/aarush-io-melo.html)
- [OSS Today Android listing](https://osstoday.dev/framework/android)

</details>

<br />

<img src="docs/assets/img/readme/melo-hero.png" width="100%" alt="Melo: the artist dial, Now Playing and the Speed Dial on Home" />

</div>

> [!IMPORTANT]
> Melo is an independent project. It is not affiliated with, endorsed by or connected to Spotify, YouTube or Google.

---

## How it works

Melo is a YouTube Music client first. Every song plays from YouTube Music, signed in or not. Connect Spotify and Melo brings your Spotify world with it: your saved songs, albums, artists and playlists, and Spotify’s recommendations and mixes. When you play a Spotify track, Melo finds the same song on YouTube Music and plays that.

| | YouTube Music | Spotify |
| --- | --- | --- |
| Playback and streams | ✅ Every song | — Matched to YouTube Music |
| Search | ✅ | ✅ |
| Library and playlists | ✅ | ✅ |
| Recommendations and mixes | ✅ | ✅ |
| Account needed | Optional | Optional, for your library |

The music on your phone plays too, and add-ons can bring lossless catalogues for search, playback and downloads.

---

## Download

<div align="center">

[<img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80" />](https://github.com/aarush-io/melo/releases/latest)
[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80" />](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/aarush-io/melo)

</div>

<details>
<summary>Which file to pick, and how to install</summary>

Melo runs on Android 8.0 and later. Each [release](https://github.com/aarush-io/melo/releases/latest) has three files:

| File | For |
| --- | --- |
| `Melo-vX.Y.Z-arm64-v8a.apk` | Most phones from the last several years. Try this one first. |
| `Melo-vX.Y.Z-armeabi-v7a.apk` | Phones with a 32-bit system, including many Android Go phones. |
| `Melo-vX.Y.Z.apk` | Every device. A little larger; the in-app updater uses this one. |

**From GitHub.** Download the file on your phone, open it and approve the install. If Android asks, allow the app you downloaded it with to install unknown apps.

**With [Obtainium](https://github.com/ImranR98/Obtainium).** Tap the badge above on your phone, or add `https://github.com/aarush-io/melo` in Obtainium. When it asks which file to install, pick the `arm64-v8a` one (or `armeabi-v7a` on a 32-bit phone). Obtainium then installs each new release as it comes out.

Melo keeps its own sign-in, settings and downloads, apart from any other music app. It also checks for new releases itself and walks you through updating; see [how updates work](docs/FAQ.md#how-do-application-updates-work), and the [FAQ](docs/FAQ.md) for accounts, devices and playback.

</details>

<details>
<summary>Check a download</summary>

Every release carries a `.sha256` file for each APK and `Melo-SIGNING-CERTIFICATE.txt`. Every Melo release is signed with the same key, with this certificate SHA-256 digest:

```
22e31cfd37a541504d1c23f7479cd3d5186fd93692f6c6c2433d2aada4d4ac90
```

To compare, run `apksigner verify --print-certs Melo-vX.Y.Z.apk` from the Android SDK build tools, or check the APK in an app such as [AppVerifier](https://github.com/soupslurpr/AppVerifier).

</details>

---

## Screenshots

<div align="center">

<img src="docs/assets/img/readme/home.png" width="100%" alt="Home: the Speed Dial, the artist dial, Explore and Podcasts" />

<img src="docs/assets/img/readme/library.png" width="100%" alt="Library and search: search results, the library and an artist page" />

<img src="docs/assets/img/readme/player.png" width="100%" alt="Player: Now Playing with colours from the artwork, and the queue" />

<img src="docs/assets/img/readme/customize.png" width="100%" alt="Make it yours: Appearance with app icons and Liquid Glass, and Settings" />

</div>

---

## Features

### Home
- **Speed Dial.** Your pinned songs, albums, playlists and artists in a grid, the first thing you see.
- **Artist dial and Mixes.** The artists you play most, and your YouTube Music and Spotify mixes, a swipe away.
- **I’m feeling lucky.** One tile that starts something you are likely to love.
- **Explore and Podcasts.** Moods, genres and shows, with your listening history close by.
- **Audiobooks.** Free public-domain books read by LibriVox volunteers, picked up where you stopped.

### Library and search
- **One library.** Your YouTube Music library, your Spotify playlists and saved music, your downloads and the files on your phone, together.
- **Bring your Spotify playlists.** Open any Spotify playlist and play it straight away, matched song by song to YouTube Music.
- **Search YouTube Music and Spotify at once**, or narrow it to a single source.
- **JioSaavn**, as an option for search and streams beside add-ons.
- **Add-ons.** Lossless catalogues for search, playback and downloads, matched to the track you are playing. Want to build one? See the [add-on developer guide](docs/ADDONS.md).

### Player
- **Colour from the cover.** The player, and every page behind it if you like, takes its colours from the artwork.
- **Lyrics, word by word.** Synced and immersive, translatable, and shareable as a still card or a video of the lines lighting up.
- **Canvas** loops behind the controls on songs that have one.
- **A queue you can reorder**, with history, a sleep timer and shuffle that stays on if you want it to.
- **Quality you choose.** Low, Normal, High or Lossless (with an add-on), set apart for Wi-Fi and mobile data.

### Sound
- **AutoMix.** Transitions timed and blended from each track's beats and vocals, or a plain crossfade of the length you choose.
- **Bit-perfect output.** Send audio to a USB DAC unchanged, at each track's own sample rate.

### Make it yours
- **Five app icons.** Mint, Ice Blue, Amethyst, Emerald and Monochrome. The splash screen opens in the colour you pick.
- **Liquid Glass.** Adjust transparency, blur, saturation and tint, or switch to a solid style.
- **Equalizer, volume normalization and gestures**, from swipe actions to the start tab.
- **Discord presence.** Show what you are playing, with your choice of status, wording and buttons.
- **Scrobbling** to Last.fm, Libre.fm, ListenBrainz and sonosphere.fm.
- **Six languages.** English, French, German, Spanish, Italian and Brazilian Portuguese.

And more: downloads, offline mode, switching between Google accounts, Cast, Android Auto, home-screen widgets, backups, and updates from inside the app.

<div align="center">
<br />
<img src="docs/assets/img/readme/app-icons.png" width="100%" alt="Melo's app icons: Mint, Ice Blue, Amethyst, Emerald and Monochrome" />
</div>

---

## Support

Melo is free and will always be. If it has earned a place in your rotation, you can support it with a voluntary contribution: buy me a coffee from anywhere, or, in India, scan the QR code with any UPI app and choose an amount.

<div align="center">

[<img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" alt="Buy me a coffee" height="54" />](https://buymeacoffee.com/ogbauaa)

<img src="docs/assets/img/readme/support-melo.svg" alt="UPI QR code for aarushhh@fam" width="300" />

UPI ID: `aarushhh@fam`
</div>

---

## Contribute

Bug reports, device testing, documentation and code are all welcome. Start with the [contribution guide](CONTRIBUTING.md); to compile Melo yourself, see [building from source](docs/BUILDING.md); to write an add-on, see the [add-on developer guide](docs/ADDONS.md). When reporting a bug, include your Melo version, Android version, device model and the steps to reproduce it. For security issues, see [SECURITY.md](SECURITY.md).

---

## Star History

<a href="https://www.star-history.com/?repos=aarush-io%2Fmelo&type=timeline&legend=bottom-right">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=aarush-io/melo&type=timeline&theme=dark&legend=bottom-right" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=aarush-io/melo&type=timeline&legend=bottom-right" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=aarush-io/melo&type=timeline&legend=bottom-right" />
 </picture>
</a>

---

## Credits

- [BitChord](https://github.com/kushagrasinghx/BitChord) — inspiration and adapted features.
- Mornye — bit-perfect USB and AAudio exclusive output (LGPL v3), built on [libusb](https://libusb.info) (LGPL v2.1) and [Oboe](https://github.com/google/oboe) (Apache 2.0).
- Orchard by SFG545 and AutoMix by David Finnegan — AutoMix's audio engine (AGPL v3), with [Beat This!](https://github.com/CPJKU/beat_this), [open-unmix](https://github.com/sigsep/open-unmix-pytorch), [Signalsmith Stretch](https://github.com/Signalsmith-Audio/signalsmith-stretch) and [ONNX Runtime](https://onnxruntime.ai).
- [Resona](https://github.com/code-saksham-hash/Resona) — YouTube Music integration.
- [Kizzy](https://github.com/dead8309/Kizzy) — Discord Rich Presence.
- [Doto](https://github.com/google/fonts/tree/main/ofl/doto) — wordmark font (SIL Open Font License).

## Disclaimer and legal

Melo is an independent, community-built player. It is not affiliated with, endorsed by or connected to Spotify, Google, YouTube, JioSaavn, Discord, Last.fm or any of their parent companies.

- **No music is hosted.** Melo has no servers holding music. It plays the files on your phone and streams from YouTube Music, which your phone reaches directly, with your own account if you sign in.
- **Spotify is metadata only.** Melo reads your Spotify library, playlists and recommendations. It never streams audio from Spotify; every Spotify track plays from its YouTube Music match.
- **Nothing is unlocked.** Melo does not unlock anything your account does not have. Downloads stay inside Melo for offline listening.
- **Add-ons belong to their authors.** Melo does not run, host or vouch for any add-on.
- **Research, education and fair use.** Melo is made for personal research, educational and fair-use purposes. You are responsible for making sure the way you use it fits the copyright law where you live and the terms of the services you connect to, including YouTube’s Terms of Service.
- **No guarantees.** Services can change without notice and stop a feature from working. Melo is provided as is, without warranty, as set out in sections 15 and 16 of the license.
- **Copyleft.** Melo is free software under the [GNU General Public License v3](LICENSE). Anyone may share or sell copies, as long as they pass on the full source under the same license.

Third-party names and marks belong to their owners. For data and privacy, see [PRIVACY.md](PRIVACY.md). Melo sends crash reports so crashes can be fixed; they never hold account details, tracks or searches, and Settings → Privacy turns them off.
