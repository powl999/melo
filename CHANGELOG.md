# Changelog

## Melo 1.7.0

### Lock screen player

- Melo can show the playing song over your lock screen, with its controls, timed lyrics, Like and two corner shortcuts. It is off until you turn it on, and needs the "Display over other apps" permission.
- Choose from six looks, Cover, Quiet, Material, Poster, Lyrics and Night, or match the app's theme. The clock, date, cover shape and corner buttons can be changed, with a live preview.
- Song details can be hidden. Unlocking always goes through your phone's own PIN or fingerprint.

### Playback speed and Skip silence

- Speed is in the player's menu: 0.5× to 2× for music, and up to 3× for podcasts and audiobooks, which can each keep a speed of their own.
- Skip silence shortens the quiet parts. It is off by default, in Settings > Playback > Sound.
- Together rooms, casting and bit-perfect output stay at 1×.

### Change source

- Wrong version of a song? "Change source" in its menu lists the copies on YouTube Music, Muzo, JioSaavn and your add-ons. Listen to one, then tap "Use this one".
- Melo remembers your pick for that song in every playlist, queue and new download, and keeps it in your backup. "Automatic" hands the choice back to Melo.
- If your pick won't open, Melo plays its own choice that time, tells you, and keeps the pick.

### Hide artists

- "Hide this artist" in a song's or artist's menu keeps them out of autoplay, Home, Speed Dial, mixes, stations and Android Auto's Home. Playlists, albums and search keep them.
- Undo it right away or later in Settings > Library > Hidden artists. The list is part of your backup.

### Save to Music folder

- Copy a downloaded song, album or playlist to Music/Melo, where other music apps can find it. The title, artist and cover go into the file where its type allows, and always the artist and title into its name.
- Settings > Downloads can do this for every new download. Add-ons that forbid downloads are left out, and Melo names those songs. Thanks to @Ashishranjan980.

### Screen speed and Performance mode

- Settings > Appearance > Motion and speed asks your phone for its highest rate, 90 Hz or 60 Hz, and shows how fast your last scroll ran. The phone's own display setting has the last word, and Melo says so when it does.
- Performance mode rests glass, blur and moving pictures while battery saver is on or the phone is very hot, or whenever you choose. Your own settings come back afterwards.

### Lyrics that fit you

- Make the words larger or smaller with two fingers or in Settings, and set the space between lines and the blur.
- Lyrics that run early or late can be put right by tapping along to three lines, with an undo.
- Romanized lyrics show how a line sounds in Latin letters, under it or instead of it: Indian scripts, Korean, Chinese, Japanese, Cyrillic and Greek. Japanese kanji need a dictionary you download once.
- Lyrics are looked for in more places.

### Three looks rebuilt

- Google and Brutalist have their own player, queue, lyrics, lists and settings layouts instead of recoloured Melo ones.
- Apple has a design of its own, with one calm shade of the cover behind the player.
- The phone's status bar hides over the player in every look. Settings > Player > Hide status bar turns this off.

### Cleaner pages

- Liked songs follows the look you chose, without the pattern behind the songs.
- Album and playlist pages have a smaller cover beside the name, so more songs fit. They show the total time, albums show each song's length, and an album ends with more by its artist.
- "Show all" on an artist's page opens every album or single on a page of its own, which can be sorted.
- Long lists have a scroll bar you can drag.

### Shorter menus

- Song, album, artist and playlist menus are rebuilt for each look. What you use most is at the top, and the rest sits on small pages: More, Quality and source, Sound and Lyrics.
- The Download button shows its progress, tries a failed song again, and asks before it cancels or removes anything.
- "Quality and source" says what is playing now and from where. "Remove from cache" says how much room a song takes, and albums have "Go to artist".
- Home's menu can turn Speed Dial on or off and choose where its tiles come from.

### Search and Downloaded

- Search shows your last three searches and moods to explore. "See all" opens the rest, and "Clear all" can be undone.
- Downloaded sums up on one card what is downloading, what did not finish, with Retry, and what was saved to the Music folder.
- The top bar stays in place while Podcasts and Explore scroll.
- The preview in Settings > Appearance and Layout is small and stays in view. Tap it to see it large.

### Android Auto

- The song's current lyric line can show on the now-playing card. It is off by default, in Settings > Lyrics screen.
- A new Car page in Settings chooses and orders the tabs and buttons.
- Podcasts, audiobooks and the queue are in the car's Library, and voice requests use the song, artist, album or playlist you ask for.

### Playback

