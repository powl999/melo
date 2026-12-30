# PLAN — Melo: fix the releases, then sync liked songs to Spotify

**Status: IN PROGRESS**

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
- [x] Lint fix: GlassDrive.kt SDK guard for `getDisplay` (statement-level,
      API 30); verify loop green (unit tests + lintPhoneDebug + assembleDebug,
      exit 0).
- [ ] Push main → Build run green; fork release (dispatch force) → v1.6.0.6
      with the signed APK.
- [x] Read the like path (toggleFavorite/changeFavorite/sendFavorite, YTM
      likes, LIKED_SONGS, SpotifySearch) and decide the sync design.
- [x] Implement the sync (like in Melo → Spotify setSaved; items without a
      Spotify id matched via search) + unit tests with doubles (green).
- [ ] Backfill: list Melo likes minus Spotify saved, list them for Paul,
      add only those via the real-account path.
- [ ] Test and German report (what works, what does not).

## Next
- Commit (lint fix, sync feature), push main, dispatch fork-release (force)
  → v1.6.0.6; then device test on the A059P (likesdiff → list → likessync →
  liketest, headless via the DUMP receiver), German report.

## Notes
- Sync design: a like in Melo goes to the Spotify collection over the
  existing native protocol (`SpotifyLibrary.setSaved`, collection/v2/write);
  LikedSync matches likes without a Spotify id against Spotify search results
  with the TrackMatcher scoring (CONFIDENT 0.8, same as resolve). An unlike
  removes nothing from Spotify (that direction was not asked for); a failed
  write is not retried automatically — `likessync` is the manual re-run.
- Device test without opening any app on Paul's screen: the CarTestInput
  receiver (DUMP permission, adb only) runs the sync headless.