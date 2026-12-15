# Good Utilities

> **Moved in 6.0.** Good Utilities now installs as `dev.alpish08.goodutilities`, a separate app from the old
> `com.tools.app`, so it won't update over it. Coming from 5.x: update to **5.1**, tap **Export** on its
> "Good Utilities has moved" card, install **6.0**, tap **Restore** on its Home card, then uninstall the old app.
> App lock, Shizuku setup, Quick panel tiles and widgets need turning on again. Obtainium users: add 6.0 as a new app.

A collection of everyday tools for Android, designed to look and feel like Samsung's own One UI 8.5 apps:
expanding titles, floating toolbar buttons, frosted menus and popups, a blurred bottom tab bar, floating
search pill that morphs into the search bar as the keyboard opens, compact One UI buttons, multi-select with
"All", a count chip and a floating action bar, Samsung's own four-dot loading animation, One UI sliders and switches,
predictive back, and full dark mode. Pressing a row works like Samsung's Settings: a rounded highlight inside the row
while its icon and text ease inwards (menu items a little more, like Clock's).

Pages keep to what you can tap: each tool's explanations (how it works, what's supported, notes) are in its
⋮ → Tips popup. Long-press an icon-only button to see its name.

Landscape works the way Samsung's apps do: a compact title bar and no status bar, content kept clear of the camera,
and the editors (Color picker, Image blur, Background remover, Icon maker, PDF editor, Compressor, Audio trimmer,
Random) with the picture on the left and their controls on the right.

Home lists every tool by category, over a soft colour wash. ⋮ → Color palette (Midnight, Amethyst, Lagoon, Moss,
Ember, Rosewood, Graphite or AMOLED) sets that wash, the app's accent colour (Midnight keeps Samsung's blue) and the app icon. The bottom tab bar (Media, Files, Images, Device, Misc) works as filters:
tap a tab to show only its tools, tap it again to see everything. Long-press a tool to pin it: pinned tools come first,
under "Pinned", in the order you pinned them. Search grows out of the tab bar itself into a
frosted bar above the keyboard.

