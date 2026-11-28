# Hand-over: I-001  (2026-11-27, builder session, branch I-001)

## What changed
The phone app is now Dracari Music. The label is "Dracari Music" in every language file (main and debug); the debug build keeps applicationId com.stash.app.debug, so it installs beside the original Stash app with a different name and icon. The launcher icon is the Dracari mark (ember gradient vector, adaptive icon, dark base-950 background); the Home title mark is the same mark. The colours are the Dracari ones from frontendDracariCRM: warm neutral grounds (base scale, converted from oklch to sRGB) and the ember primary; the idle accent (buttons, switches, slider, playing indicator, player bar) is ember (primary-500 on dark, primary-600 on light, nudged only if a ground needs the contrast). Purple/cyan constants were renamed (StashPurple to StashEmber, StashCyan to StashAmber, and so on); album-colour theming still works over the top. All text styles use Outfit (variable font, core/ui res/font/outfit.ttf; SpaceGrotesk and Inter are now aliases of Outfit). English UI copy that said "Stash" was changed to "Dracari Music". No package, applicationId, class or data-store names changed. There is no dynamic-colour code in the app, so the brand always shows.

## Checks run
1. `grep -n app_name app/src/main/res/values/strings.xml` -> `3: <string name="app_name">Dracari Music</string>` PASS
2. `grep -rniE "8B5CF6|06B6D4|7C3AED|A78BFA" --include=*.kt core feature app` -> no output (rc 1) PASS
3. `grep -rn Outfit core/ui/src/main` -> Type.kt:18 `val Outfit = FontFamily(...)`; StashTypography uses SpaceGrotesk/Inter, which are `= Outfit` PASS
4. `./gradlew.bat assembleDebug --no-daemon -q` -> exit 0. APK copied to C:\Users\Diego\Downloads\DracariMusic-debug.apk (177249440 bytes). Screenshots of the five screens: NOT taken (no phone on adb); this part of check 4 is open.

## What is left
Install the APK on the phone and screenshot Home, Library, Search, Settings, Now playing into dev/evidence/I-001/. Unit tests were not run (gate runs them): ColorSchemeTest was edited to expect the ember idle accent; WordmarkInkTest only had a colour literal swapped. Other tests that assume a grey idle palette (ThemeAccentSwapTest and the AccentRoles sweep) may need updating; run `./gradlew.bat :core:ui:testDebugUnitTest`.

## Deferred
- Other-language strings still say "Stash" (only app_name was changed in all locales). Default: English only.
- English strings left as "Stash" on purpose: "Stash Mix(es)", "your Stash", "Stash on the web", the Support/donate/About/GitHub/Discord/community copy, play.stashfm.app, and the Spotify/record feature names. Reason: product features or links to the real Stash project, not the app name.
- The legacy PNG launcher mipmaps (pre-Android 8) are unchanged; minSdk is 26 so they are not used.
- Notification small icons, widget art and the web/desktop targets were not touched.
- Hard-coded accent colours elsewhere (recap card gradients, source brand colours, per-person colours) were left except the four old purple/cyan hexes.
- Whether to ship the Home title as the mark alone (the old "Stash" wordmark drawable was replaced by the mark) or add a "Dracari Music" word next to it is a design call.

## Diffs for files another item owns
None. (dev/DECISIONS.md showed as modified in the working tree before I committed; it is not mine and was not committed.)

## Model and driver
claude-sonnet-5-5, Claude Code (builder session; driver: orchestrator).
