# Bink OS Changelog

Bink OS releases use `bink-vX.Y.Z` tags. Historical Bink OS release notes are available on [GitHub Releases](https://github.com/MercShen/BinkOS/releases).

## v0.3.0 — 2026-12-01

### Home and app drawer
- Home favourites stop shifting sideways when the D-pad moves onto them, and the focus block is no longer clipped where the list meets the screen edge. The label used to gain side padding the moment a row was selected while the block also expanded outward, so the letters jumped by one padding every time focus arrived.
- The app drawer no longer cuts off the last row of a page: the row height was estimated a little short, and a cached value kept the wrong count even after the font size changed.
- The A-Z sidebar lists only letters that actually have apps, instead of leaving dead entries you could press for an empty list. It also stops lighting a letter before you enter it; moving the cursor filters the list straight away without the centre key; a letter picked by touch keeps its highlight; mixing touch and keys leaves a single marker; and coming back to the sidebar puts the cursor on the letter you are already filtered to rather than jumping to the top.
- The widget picker keeps its app and widget counts readable while a row holds focus; they used to invert into the highlight and disappear.

### Settings and edit panels
- Settings pages turn real pages: each page is packed a whole row at a time, a section header never ends up alone on a page, and the focus block hugs the text instead of the full row box. The pages no longer report an extra empty page at the end.
- Every edit panel switches tabs on Left/Right immediately, without pressing the centre key first, and the focus block travels with the selected pill; Up/Down still walks only the list below. Panels whose page holds a horizontal card row keep Left/Right for those cards.
- Paged card rows flip pages with the D-pad: Right on the last card opens the next page and puts the focus block on its first card, Left on the first card goes back and lands on the previous page's last card. This covers the icon style row and the badge-indicator and shortcut-icon pickers.
- Pressing Back or Escape in a picker opened from a settings row returns to the panel you came from, with the same tab, instead of closing every sheet at once.

### Wallpapers
- Custom wallpapers now carry a permanent trash button in the corner of the preview. Press it — tap it or move the D-pad onto it and press the centre key — and a confirmation asks before the entry leaves the gallery; the image file on the device is never touched. Previously the only way to reach removal was a long press on the preview, which no keyboard can do, and the button stayed hidden until you did it right. The centre key still applies the selected wallpaper directly.

### Keyboard
- Settings pages answer the Up key now. Compose only ever hands out initial focus when you move *forward* through a list, so entering a settings page and pressing Up did literally nothing — measured as zero pixels changing — while Down put the bar on the first row. Up from that state now puts the selection bar on the last item of the page, and Down on an untouched page still lands on the first item as before. Touch is unchanged on purpose: tapping a settings row has never left a selection bar behind, and this feature does not start one — the page grabs no focus until a key is pressed, so a phone with no keyboard sees exactly what it saw before.
- Page Up and Page Down can now be re-mapped per device. Settings → Extras gains *Previous page key* and *Next page key*: open the picker and press any key to add it, alongside the Page keys that keep working either way. This is the real answer to devices whose side keys are configured to send something other than page or volume codes — instead of guessing per vendor, Bink OS now reads whatever the key actually sends. Guarded so it cannot hurt: activation and back keys (Center, Enter, Back, Home, Escape, Menu, Delete) are refused with a reason, keys that already have a job (D-pad, volume) ask for a second press to confirm, Back cancels, and *Reset page keys* puts it back. A bound key pages everywhere a page key pages — home, the drawer, Recents, the Hub, the Tray, Letters, the settings pages, the paged pickers and the guides — because the mapping is resolved once at the top of key dispatch rather than screen by screen.
- Page Up and Page Down now turn pages everywhere that has pages: the settings pages, the paged pickers (multi-select lists, badge style, shortcut icon, icon style, theme apply scope, widget app list), the first-run guide and the in-app guide. Those surfaces only ever responded to a horizontal drag, which matters on devices whose side keys are configured to send page keys instead of volume — and unlike the volume keys, page keys have nothing else to do, so they are honoured without a switch. The settings header takes the same keys as the list below it: it steals focus when a page opens, and without that the keys would look dead until you pressed the D-pad once.

### Onboarding
- The first-run guide answers the Back key again: it goes to the previous page instead of doing nothing, and it still refuses to step past the first page, so the guide cannot be exited by accident. While the guide was up every key was swallowed, which left a keypad phone no way back except D-pading to the on-screen Back button.

### Notifications
- The Hub and the Tray keep their place. Unlocking the phone re-reports the status and navigation bars a moment later, which used to change how many notifications fit on a page and threw the list back to the first page - with a finger down that reads as the screen jerking, and the item you tapped is no longer the one you saw. Small height changes are now ignored, and when the page count really does change you stay on the notification you were looking at instead of the top of the list.
- Volume-key paging now works in the Hub and the Simple Tray, not only on the home screen, the app drawer and Letters — those two screens silently dropped it. With the switch off, or while music is playing, the volume keys keep doing what volume keys do.
- Keyboard users can dismiss one notification on the Hub and in the Simple Tray: `Del`, the menu key and `1` clear the **highlighted** notification and `3` opens it. Those keys were wired through a side channel that no longer reached either screen — measured with injected keypad events, they did nothing at all — and the code behind them aimed at the first row of the page instead of the selection. Ongoing and media notifications stay protected by the same check the row's ✕ uses. The long-press-`Del`-to-clear-all shortcut went away with that dead path; clearing a category still happens from the Clear All row.
- The "Hide system notifications" switch now also hides clearable notifications sent by system apps, not just the ones that cannot be dismissed: OEM alerts like DuraSpeed's "apps were restricted" message disappear from the Hub, Tray, the home count and Letters while the switch is on. The system notification shade is left completely alone — those notifications still show there and can still be dismissed as usual. Calls are never hidden, and third-party app notifications are unaffected.

### Development
- The debug automation `status` now also reports whether a sheet is covering the screen, whether the short-swipe zone editor is open, whether the app is on the first-run guide, whether the window holds focus, and the real values of the volume-key paging and notification-access settings — so a scripted check can prove the screen it is testing is the screen it asked for. Add `volume_keys_on/off` to toggle volume-key paging without tapping through Settings. `docs/automation-entry.md` gains a keyboard-probing section (keycode table, which judgements are trustworthy, how to seed notifications); `docs/testing-playbook.md` records the measured keyboard/T9 reachability baseline and its known gaps.

### E-ink
- Entering Settings could freeze the whole launcher, and never come back. On devices whose touch stream can report a press that never lifts, the reverse long-swipe close detector was running on screens that never asked for it, and each pass re-entered immediately — measured at 92% of a core for over three minutes. It now only starts on a screen whose open gesture is actually bound to a swipe direction, which is what its own contract always said: screens without that binding run no pointer loop at all, and screens with it still read the direction live so a swipe is never lost mid-gesture.
- Page-turn wipes no longer pile up on each other. While you drag across pages, the old throttle let a new animation start before the previous one had landed, so the panel was handed a fresh direction mid-commit and the screen slid out of step with your finger — measured on B651 as the animation window being armed 14% of the time under continuous paging. Now one wipe plays per gesture and the rest stay quiet until you stop; slow, deliberate page turning still animates every single time.
- Smart Refresh Mode now gives the refresh mode back. Switching it on remembers whichever refresh mode Bink OS had at that moment, works from Regal while it is on, and drops to Extreme while you drag; switching it off restores the mode you were on before. It used to leave the package on Regal permanently: the read meant to know the previous mode never worked (the vendor policy object exposes `getRefreshMode()`, not a `refreshMode` field), and the code wrote Regal anyway on every launch. If the current mode cannot be read the switch now refuses to turn on, rather than making the device hard to restore; turning it off no longer overwrites a mode you changed yourself in the vendor menu, and no longer strands the app in Extreme if you switch it off mid-drag.
- The short-swipe area editor gained −/+ rows for both boundaries, 8dp a step, so the area can be set precisely instead of only by dragging a handle. Keypad-only phones never need this screen at all — a short swipe is a touch gesture, and there is none — so the defaults are left as the answer there; the steppers are for devices that have both.
- Every Directional wipe (opening a screen, closing it, home paging) now holds its animation window for 350 ms instead of 280 ms, so the wipe shows up reliably when leaving the app drawer with the edge-back gesture. On-device HAL logs show the panel's next Regal full refresh can arrive only after the previous panel commit finishes, which the old window sometimes missed; 300 ms already dropped wipes again, and 325 ms still leaked occasionally in daily use, so 350 ms is now the shortest stable window.

### Compatibility
- Package: `app.binkos`; version name `0.3.0`, version code `13`.
- Android 8.0+ (API 26); Bigme-specific integration requires supported vendor APIs.
- Signed with the existing Bink OS release key; install over an earlier signed release without uninstalling.

## v0.2.9 — 2026-11-24

### Updates
- Add Settings → Support → Check for Update: the app asks GitHub Releases for the latest version, says whether one is available, and — when there is — offers a sheet that opens the release page in the browser. Bink OS still never downloads or installs an APK itself, so it needs no install permission; the only new permission is internet access, used for that single request. Any failure (offline, GitHub unreachable, unexpected reply) becomes "Couldn't check for updates. Tap to retry." instead of an error dialog, and the app version row stays as a way into App info.

### E-ink
- Refresh animation no longer writes the vendor's per-app animation setting: the Ripple style now uses the same temporary window as Directional (10 on open, 9 on close, 800 ms), so the E-ink center's own "animation for this app" value is left untouched and a stale value can no longer animate unrelated refreshes.
- Coming back to Home from another app keeps the vendor's full refresh plain in both styles: Ripple no longer adds a close animation to that refresh (Directional never did).
- Widen the direction-animation hold window from 100 ms to 280 ms (the Home screen is rebuilt on the way back from the app drawer and its first frame could miss a shorter window) and trim the trigger throttle from 500 ms to 300 ms so consecutive transitions still animate.

### Development
- Debug builds can force the vendor e-ink switches on devices without vendor firmware (`--es dest vendor_switches_on/off`); the flag is ignored by release builds.
- Add a `language` automation entry so tests can switch the app language without tapping the picker.

## v0.2.8 — 2026-11-18

### Language
- Fix the crash when switching the app language on Android 13+ (`IllegalStateException: Can't change activity type once set … activityType=home`). The platform per-app language API relaunches this app as the home task, and on the vendor Android 14 build that relaunch throws inside the system window manager before the choice is even stored. The app now keeps the choice in its own preference and applies it when the interface is rebuilt, so switching takes effect immediately, survives a restart, and never calls the system locale service on Android 13+.

### E-ink
- Short-swipe zone: first install now leaves the bottom 48dp clear (system gesture bar / navigation bar), so pulling the bottom handle no longer triggers the system back-to-home gesture; users can still drag it to 0.
- Vendor switches (full refresh, refresh animation, Smart Refresh Mode) and their guides only appear when the device actually exposes the vendor e-ink API; devices without it no longer show dead toggles or demos. Capabilities now live behind one `EinkCapabilities` seam so a second vendor can plug in without touching the UI.
- Add "Smart Refresh Mode" (Settings → Extras and the vendor page of onboarding, off by default): edit mode and the short-swipe zone editor temporarily switch this app to Extreme (179) and go back to Regal (180) when they close, so dragging feels responsive while page-turn animations still work elsewhere. Panel sheets stay on Regal: many are tap-only lists, and every waveform switch costs one vendor policy apply that looks like a full refresh. Turning it on for the first time shows a short guide.
- Rename "System Full Refresh (Bigme)" to "System Full Refresh".
- Tighten the direction animation hold window from 500 ms to 100 ms: on-device logs show the redraw happens within the same frame, and a shorter window keeps clock and badge refreshes from picking up the animation.
- Ripple refresh animation now covers every transition except home paging: entering a screen sends 10, going back or returning home sends 9, decided from the navigation stack rather than from long-swipe bindings, so screens without a gesture entry (wallpaper, guide, …) animate too. Falling back to a Directional wipe when the vendor call fails is gone.
- Returning to Home no longer plays a Directional page turn when the home page auto-resets: the auto-reset is not a user page turn, so it no longer animates (a Ripple close plays instead when coming back from another app).
- Home paging clears any lingering Ripple style first, so paging stays Directional in Ripple mode.

### Notifications, Tray and Hub
- Add an Advanced section at the bottom of Settings → Notifications with a single "Hide System Notification" switch (off by default): ongoing / no-clear notifications posted by system apps (NFC, USB debugging and the like) no longer appear in Hub, Tray or the unread count. Calls are never hidden, and third-party ongoing notifications are kept. The system notification shade is untouched.
- Remove the separate "enable Letters" master switch; the Letters action and shortcut are always available, so binding a gesture is enough.
- Keep ongoing-call notifications out of Hub (Tray still shows them, and neither the Tray counter nor Home count includes them); missed calls stay in Hub and land under the Calls tab, detected by category or by the default dialer package.
- Localize the call status line (ongoing / calling / missed) when the dialer's own text is empty or one of the known English phrases; any other wording is shown as-is.
- Move notification category fallback text (New message, Media playing, …) into string resources so it follows the app language.
- Drop 窗口/"Window" from the Letters strings so the product name stays as-is.

## v0.2.7 — 2026-11-17

### E-ink and onboarding
- Add the Ripple page-turn style alongside Directional; Ripple uses the vendor open/close circular animation.
- Give refresh animation its own switch and conditional style row in onboarding and Settings → Extras. Animation is off by default and the style is Directional by default; changing the style applies immediately.
- Show the refresh-animation demo only on the first enable, shared across onboarding and Settings; the Regal/HD256 notice now includes looping Directional and Ripple previews with localized labels.
- Align the onboarding vendor page typography and left edges with the Settings pages; update first-run guide and gesture copy.
- Default Bink OS edge-swipe back to off to avoid a second back action on top of Android gesture navigation.

### Notifications, Tray and Hub
- Add per-row dismiss buttons in Tray and Hub for dismissible notifications; keep ongoing / no-clear notifications non-dismissible.
- Exclude media/transport notifications from Home and Tray message counts while retaining the Tray media card.
- Let Hub switch category tabs with a horizontal swipe anywhere on the page (48dp, or a fast short flick); horizontal and vertical swipes now share one dominant-axis judgment (`ui/compose/AxisSwipeGestures.kt`), so diagonal short swipes no longer turn pages. Per-notification deletion uses the row X button, not a row swipe.
- Pin the Hub “clear all” row to the midpoint between the full notification frame and screen bottom. The reference row height is measured once and persisted, so paging, notification changes and process restarts no longer move it.
- Align Hub/Tray page dots between the message frame and screen edge, and close Tray/Hub on reverse long swipe only when the corresponding open gesture is bound.

### Reliability and development
- Harden settings and notification edge cases accumulated since 0.2.6.
- Add debug-only replay of one-time guide overlays and direct onboarding page navigation, with contract tests and automation documentation.
- Normalize product naming to “Bink OS” in in-app copy (notification access, edge-swipe back) and documentation, and rename the Gradle project accordingly; no behavior change.
- Remove the upstream author’s donation entries from the About page; credits, license and community links stay.

### Compatibility
- Package: `app.binkos`; version name `0.2.7`, version code `10`.
- Android 8.0+ (API 26); Bigme-specific integration requires supported vendor APIs.
- Signed with the existing Bink OS release key; install over an earlier signed release without uninstalling.

## v0.2.6 — 2026-11-15

### E-ink UI and editing
- Searchable, height-aware paged app selection in the widget picker; swap widgets without reopening a second sheet. A selected app's widget previews remain scrollable.
- Paged multi-choice, badge-indicator and shortcut-icon pickers, with localized labels and real app icons.
- Clearer edit-panel titles, tab hints and widget navigation; remove the retired remembered-widget-app preference.
- Consistent page indicators across Home, Simple Tray and Hub: enlarged current dot, shared shape rules, measured positioning and configurable margins.
- Separate Simple Tray and Hub options and page their notification lists; keep notification page counts stable while refreshing.
- Remove ripple/hover state layers for e-ink and fix sheet sizing, scroll interception, dismissal and nested-sheet transitions.

### Reliability and performance
- Validate ZIP backups before applying them; stage restored files and preferences with rollback on failure, archive limits and unsafe-path checks.
- Serialize/coalesce notification persistence, bound saved history and reduce unnecessary main-thread work.
- Cache widget previews and font-file parsing; coordinate app refreshes so stale work does not overwrite newer requests.
- Fix receiver registration cleanup, preserve flashlight state during ordinary refresh and align clock ticks to minute boundaries.
- Harden pinned-shortcut validation and cleanup.

### Development and repository
- Debug-only automation has validated parameters, explicit write confirmation, request IDs and structured results; release builds reject test automation.
- Add guarded backup probes, reliable PowerShell HOME/automation helpers, fake-adb regressions and JVM regression coverage.
- Run Android and Windows-tool checks on the `binkos` branch.
- Remove the unrelated upstream website, store/Fastlane metadata, funding configuration, unused distribution artwork/wallpaper copies and tracked OS/editor clutter.
- Keep GPL-3.0, upstream attribution, bundled font licensing, runtime assets and Bink OS development documentation. Formal releases use locally signed APKs and GitHub Releases, not the retired upstream tag workflow.

### Compatibility
- Package: `app.binkos`; version name `0.2.6`, version code `9`.
- Android 8.0+ (API 26); Bigme-specific integration requires supported vendor APIs.
- Signed with the existing Bink OS release key; install over an earlier signed release without uninstalling.

## Earlier history

- [Bink OS releases](https://github.com/MercShen/BinkOS/releases)
- [Upstream inkOS history](https://github.com/gezimos/inkOS/blob/main/CHANGELOG.md) — upstream versions are not Bink OS version numbers.

Bink OS remains a GPL-3.0 derivative of [inkOS](https://github.com/gezimos/inkOS) by gezimos, itself descended from mLauncher / oLauncher.