Built for the Galaxy S24 Ultra (One UI 8.5, Android 16). It runs on Android 10 and newer (arm64).
In English, French and Turkish: it follows the phone's language, or pick one just for Good Utilities in
Settings › Apps › Good Utilities › Language.
Like it? [Support it on Ko-fi](https://ko-fi.com/Alpish08).

## Screenshots

<p align="center">
  <img src="screenshots/home.jpg" width="24%" alt="Home">
  <img src="screenshots/charge-limit.jpg" width="24%" alt="Charge limit">
  <img src="screenshots/battery-info.jpg" width="24%" alt="Battery info">
  <img src="screenshots/app-lock.jpg" width="24%" alt="App lock">
</p>

<p align="center">
  <img src="screenshots/music-downloader.jpg" width="24%" alt="Music downloader">
  <img src="screenshots/batch-rename.jpg" width="24%" alt="Batch rename">
  <img src="screenshots/document-reader.jpg" width="24%" alt="Document reader">
  <img src="screenshots/color-palette.jpg" width="24%" alt="Color palette">
</p>

## Tools

**Media**
- **Music downloader**: YouTube songs and playlists to MP3 with cover art and tags. Downloads in parallel and keeps running in the background. Paste a link (or share it from YouTube) and press Enter.
- **Video downloader**: YouTube, TikTok, Instagram, X, Reddit and more. Choose the quality, a format that plays everywhere (H.264 MP4), or audio only.
- **Audio merger**: join songs into one MP3 with a crossfade.
- **Audio trimmer**: cut a song without losing quality.

**Files**
- **Document reader** (One Reader): a fast PDF, Word, text and Markdown reader you can set as the default app. Search with highlights, text selection, pinch zoom, night mode, contents, password-protected PDFs, rotate to landscape, a frosted header and page indicator over the pages, and it remembers your page. Clear recents with the bin beside each one, or long-press to select several (with Undo); the files themselves stay.
- **Text editor**: open and edit any file as plain text, straight from My Files (.txt, .json, .cfg or an extension nothing else knows). Keeps the file's encoding and line endings, line numbers, search, undo/redo, wrap or scroll sideways, its own light or dark mode, and Markdown with a formatting bar and Preview.
- **PDF editor**: merge, split, reorder, rotate, sign, annotate and password-protect PDFs, or create a PDF from images. Drawing with the S Pen: 20 colours, 5 brush sizes, marker, eraser (or hold the pen's button), undo and redo, pinch zoom.
- **File converter**: images, documents, audio and video (PNG, JPG, WebP, PDF, DOCX, TXT, MP3, WAV, FLAC, M4A, MP4, WebM, GIF…).
- **Print**: prints straight to network printers over IPP (AirPrint / Mopria / IPP Everywhere) with a live preview, page picker, two-sided printing and toner levels. No system print screen involved.
- **Scan**: scans from Wi‑Fi printers and scanners (eSCL / AirScan / Mopria, or WSD like Windows' Scan app) to PDF or JPEG, from the glass or the document feeder.
- **Compressor**: shrink videos with the phone's hardware encoder (H.264 / HEVC), audio files (MP3 / AAC / Opus), and photos (smaller dimensions, a quality level, or a size limit for websites that reject large uploads).
- **Batch rename**: rename many files at once: add the same text before or after their names, number them in order (`Episode #`), or find and replace, with a preview, clash checks and Undo.
- **APK extractor**: save installed apps as APKs, merging split bundles into one installable file. Search apps from the bottom pill.

**Images**
- **Color picker**: sample any pixel from a photo and get HEX, RGB and a palette.
- **Image blur**: blur a whole photo or brush over faces and details.
- **Corner crop**: the camera's document-scan corner crop for photos you already took: it finds a tilted page or card, you drag its four corners onto the edges (with a magnifier) and it's saved flat and square. Virtual cards uses it for every card photo.
- **Background remover**: cut out people, pets and objects as transparent PNGs, on the device.
- **Icon maker**: put any logo on an installed icon pack's empty tile (its folder icon) for apps the pack doesn't cover. Remove a flat background or cut out the subject, make it white, round it into a circle, set the size and nudge the position; saves a PNG at the pack's own resolution.

**Device**
- **App lock**: lock apps with fingerprint or PIN (Authy and other apps that hide their windows from accessibility included). The cover fades in the moment you tap a locked app's icon, with only the fingerprint icon showing over it; the App lock page itself asks for your fingerprint or phone PIN.
- **Private DNS**: switch the system DNS provider, with a Quick Settings tile.
- **Charge limit**: custom battery protection and bypass charging (run straight from the charger), with a Quick Settings tile and Bypass on / off / toggle actions for Modes and Routines. **Auto bypass when hot** turns bypass on while plugged in once the battery reaches a chosen temperature and off again when it cools or you unplug, optionally skipping night charging (12 AM – 7:30 AM). **Turn off when unplugged** (on by default) switches bypass charging off when you unplug, so it can't be left on by accident.
- **Battery info**: Samsung's own battery health and lifetime cycle count (⋮ › Update figures reads them through Shizuku when you ask, since Android doesn't let apps read them), plus temperature and charging speed.
- **App cloner**: install a second copy of an app from its APK, beside the one you have, with its own data: it gets a new package and app name and is re-signed (e.g. an old Minecraft PE next to the latest Bedrock).

**Miscellaneous**
- **Card balance**: manage your expenses and track payments in exact cents. The balance and the entry row share one card: choose − or +, type an amount and an optional note, tap Log. The payment history shows the balance after each entry (expenses in red-orange, deposits in green); long-press to select several and delete them, with Undo. Several cards (one primary) with a quick switcher beside the balance, all kept on the phone.
- **Counter**: count anything (reps, sets, hours, glasses…) with big − and + buttons. Each counter has an optional name, a unit you type and an optional goal; long-press to select and delete, with Undo.
- **Virtual cards**: your IDs' front and back (driver's license, Social Security card…), Samsung Wallet style: swipe sideways between cards (with Wallet's own haptic tick) and down or up on one to turn it over that way; One UI's page dots, the card's name and the side showing sit underneath. It asks for your fingerprint or PIN every time, closes when the screen turns off or you leave the app, and blocks screenshots and the recent-apps preview. Photos and names are encrypted with a hardware-backed key, stored only in the app and kept out of backups. Add a card from your photos (a Front | Back switch over one photo slot, the name typed under it; each photo is straightened to the card's edges with Corner crop's editor) or share a photo to "Add to Virtual cards".
- **Briefs** (One Brief): your newsletters and articles from one Gmail label, as clean, readable pages, grouped into Today, Yesterday and Past; pull down to refresh. It opens in its own window. Each email is reformatted in One UI's type with real dark mode (or "Show in light" for newsletters made for white), with tracking pixels, repeated titles and "view in browser / unsubscribe / forwarded" clutter removed. Images stay off until you allow a sender. Adjustable text size, reading time, a contents list for long digests, short data tables (like market prices) kept on one line, read aloud, and the next brief at the end. It keeps the 80 newest emails by date and syncs over IMAP with a Gmail app password (kept encrypted) only while it's open: no background activity, no notifications. Opening a brief marks it read in Gmail; nothing else changes there.
- **Japanese reader**: reads Japanese on your screen (Quick Settings tile), in photos or the camera: furigana, word meanings (JMdict, offline), and sentence translation (on-device).
- **QR code**: turn a link or any text into a QR code. It's also in the share sheet.
- **Random**: numbers in any range, or roll dice (d4 to d20) with One UI animations.

**Widgets**
- **Tabs** (4×1): the app's tab bar on the home screen; each tab opens Good Utilities on it.
- **Card balance** (2×4): the primary card's balance and newest entries; − and + open the app ready to log.
- **Spacer**: an invisible, untappable widget of any size (1×1 and up) for keeping space empty.

Everything the app creates is saved in **Internal Storage/Good Utilities/** (Music, Videos, Audio, Pictures, Documents, APKs, Icons).
If the app ever crashes, About → ⓘ → Crash log keeps the details so they can be shared.

## Support

Good Utilities is free, with no ads and no accounts. If it's useful to you, you can buy me a coffee on
[Ko-fi](https://ko-fi.com/Alpish08) ☕. It goes toward new tools, widgets and landscape mode.

## Feedback

Found a bug or have an idea? Join the [Good Utilities Discord](https://discord.gg/SWw2ZNF95) (also in the app: About › Send feedback on Discord).

## Future plans

- **More One UI widgets**: new utility widgets drawn to match Samsung's own (Clock, Weather, Battery), for quick
  glances and one-tap actions from the home screen.
- **New everyday tools**: more small, focused utilities for things that otherwise need an ad-filled app from the store.
- **Foldables and tablets**: building on the landscape layouts for bigger screens.

## Changes

See [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

## Building

Requirements: Android Studio (its bundled JDK), Android SDK 37.

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

`./gradlew -Pbridge :app:assembleRelease` builds 5.1 instead, the last update for the old package name
(`com.tools.app`), which shows the "moved" card.

Release builds are signed with the key in `~/.good-utilities/release.p12`. Its password is read from the
macOS Keychain item "Good Utilities release key", or from the `GU_KEYSTORE_PASSWORD` environment variable.
Neither the key nor the password is in this repository. Without them, release builds fall back to the debug key,
and those can't be installed over the published app.

### Shizuku (no computer needed)

Charge limit, Private DNS and App lock need permissions Android only lets adb grant. Until they're granted, Home
shows a **Set up with Shizuku** card: start [Shizuku](https://shizuku.rikka.app/) (with Wireless debugging; Samsung's
Auto Blocker must be off), tap Set up and allow Good Utilities once. It grants `WRITE_SECURE_SETTINGS` and, on
Android 13+, lifts the restricted-setting block on App lock's accessibility service, then stops. Battery info's
⋮ › Update figures uses it the same way to read Samsung's battery health. Good Utilities never keeps Shizuku's
service running: each use starts a small helper that can only run those fixed commands
(`app/src/main/java/com/tools/app/shizuku/ShizukuShell.kt`) and ends it right after. The adb commands below still work.

### adb

`sync-battery.sh` copies Samsung's battery health (`mSavedBatteryAsoc`) and cycle count (`mSavedBatteryUsage` / 100)
from `adb shell dumpsys battery` into the Battery page. Android blocks regular apps from that service, so it has to
come over adb. Run it every few weeks; between syncs the app's own estimate is corrected using the gap measured at sync time.

Android 16 marks sideloaded apps as restricted and switches their accessibility service off after each
install. `enable-applock.sh` turns App lock back on over adb after reinstalling.

## Tech

Kotlin and Jetpack Compose with a custom One UI component library (`ui/Components.kt`, `ui/theme/OneUi.kt`).
Uses yt-dlp and FFmpeg (via youtubedl-android), Media3 Transformer, PdfBox-Android, ML Kit subject
segmentation, ZXing, ARSCLib, apksig and Haze (the blur behind the tab bar).

## Credit

The app icon is **drawer alt 01** from [OneDark 3D](https://play.google.com/store/apps/details?id=com.eatos.onedark3d) made by
**Eatos**. Eatos makes the best icon packs for One UI: every icon is drawn to sit perfectly next to
Samsung's own, with alternates for almost everything. The full collection is worth every cent, so check them out:

- [OneDark 3D](https://play.google.com/store/apps/details?id=com.eatos.onedark3d)
- [OnePro Dark](https://play.google.com/store/apps/details?id=com.eatos.onedarkpro)
- [OneLiquid](https://play.google.com/store/apps/details?id=com.eatos.oneliquidpro)
- [OneGlass](https://play.google.com/store/apps/details?id=com.eatos.oneglass)
- [OneGlass Dark](https://play.google.com/store/apps/details?id=com.eatos.onedarkglass)
- [OneColor GD](https://play.google.com/store/apps/details?id=com.eatos.onecolor.glassdark)
- [HuxOne](https://play.google.com/store/apps/details?id=com.eatos.huxone.black)

The icon belongs to Eatos and is not covered by this project's license.

## License

Proprietary. All rights reserved. See [LICENSE](LICENSE). Third-party libraries included in the app remain
under their own licenses.

Made by [Alpish08](https://github.com/Alpish08), built with Claude.
