# Melo in Android Auto mit komplettem UI (AA-Google-Key)

## Goal
„Melo mit AA Google key in Android Auto verwendbar machen komplett normal ui alles am PC testen dann wenn alles fertig ist auf dem Handy installieren aufgrund von legal issues den AA key aus dem Netz ziehen aber nicht auf GitHub commiten also den key alles andere schon" (Paul, 1.1.) — Präzisierung: „So daß es in Android auto laufen kann mit dem kompletten ui"

## Done when
- [x] Melos komplettes UI läuft im Android-Auto-Bildschirm (echter AA-Host, nicht nur GlassDrive).
- [x] AA-Google-Key aus dem Netz geholt, lokal gitignoret, nie auf GitHub committet.
- [x] Alles am PC getestet: Build + Unit-Tests + Lint grün.
- [x] APK auf dem Handy installiert.
- [x] Alles außer dem Key committet.

## Tickets
- [x] T1: AA-Google-Key aus dem Netz holen + gitignorete lokale Ablage + Fetch-Skript (nie committen)
- [x] T2: Melos komplettes UI im echten Android Auto launching machen (Host-Validator, AA-Host-Freigabe)
- [x] T3: PC-Verify-Loop grün (assemblePhoneDebug, Unit-Tests, Lint)
- [x] T4: APK aufs Handy installieren
- [x] T5: Updates von main müssen immernoch ankommen und Funktionieren
- [x] T6: Automatische Fork-Updates laufen nach AA-Änderungen - Der lokale Fork-Release-Loop (tools/fork-release-local.sh, systemd-Timer) merged main mit dem Upstream-Tag, baut signiert und veröffentlicht, damit der In-App-Updater Updates bekommt. Nach den AA-Änderungen (T1/T2) prüfen, dass der Timer noch aktiv ist, der Release-Build mit dem neuen gitignoreten AA-Key-fetching nicht bricht (Key fehlt im Worktree, Signing via .signing) und main-Merges sauber laufen. Fertig, wenn ein Testlauf grün durchläuft und eine neue Release-Version erschienen ist.

## Notes
- Interpretation (Lead, Paul unbeantwortet): „AA Google key" = Googles AA-CarService-Zertifikat/Schlüssel aus iscle/android-auto-certificates; wegen legal nur lokal, gitignoret, nie committen.
---

# PLAN — Melo: Liked-Sync-Nachträge (unlike entfernt, Cold-Start, Browser-Weg)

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

## Next (Nachträge Paul 30.12., „Mach das alles noch")
- [x] Unlike-Sync: `syncUnlikeFromSpotify` als Spiegelbild (nur wenn der Match
      aktuell gespeichert ist); committed 411a1c8. Verify-Loop grün.
- [x] Cold-Start: beide Syncs warten via `awaitAccountRestore` (+ Library-
      Content-Wait beim Unlike) statt bei collections==null still zu skippen;
      letzter-Toggle-gewinnt-Guards; in 411a1c8.
- [x] `auto/AutoLibrary.kt` gelöscht (00aa1c2) — keine externen Referenzen
      (LockScreen nutzt playback.AutoLibrary), kein Gate-Verbraucher, kein
      Test, kein Proguard.
- [x] `unliketest`-Receiver-Befehl (+ `re`-Restore-Flag) in CarTestInput.kt:
      committed 1179c51; Verify-Loop 2 grün (8m04s, EXIT=0).
- [x] Push (`62de0da..e9f8d3a`), Fork-Release v1.7.0.1 (Run 52713282309 grün,
      versionCode 1401 installiert; doppelter Dispatch gestorniert).
- [x] Geräte-Test A059P (headless, echter Account): Zyklus bewiesen —
      `savedBefore=true` → Unlike → `savedAfter=false` (Titel raus aus
      Spotify) → re-like → `savedAfter=true` (zurück). likesdiff: DIVA+Wet
      korrekt gespeichert.
- [x] Finale Fixes: `!loading`-Wait in syncUnlikeFromSpotify (fbaa448) +
      runCatching/Start-Log im unliketest-Hook (e80d8f1); Verify-4 grün
      (8m16s); Release v1.7.0.2 (Run 52719074891) live, versionCode 1402
      installiert; Bestätigungslauf auf echtem Account: Zyklus komplett
      (`savedBefore=true` → `savedAfter=false` → Restore `savedAfter=true`),
      kein Crash. Deutscher Bericht delivered.

## Notes zu den Nachträgen
- Unlike-Sync: Spiegelbild; Guard `uri !in favorites` → nichts tun wenn der
  Match nicht gespeichert ist. Randfall: ein Titel, der schon VOR dem Melo-Like
  in Spotify war, wird beim Unlike entfernt (kein Provenance-Vermerk) — Paul
  hat das Spiegel-Verhalten so bestellt.
- Race Like/Unlike innerhalb des Restore-Fensters: Guards in beiden Syncs
  (Like nur wenn Like noch da, Unlike nur wenn Like nicht mehr da) →
  letzter Toggle gewinnt. Restrisiko: Toggle mitten im ~1s-Schreibfenster
  (selten, nicht gebaut).
- Offline-Like (kein Netz): bleibt Geräte-Like; likessync ist der Nachlauf
  (awaitSpotifyReady erwartet Restore+Library; ohne Netz kommt die Library
  nicht → bewusster Skip).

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