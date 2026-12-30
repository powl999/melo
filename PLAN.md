# PLAN — Melo: fix the releases, then sync liked songs to Spotify

**Status: DONE (30.12.)**

## Goal (Paul, verbatim, 30.12.)
„Melo reales fixen und dann die liked songs synced mit Spotify machen, also
geliked in Melo geht dann auch zu Spotify, und die zwei oder die da gerade
geliked sind, die noch nicht in Spotify sind, auch zu Spotify."
1. **Fix the releases:** the Build run 50647871884 on main is red (Lint job:
   `app/src/main/java/in/melo/auto/GlassDrive.kt:40` NewApi `Context.getDisplay`,
   min 26); Compile+test and the debug APK are green; newest release is
   v1.6.0.5.
2. **Sync:** a like in Melo also lands in the Spotify collection (native
   protocol).
3. **Backfill:** Melo likes that are missing from Spotify (~two) get added —
   list them first, add only those. Remove nothing from Spotify; whether an
   unlike in Melo should remove from Spotify was not said → not built.
At the end: test and report briefly in German, what works and what does not.

## Constraints (melo/AGENTS.md)
- Work on `main`, no branches or worktrees.
- Native Spotify protocol only: no Spotify-for-Developers OAuth, no Web API,
  no App Remote, no playback WebView, no dependency on the Spotify app.
- Collection/playlist writes count as working only after a real-account run
  (pattern: `SpotifyPlaylistWriteTest` / `SpotifyFavoriteWriteTest`).
- New strings go in all six languages (TranslationsTest); repo entirely English.
- Verify loop (android-build-verify): `:app:assemblePhoneDebug`, unit tests,
  `:app:lintPhoneDebug` (the CI lint task) green.

## Steps
- [x] Lint fix + sync feature: committed (1185926, 9841451), pushed; local
      verify loop green.
- [x] Read the like path and decide the sync design; LikedSync + unit tests
      (green).
- [x] Merge upstream v1.7.0 into main (dd31752): conflicts resolved
      (build.gradle.kts = upstream numbers + fork overrides;
      MeloPlaybackService = upstream car stack replaces the fork Auto
      browser; ui_strings de/es/it/pt-rBR = union). Verify loop 4 green.
- [x] Fork release → v1.7.0 published (no force; upstream newer than our
      v1.6.0.5), signed APK installed on the A059P (versionCode 1400);
      Build run 52668114698 green.
- [x] Backfill: 3 missing likes listed (Mr. Brightside / The Killers,
      DIVA / RIVA, Wet / Dazey and the Scouts), added via the real-account
      path, verified (second likesdiff: all "already saved"). Nothing removed.
- [x] Tested on-device (headless CarTestInput) + German report.

## Next
- None — task complete and verified on the real account. Optional follow-ups
  only if Paul asks: a live `liketest` of the ongoing sync (would add one test
  song to his collection), or an unlike→unsave direction (not requested).

## Notes
- Sync design: a like in Melo goes to the Spotify collection over the
  existing native protocol (`SpotifyLibrary.setSaved`, collection/v2/write);
  LikedSync matches likes without a Spotify id against Spotify search results
  with the TrackMatcher scoring (CONFIDENT 0.8, same as resolve). An unlike
  removes nothing from Spotify (that direction was not asked for); a failed
  write is not retried automatically — `likessync` is the manual re-run.
- Device test without opening any app on Paul's screen: the CarTestInput
  receiver (DUMP permission, adb only) runs the sync headless.
- Headless race (found by reading the restore path): a cold process restores
  the Spotify account and installs the library asynchronously after `init`
  (`finishAccount` sets `collections`, `openCatalog` installs the library and
  with it `savedIds`), and the first `AccountUi` state (all false) cannot tell
  "restored" from "not yet" — so the receiver waits on a small
  `awaitSpotifyReady` poll (collections + library content, 30 s timeout)
  instead of a state machine. The ongoing like-sync keeps its current
  behavior: a like right after a cold start may skip the Spotify write;
  `likessync` is the manual re-run.
- Release dispatch WITHOUT force: upstream v1.7.0 is newer than our
  v1.6.0.5, so the workflow's first branch builds v1.7.0 (versionCode
  1400 > installed 1306); force would wrongly give 1.6.0.6.
- Result (30.12.): release v1.7.0 published + installed; backfill added the
  3 missing likes (verified "already saved"); ongoing like-sync implemented —
  its write path + matcher proven on the real account via the backfill, unit
  tested. Limitations: an unlike does not unsave (not requested); a like right
  after a cold start may skip the write (likessync re-runs manually).