- A music video plays as its song when Melo is sure of the match. A video picked on Search's Videos tab stays a video.
- A lossless copy is no longer refused because Muzo lists the wrong length for it. Melo measures the file instead.
- Songs you play again get a new chance at a lossless copy. When a copy will not open, Melo tries the next best one instead of staying on the standard stream.
- Matching is fairer to other spellings, labels and composer credits, and still refuses covers, remixes and live takes.

### Calmer and lighter

- Melo stops redrawing when nothing on screen moves. Settings > Appearance > Background motion keeps the background moving.

### Fixes

- Artist stats load by themselves again, instead of asking for a tap each time.
- A playlist made from a folder is no longer emptied while Melo lacks the audio permission ([#74](https://github.com/aarush-io/melo/issues/74)). Thanks to @youssbm.
- Melo guards against a crash over cover art that could come back at every start ([#83](https://github.com/aarush-io/melo/issues/83)).
- Pressing play on a headset while Melo is closed puts its notification up at once, so a slow start should no longer end the app.
- Changing Android's Display size with Melo open no longer leaves part of the screen blank.
- Disable blur now also covers the lyrics.
- Tall song, album and artist menus stay below the status bar and scroll.
- Dimmed lyrics in Hindi and other joined scripts no longer show dark seams between letters.
- Home and long lists do less work while they load and scroll. Thanks to @Dustinhoefer.
- A backup keeps the parts a newer Melo wrote, instead of dropping them.

## Melo 1.6.0

### Four looks, one tap

- Quick theme sets the whole look at once: Melo, Apple, Google or Brutalist. It covers the theme, app style, tiles, tab bar and player together.
- Google is a new Material 3 design: Material's navigation bar, top bars, switches and menus, with wallpaper colours.
- Brutalist is new too. It has cream paper pages, ink outlines and hard shadows, a yellow mini player and a coral play key. It has a dark version that follows the theme mode, and its player follows light and dark.
- The welcome card offers Quick theme and Vibrant, and App style shows only where it changes something.

### Live previews in Settings

- The Player, Appearance and Layout pages show a live copy of the screen they change. It is drawn by the real player, rows, Speed Dial, mini player and tab bar, and updates as you flip a setting.
- The preview uses the song you're playing, or sample songs when nothing is loaded. It can be hidden.

### Listening Stats

- A new Listening Stats screen, opened from History. It shows listening time, plays and sessions over a chosen range, an activity chart, the hours and weekdays you listen, and your top artists, tracks and albums with artist photos. Last.fm genres are optional.
- Everything is recorded on your phone and goes into backups.

### Settings, queue and more

- Settings is grouped into Listening, Look and App. The account row opens Account & integrations, and a new Layout page holds the tab bar, Speed Dial and Home options.
- The queue has a cleaner layout. The playing song sits in the header, Clear appears only for songs you added, and autoplay's mood chips sit where its songs begin.
- Faster skips (Settings > Miscellaneous, off by default) keeps the next track warmed up for quicker skips.
- Lyrics read every LRC timestamp and honour the LRC offset.

### Fixes

#### Playback

- A stalled player opens the song again where it stopped, up to three times, instead of staying stopped ([#67](https://github.com/aarush-io/melo/issues/67)).
- A Spotify track missing from YouTube Music no longer plays another artist's song with the same title ([#59](https://github.com/aarush-io/melo/issues/59)).
- Add-on matching keeps the queued song's language, album and length ([#71](https://github.com/aarush-io/melo/issues/71)).
- A local file that has been deleted is skipped instead of retried ([#33](https://github.com/aarush-io/melo/issues/33)).
- The YouTube cipher solver pauses for a day if it crashes the app twice, and songs open through the other path ([#70](https://github.com/aarush-io/melo/issues/70)).
- Repeat all stays on your queue instead of running into autoplay.
- Turning shuffle off restores the real order, also after a restart and in the car.
- Cached songs are listed and removed together with their track ([#75](https://github.com/aarush-io/melo/issues/75)).

#### Discord

- The Discord status is more reliable. It reconnects properly, keeps time with pauses and disconnects when you've been idle.
- No token or message contents are logged, and private artwork links are kept out of Discord. Settings tells you if Discord stops accepting the sign-in.

#### Home, library and look

- Home stays at its top while it loads, and the Speed Dial no longer parks over the mood chips when you scroll back up.
- Shared Spotify albums keep their cover and artist without an account ([#61](https://github.com/aarush-io/melo/issues/61)).
- Like counts are never shown as an artist or album name ([#60](https://github.com/aarush-io/melo/issues/60)).
- The side player shows the whole cover ([#62](https://github.com/aarush-io/melo/issues/62)).
- The queue's clear button is a trash can, and the queue count reads cleanly ([#63](https://github.com/aarush-io/melo/issues/63)).
- Sheets, dialogs, the equalizer, Cast and Together follow the chosen design.
- Disable blur now turns off every blur.

#### Privacy

- The Advertising ID permissions that analytics pulled in are removed. Advertising ID collection was already off ([#63](https://github.com/aarush-io/melo/issues/63)).

## Melo 1.5.0

### Melo Together

- Listen in sync with friends in a shared room, with a QR code to join in person.
- Rooms survive a server restart: the host's app makes the room again under the same code and listeners rejoin on their own.
- Invite links open Melo directly. The join prompt shows the room's name, its song and who is in it.
- The host can make a listener the host, or hand the room over and leave. Rooms hold 2 to 10 people.
- Up next says who added each song, and joins, leaves and host changes show as messages. Listeners see skip, seek, shuffle and repeat dimmed.

### Muzo add-on

- Muzo is built in: enter your Muzo Data API key and Melo builds the add-on address itself. It is asked for search, Direct Source Stream, lossless upgrades and downloads.
- While a key is saved, the YouTube ids of tracks that play are shared with Muzo so it can add what it lacks. Only ids; no key, account, titles or times.
- When YouTube refuses a track (the bot check, a block), Melo asks every add-on and JioSaavn before skipping, and switches in seconds.

### Tablets, foldables and wide screens

- Pages, Speed Dial and the player adapt to the window. On wide screens the player stays open beside the pages, with keyboard and mouse support and a smoother side player.

### Library

- Sort and filter sheet with a custom order, and a filter by source: Spotify, YouTube Music or on this device.
- Select songs, then add them to a playlist, queue, download, hide, unlike or remove their download in one go.
- Refresh Spotify, YouTube Music or both, rescan the device, and make a playlist from a folder. Library settings has its own page.
- A Downloaded songs page: artwork, title, artist, size, format and bitrate, sorted by date, title, size or quality.
- Backups now carry playlist covers, YouTube Music likes and followed artists, add-ons, listening history and audiobook progress.
- Follow YouTube Music artists; they appear in your library.
- Import a device folder as a playlist.

### Playback and player

- The AutoMix overview sits above the queue.
- The landscape player shows the current lyric line, and lyrics translate automatically.
- The Discord card shows the song, its quality and the playback speed.
- Download lossless from add-ons without Direct Source Stream; downloaded tracks are labelled.

### Design

- Held cards and rows lift into a blurred menu across Home, Library, Search and more.
- A new pull-to-refresh indicator, a fully opaque solid navbar, and a Home title that follows the page as you swipe.
- Artist pages list every song, and the artist picker shows each artist's picture.

### Android and integrations

- Melo shows up in Samsung Routines' "Play music" targets.
- Android Auto: a Shuffle Play row at the top of opened playlists.
- An island build for ColorOS and OriginOS phones, installed as `com.netease.cloudmusic` so the system's media capsule shows Melo. It is a separate app from regular Melo, cannot be installed on a phone that has NetEase Cloud Music, and updates only from `Melo-Island-v1.5.0.apk`.

### Fixes

- Skips are faster: the next deck is warmed up before you skip, and the launch splash opens as soon as the first frame is ready.
- The Discord card stays in step with pauses.
- The mini player no longer flickers when it docks beside the nav bar, and the full player's quality caption keeps its height on skip.
- Crashes and memory issues from 1.4.1: a native abort in Smart Transitions, the media button hitting the service timeout, an unmounted storage volume, large playlist CSVs, downloads and the Discord gateway.
- Android Auto shows the last track instead of "tap to open", opens playlists as track lists, and queues Spotify likes made while the phone UI is closed.
- Spotify imports keep their cover art, and Liked Songs survive a Spotify metadata failure.
- Artist and album come from a track's own tags when they are richer ([#34](https://github.com/aarush-io/melo/issues/34)).
- Tapping the open Search tab puts the cursor in the field ([#29](https://github.com/aarush-io/melo/issues/29)).
- Collection pages show the whole cover, not a cropped band ([#25](https://github.com/aarush-io/melo/issues/25)).
- Search starts at the top after a new search; the Device source tab is gone.
- Canvas clips no longer burn mobile data ([#37](https://github.com/aarush-io/melo/issues/37)): they load only when shown playing, are capped to the screen size and replay from a disk cache.
- Home and list images are decoded at the size shown, so scrolling is smoother.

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
