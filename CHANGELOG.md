# Changelog

## 4.9 — 2026-12-09
- **Batch rename** (Files): rename many files at once. Add the same text before or after their names (e.g. "Muse - " in front of a whole album's .lrc lyrics), number them in order with # ("Frieren Episode #" → Episode 1, 2, 3…, optionally 01, 02…), or find and replace. Every new name is previewed above the old one, names that would clash or can't be used are flagged, extensions never change, and Undo puts the old names back.
- **App cloner** (Device): install a second copy of an app from its APK, beside the one you already have and with its own data. It gets a new package name and app name and is re-signed with Good Utilities' key, then Android's installer opens. Old apps made for Android 5 or older are marked for Android 6 on Android 14+, and APKs whose code the device can't run (32-bit only on 64-bit-only phones) are flagged before cloning.
- APK extractor: merged APKs of apps that support very old Android versions now sign correctly.
- Share PDFs or photos to **PDF editor**: it's in the share sheet beside Print. Shared PDFs open in it; shared photos go through Add images, each becoming a page of a new PDF (pick several in Gallery to merge them).
- Document reader, single page: the page is always centred on the whole screen and stays still as the bars show and hide (they lie over it), and in landscape it fills the screen's height (it stayed small, fitted between the bars).
- Fixed a crash when a share opened a popup straight away while Good Utilities wasn't running.

## 4.8.1 — 2026-12-05
- The top fade through the status bar starts a little lower: lists are fully gone over the status bar's top third (Home included).
- Virtual cards: the page indicator is plain round dots, the current card's brighter, instead of a stretched capsule.
- Document reader, single page: a zoomed page is sharp all the way to the screen's edges (it stayed blurry behind the bars, even with them hidden), and the page eases to the middle of the screen when the bars hide.
- Long ⋮ menus that scroll (the reader's, in landscape) fade at the top and bottom, like the popups.

## 4.8 — 2026-12-04
- Page titles: tools that open on a file picker (PDF editor and others) now fold their title like the rest of the app, Samsung's way: the big title fades as it drifts up while the small one fades in beside the back arrow.
- No pull-down title on tools with a picture above and controls below: Random, Color picker, Background remover, Image blur, Icon maker, Compressor, Audio merger and Audio trimmer, and PDF editor's page editor (so drawing can't pull it open).
- Icon maker scrolls like the other pages: its controls fade under the top and the gallery button floats on a chip.
- The top fade now runs up through the status bar, as in Samsung's apps (measured in Settings).
- Selection ticks are a solid grey, like Reminder's, instead of a cutout that showed the page behind see-through cards.
- PDF editor: Earlier / Later are now Move up / Move down. Audio trimmer's top button is the + Audio merger uses.

## 4.7 — 2026-12-04
- **Scan** (Files): scan from a Wi‑Fi printer or scanner, like Windows' Scan app, to a PDF or JPEGs. It finds scanners on its own, over eSCL (AirScan / Mopria) or Microsoft's WSD Scan (older Brother, Epson, Canon…), or add one by IP address. Pick the glass or the document feeder (every sheet in one go), colour or grayscale and the resolution; scan more pages, remove any, then save to Good Utilities/Documents/Scans (PDF) or Pictures/Scans (JPEG).
- Shizuku forks (thedjchi's, including stealth mode's renamed package) are now found: Good Utilities looks for Shizuku's API permission instead of the original package name (GitHub issue #2).
- Popups close when you tap anywhere outside them.
- App lock: the "N locked" count no longer includes apps you locked and later uninstalled (they stay locked if you reinstall them).
- Selection circles beside rows are Reminder's 20 dp; the floating All check uses the rows' tick size.
- File converter's icon is pink, so every tool in the Files tab has its own colour. Add printer by IP uses the popups' outlined text box.

## 4.6.3 — 2026-12-03
- Selection checks, like Samsung's Reminder: the tick is cut out of the blue disc (bolder and rounder), drawing itself left to right as the disc fades in and grows; unchecking retracts it right to left before the disc fades back into the outline.
- Popups: options press in (highlight and content together, like the bottom buttons), their highlights reach a little wider, and lists that scroll inside a popup (Paper size, Printers, Contents, Tips) fade at the top and bottom.

## 4.6.2 — 2026-12-03
- Home: ⋮ › **Tips** explains pinning (long-press a tool), how the tabs filter the list, and search.

## 4.6.1 — 2026-12-03
- About: the third button is now **Get updates on GitHub** (the latest release); the developers moved to the top of the ⓘ page, above Diagnostics and Open source. The name and the ⓘ are a little smaller, like Samsung Music's.

## 4.6 — 2026-12-03
- **Pinned tools**: on Home, long-press a tool to pin it. Pinned tools come first, under "Pinned", in the order you pinned them (they leave their own group there; the tabs still list everything). Long-press again to unpin.
- **About**, like Samsung's own apps: the icon, name and version, with Support me on Ko-fi, Send feedback on Discord and Get updates on GitHub at the bottom (side by side with the name in landscape). The ⓘ at the top opens Details: the crash log and the open-source credits.
- Section labels sit closer to their cards, as in Samsung's apps.
- Fixed: a short page that folds its title (Music downloader after a cold start, Developers) could show neither title, or leave the back button at the open position under a folded title.
- Selection mode: the All check is a little smaller over "All" and grows back on the floating chip, and the chip's count now matches the "N selected" title exactly.

## 4.5 — 2026-12-03
- **Color palette** (Home › ⋮, was Background): besides the Home background, the palette now colours the app's accent (switches, checks, blue text, buttons, sliders, dice) and the app icon. Midnight keeps Samsung's own blue.
- App icon: the OneDark 3D 9-dot icon, with its creator's permission, recoloured for each palette: Midnight blue, Amethyst violet, Lagoon teal, Moss green, Ember amber, Rosewood rose, Graphite gray. One UI Home swaps it when you change palettes (it may move to the end of the Apps screen).

## 4.4 — 2026-12-03
- **Feedback**: About › Feedback › Join the Discord, to report bugs and share ideas.
- Page titles fold like Samsung's own apps (recorded from Settings): the big title stays centred and fades as it drifts up, while the small title fades in beside the back arrow, on the row above the first card; scrolled further, it fades out where it is. Home keeps its big title that slides into the toolbar.
- Auto bypass when hot: if you turn bypass charging on yourself (the Now chip, the Quick panel tile, a routine) while Auto bypass has it on, it's yours: cooling down no longer turns it off. Auto bypass steps back until you next plug in, then works as before. (Reported on the Discord.)
- Tabs widget: a real preview in One UI Home's widget list (light or dark with the phone). Long-press the widget › Settings to hide the pill behind the tabs and pick Light, Dark or Follow system.
- Pages open with the title folded (pull down at the top for the big title, as before); Home keeps its big title. Short pages fold too.
- Scrolling, like Samsung Settings: scrolled down (buttons floating), a fling up stops at the folded title; swipe again, or keep your finger on the screen, to open the big title.

## 4.3.1 — 2026-12-02
- App lock: pulling down the notification panel or Quick settings no longer re-locks the app you're in (One UI Home opens a helper window along with the panel, which looked like going Home).

## 4.3 — 2026-12-02
- App lock in landscape: the locked app's icon and name sit in the middle; when the PIN pad opens they slide into the half away from the fingerprint sensor (left or right, whichever way the phone is turned), with "Enter your PIN" and the dots under them, and the keypad is centred in the other half (it used to be stacked over everything in the middle). "Use PIN" stays over Samsung's button in landscape too.
- App lock: "Tools PIN" is now just "PIN" (Set, Change and Remove PIN; Enter your PIN).
- About: no big title, not even by pulling down at the top (the app's own header is the title); the back button still floats once you scroll.

## 4.2 — 2026-12-01
- New: **Corner crop** (Images). The camera's document-scan corner crop, for photos you already took: it finds the page or card, you drag its four corners onto the edges (white dots that turn blue while held; a magnifier rides just above your finger, beside it near the top, and above Save image in landscape), and it's saved flat and square. Also in the share sheet as "Corner crop". **Auto** (top bar) finds the corners again; a photo that's already just the page keeps its edges instead of being cut inside its margins.
- Document reader: with nothing opened yet it's the same picker page as Print and Corner crop (a folded title and one Open file button); the list, with its Open file card on top, appears once there are recents or saved documents.
- Virtual cards: every photo you add, replace or share in goes through the same corner editor first, and comes out straightened to an ID card's proportions.
- Accessibility: the service is now listed as "Good Utilities" (was "Good Utilities app lock"), and its description says everything it's used for: App lock, Charge limit's plug-in / unplug checks, and Read Japanese's screenshot when you tap its tile.

## 4.1 — 2026-12-01
- About: Shizuku, which 4.0's no-computer setup and Update figures use, is credited under Open source.

## 4.0 — 2026-12-01
Shizuku: everything that needed a computer now works from the phone. With 3.5.1's "Turn off when unplugged" below.

- **Shizuku setup, no computer needed.** Until it's done, Home shows a "Set up with Shizuku" card. One tap grants what used to need adb: Charge limit's and Private DNS's protected settings, and (Android 13+) the restricted-setting block that kept App lock's service from being switched on. Shizuku is only needed for that moment: the app never keeps it running, and its helper can only run those fixed commands.
- Battery info: ⋮ › Update figures reads Samsung's exact health and lifetime cycles through Shizuku, on request only (replaces sync-battery.sh).

## 3.5.1 — 2026-11-30 (in 4.0)
- Charge limit: new "Turn off when unplugged" (on by default). Bypass charging (Now, the Quick panel tile, Routines) switches itself off the moment you unplug, so you can't forget it on and find the phone didn't charge next time. A fixed limit like 80% stays on. Like Auto bypass, it uses App lock's background service to notice the unplug.

## 3.5 — 2026-11-29
- About: same title rules as Print and the other pages that start folded: the small title (pull down to open it), and the back button floats once you scroll (3.4's fade-in title is gone). In landscape the app's icon, name and version sit on the left and the cards scroll on the right, like Compressor.
- Popups in landscape: a popup taller than the screen keeps its title and buttons and scrolls the middle (fading at the edges), like the ⋮ menus, instead of running off the top (e.g. Home › Background).
- Switches: no halo around the thumb when pressed (the thumb still shrinks).
- Home in landscape: the list's fade toward the tab bar is as short as the one at the top, so more rows stay readable on the short screen.

## 3.4 — 2026-11-29
- File converter: before you pick files it's the same picker page as Print and Color picker: a folded title that doesn't scroll and a single Choose files button (it had a Choose files row and a second Choose files button at the bottom).
- About: the app's header is the page's big title and scrolls away with the page; "About" fades into the toolbar once it's gone (no second pull-down title).
- Charge limit: one card instead of two. The battery card is gone; the limit card shows the current (mA) and temperature at its top right and the charging state (e.g. Bypass charging) at the bottom. The battery level is still on the Now chip.
- Switches press like Samsung Settings': holding a switch shrinks its thumb; holding its row highlights the row and shrinks its content. The On / Off card at the top of App lock, Private DNS and Charge limit gets the same row press.

## 3.3 — 2026-11-29
- Popups: the bottom buttons' press highlight is a little thinner, and the highlight and its label shrink together when pressed, like the ⋮ menu's items.
- Popups: the title sits as far from the top edge as from the left.

## 3.2 — 2026-11-29
- App lock: swiping back with One Hand Operation+ (and Edge lighting, People edge or clipboard edge popping up) no longer counts as leaving the app, so Instagram and WhatsApp stop re-locking when you back out of a chat.
- App lock: leaving WhatsApp for the Home screen no longer brings its lock page up over Home (its closing animation looked like it opening again).
- Switches play One UI Settings' switch vibration when they flip.
- App lock: the loading spinner sits in the middle of the page.

## 3.1 — 2026-11-28
Release of 3.0.1 – 3.0.3 (Counter, App lock fix, Charge limit "Now" hold, viewer and Random tidy-ups), plus:
- Document viewer: the copy popup is only as wide as its two buttons (each fits its label, with even gaps around the divider) and a little smaller.
- Long-pressing an icon button for its label, or a word in the document viewer to select it, plays the same short, sharp tick as the system back gesture.
- Landscape: popups (new counter, rename, confirmations…) are a fixed width in the middle of the screen instead of stretching across it.

## 3.0.3 — 2026-11-28
- Counter: opening a counter slides its page in like the app's other pages. − and + always count by one (no step chips), and the new / edit popup drops Step, with Value and Unit side by side at equal width.
- Random: No repeats is a check instead of a switch; a divider separates the number of dice from the dice types.

## 3.0.2 — 2026-11-28
- New: **Counter** (Misc). Count anything with big − and + buttons: an optional name, a unit you type yourself, a step (with ×5 and ×10 chips) and an optional goal. Long-press to select and delete, with Undo. In English, French and Turkish.
- App lock: the share sheet, photo and file pickers, permission prompts, Google sign-in, Samsung Pass, a link in a Chrome tab, the camera and the screenshot toolbar no longer count as leaving the app you're in, so "Immediately after leaving" stops re-locking apps like Instagram or WhatsApp mid-use (unless you've locked that helper itself).
- Charge limit: a "Now" hold (the Now chip, the Quick panel tile, Routines, Auto bypass) follows the battery: plugging in again holds it at the level you're at then, instead of charging back up to where it was first set.
- Random: the Min and Max boxes lose their ± buttons, and a divider separates How many from No repeats.

## 3.0.1 — 2026-11-28
- Document viewer: hiding and showing the header no longer shifts the page.
- Document viewer: the copy popup looks like the ⋮ menu (frosted, rounded, shadowed), sits centred above the word you pressed, and its two buttons share its width equally.
- Briefs: tap an article to hide the header and system bars for reading, as in the document viewer; tap again to bring them back.
- ⋮ menus have a stronger drop shadow.
- Selecting: "N selected" sits a little further from the All check.
- Landscape: a filtered Home tab's title scrolls away with the list; PDF editor's Open PDF / Create from images buttons keep their portrait width.

## 3.0 — 2026-11-28
- **French and Turkish.** Every page, menu, popup, notification and widget is translated (about 1,250 texts). The app follows the phone's language; on Android 13 and newer you can also pick a language just for Good Utilities in Settings › Apps › Good Utilities › Language.
- Counts read naturally in each language ("1 outil", "24 outils", "24 araç") instead of English plurals.
- Names (Good Utilities, One Reader, One Brief), folder names on storage and adb commands stay as they are. The Japanese reader's dictionary and translation are still English.

## 2.10 — 2026-11-28
Release of 2.9.22 – 2.9.25: landscape mode, label toasts and One UI guideline fixes.

## 2.9.25 — 2026-11-28
- Virtual cards in landscape: cards are sized to the screen's height (about 260 dp tall), so the whole card, the page dots and its name fit, with the neighbours peeking in at the sides. Add card's photo box gets the same limit. Portrait keeps Wallet's size.

## 2.9.24 — 2026-11-28
- Landscape for the editors: Color picker, Image blur, Background remover, Icon maker and the PDF editor show the picture (or pages) on the left and their controls card on the right, scrolling if needed, instead of a strip of picture above the card.
- Icon maker in landscape: "Choose logo" sits beside the icon-pack card (it was squashed into a line).

## 2.9.23 — 2026-11-28
Landscape, following Samsung's own apps and the One UI guidelines:
- Pages open with the compact title bar in landscape (no big title, which took over half the screen), and the status bar hides (swipe down to see it).
- Pages keep clear of the camera cutout and a side navigation bar; backgrounds still run edge to edge.
- The fades at the top and bottom of lists are half as long in landscape.
- Bottom buttons stay phone-width and centred instead of stretching across the screen.
- Random, Compressor and Audio trimmer put their result and their controls side by side, so nothing is squeezed under the button.

## 2.9.22 — 2026-11-27
From Samsung's One UI design guidelines:
- Long-press an icon-only button (back, search, ⋮, +, the recents bin…) and its name shows in a small card beside it, like a one-line ⋮ menu; it fades after 1.5 s, and touching anything else goes straight through.
- While selecting, the floating action bar only shows once something is selected; it slides away at zero.
- List titles stay on one line (the summary under them can be longer).

## 2.9.21 — 2026-11-27
- Documents › Recent: a bin beside each document (One UI's, as on the Home screen's Remove) takes it off the list in one tap, with Undo. Long-press to select several, with All and a floating Remove bar. Only the list is cleared; the files stay.
- Card balance's floating Delete uses the same One UI bin.

## 2.9.20 — 2026-11-27
- Home › Background lists the colours by name only, without the colour dots.

## 2.9.19 — 2026-11-27
- About: a Support card with "Buy me a coffee", opening Good Utilities' Ko-fi page.

## 2.9.18 — 2026-11-26
- Tools' explanations moved off their pages into **⋮ › Tips**, a frosted popup, so pages show only what you can tap: Music downloader (How it works), Video downloader (Supported, audio formats), File converter (What can be converted), Documents (Make it your default), App lock, APK extractor, Japanese reader (sharing, recognition, credits), Private DNS, Charge limit, Battery info, Card balance, Virtual cards, Briefs and QR code. Empty states, errors and setup steps stay on the page.

## 2.9.17 — 2026-11-26
- List rows' press highlight is rounded and sits 5 dp inside the row, like the ⋮ menu's items, clear of the card's edges and the dividers.

## 2.9.16 — 2026-11-26
- Every tappable list row in the app (tool pages, About, pickers…) gets Settings' press: the contents ease in to 99.2 % while the highlight fills the row.

## 2.9.15 — 2026-11-26
- Pressing works like Samsung's: the highlight fills the item while its contents ease inwards. Home's tool cards shrink slightly, like Settings' rows (99.2 %), and ⋮ menu items further, like Clock's (96 %).

## 2.9.14 — 2026-11-26
- Popups with side-by-side buttons (e.g. Delete | Cancel | Save): each press highlight stops 6 dp short of the dividers instead of touching them.

## 2.9.13 — 2026-11-25
- The floating action bar's buttons (e.g. Delete while selecting) have their icon and label centred: the gap above the icon now matches the gap under the label.

## 2.9.12 — 2026-11-25
- Reverted 2.9.10 and 2.9.11: the tab bar has its earlier colour, glow and outline back, and the frosted pills blur what's behind them in colour again.

## 2.9.11 — 2026-11-25
- The frosted pills (tab bar, search, selection actions) blur what's behind them in grey, so coloured icons sliding underneath no longer tint them magenta.

## 2.9.10 — 2026-11-25
- Tab bar: no outline, and Gallery's colours over a black page (36 at the ends, 40 in the middle, the highlight 66). The search pills keep their outline; Home's search morph starts in the tab bar's colour and blends into the search bar's.

## 2.9.9 — 2026-11-25
- Card balance: the balance and the entry row share one card, under a divider like a list's rows.
- The Log button is as wide as the − and + pair, so the amount box sits centred between them.

## 2.9.8 — 2026-11-25
- Virtual cards blocks screenshots, screen recording and the recent-apps preview.
- Selecting: once the list scrolls, the floating chip shows the count beside the All check (Reminder's "○ 2").
- Tab bar: icons and labels sit 2 dp lower, so the space above the icons matches the space under the labels.

## 2.9.7 — 2026-11-25
- Virtual cards › Add card: Save sits beside the card name, on its line, so it's in reach without scrolling.

## 2.9.6 — 2026-11-25
- The tab bar is Gallery's height: 58 dp with a 50 dp highlight, 4 dp in all round (it was 2 dp thinner). Home's search morph and the selection action bar match it.
- Virtual cards › Add card: Front | Back switch (like the Compressor's) over one photo slot for the chosen side; the add-photo icon's "+" sits at the picture's top-right corner.

## 2.9.5 — 2026-11-25
- Virtual cards › Add card: the name is typed under the front photo, centred and bold over a short line, just where the cards page shows it.
- The add-photo icon is the Images tab's filled picture with a "+" at its corner.

## 2.9.4 — 2026-11-25
- Virtual cards: under the cards, One UI's page indicator (the current card a capsule), then the card's name and which side is showing, in place of Wallet's panel.
- The photo slots use a One UI-style add-photo icon (the Gallery picture with a "+").

## 2.9.3 — 2026-11-25
- ID cards is now **Virtual cards**.
- Cards turn over the way you swipe: down and the top comes towards you, up and the bottom does. No tap to flip, and no hint text.
- Cards match Samsung Wallet's: 336 × 209 dp, 38 dp from the screen edges, ~12 dp corners, with the name panel 6 dp in from the sides.

## 2.9.2 — 2026-11-25
- ID cards: just the swipeable cards (no All tab or card page). Swipe down on a card (or tap) to turn it over; the ⋮ menu (rename, replace, add or remove the back, delete) acts on the card in view. Cards have a thin grey outline, and switching cards plays Samsung Wallet's own haptic tick.
- Selecting: on the floating chip the "All" circle sits in the chip's exact centre; the floating Delete button's press highlight clears the pill's edge by 4 dp all round.

## 2.9.1 — 2026-11-25
- Selecting: the check pops in (the blue fills out from the centre with a slight bounce, the tick scales in) and each row's text slides over to make room; "All" sits over the rows' checks.
- ID cards: Samsung Wallet's layout. Quick access (one card at a time with its neighbours peeking in, swipe between them, its name on a panel underneath) and All (the stack), switched from a bottom tab bar; the card page has a compact top bar with the card just under it, and an info card.

## 2.9 — 2026-11-25
- New: **ID cards** (Misc). Keep a copy of your IDs' front and back, Samsung Wallet style. It asks for your fingerprint or PIN every time it opens, and closes when the screen turns off or you leave the app. Photos and names are encrypted with a hardware-backed key, stored only in the app, and kept out of backups. Add a card from your photos, or share a photo to "Add to ID cards"; tap or swipe to flip it.
- Multi-select, My Files / Reminder style: long-press a payment in Card balance to select, "All" and Cancel at the top, Delete in a floating bar, with Undo.

## 2.8.18 — 2026-11-24
- Files tab: Compressor's icon is purple and APK extractor's is Android green, so Print, Compressor and APK extractor are no longer three blues in a row.

## 2.8.17 — 2026-11-24
- The ⋮ icon matches Samsung's own (Reminder, Clock): 11 px dots, 21.5 px apart on the S24 Ultra.
- The separate windows are named One Brief (Briefs) and One Reader (Document reader), in recent apps and "Open with".

## 2.8.16 — 2026-11-24
- The ⋮ icon is 15 % smaller, in proportion with the other toolbar icons.

## 2.8.15 — 2026-11-23
- Their own windows are named like their pages: One Mail is now Briefs, One Viewer is now Document Viewer.

## 2.8.14 — 2026-11-23
- Text boxes and unselected buttons inside popups are see-through with just their outline.

## 2.8.13 — 2026-11-23
- Popups are a step darker than their text boxes (#282828 in dark mode), at the same opacity and blur.

## 2.8.12 — 2026-11-23
- Popups are a little more opaque (88 % in dark mode, 90 % in light), closer to their text boxes' grey with the blur still visible.

## 2.8.11 — 2026-11-23
- Popups use their text boxes' grey as their base colour (same see-through alpha and blur as before).

## 2.8.10 — 2026-11-23
- Popups with text boxes rise whole above the keyboard (title, fields and buttons), instead of only the focused box being scrolled into view with the rest of the popup under the keyboard.

## 2.8.9 — 2026-11-23
- The bottom "Search" pill (App lock, APK extractor, song picker) morphs into the full search bar: it widens while rising with the keyboard, and rides back down on top of it into the pill when closing.
- Home: search morphs the tab pill itself into the search bar the same way; the tabs fade out (riding up with it) as the search field fades in, and back again on closing.

## 2.8.8 — 2026-11-22
- Briefs: tapping a pill or link no longer flashes a blue rectangle; pills brighten slightly while pressed.

## 2.8.7 — 2026-11-22
- Briefs: the "Reading aloud · Stop" pill is frosted like the header and the Next pill.

## 2.8.6 — 2026-11-22
- Briefs: the sync button turns once when pressed.
- Briefs: no emoji anywhere: list, header, article title and text, and read-aloud.
- Briefs: the "Next: …" pill at the end of an article has the header's frosted grey and blur.

## 2.8.5 — 2026-11-22
- Briefs: the refresh button shows the same loading animation as pull to refresh.

## 2.8.4 — 2026-11-22
- Briefs: pull down to refresh, with Samsung's four-dot loading animation just below the back and ⋮ buttons, over the first cards.

## 2.8.3 — 2026-11-22
- Tab bar: the selected highlight is centred on its tab to the pixel, with an even 4 dp gap on every side (it used to drift left toward Misc).
- Briefs: the list is grouped into three cards (Today, Yesterday and Past, with dates on past briefs).
- Briefs: the header keeps its dark frosted look over a page shown in light, like the PDF viewer over white pages.

## 2.8.2 — 2026-11-22
- Briefs keeps the 80 newest emails by date. Before, labelling a batch of old newsletters could push recent ones out.
- Briefs list: titles without emoji, aligned left; the unread dot moved to the right.
- Briefs: "Show in light" in the ⋮ menu for newsletters made for a white background.
- Briefs drops more clutter: the newsletter's own copy of the subject, "read in browser", "someone forwarded you this", "subscribe to this newsletter".
- Card balance: expenses in the payment history are red-orange with their minus sign.
- Home: the title stays pinned inside individual tabs; only the all-tools view scrolls it away.
- Japanese reader's icon is pink; Briefs' icon is red.

## 2.8.1 — 2026-11-22
- Samsung's own loading animation (four gradient dots that spin, gather and spread), rebuilt from One UI's timings and curves.
- Briefs moved to Misc, APK extractor to Files. Briefs has no separate launcher icon; it shows as "One Mail" in recent apps.
- Good Reader is now One Viewer.
- Briefs: frosted header like the PDF reader; Contents and Text size moved into the ⋮ menu; the progress bar is gone.
- Briefs fixes: briefs no longer open blank after changing the label; "Show images" works on the first tap; small data tables stay on one line.
- Tabs get the bottom fade like the all-tools view.
- The Change label box matches the other popups' text boxes.

## 2.8 — 2026-11-22
- New: **Briefs**. Your Gmail newsletters and articles from one label as clean, readable One UI pages. It syncs only while it's open, and opening a brief marks it read in Gmail.

## 2.7.12 – 2.7.21 — 2026-11-20 to 21
- New app icon: "drawer alt 01" from OneDark 3D by Eatos.
- Home background colours: Midnight, Amethyst, Lagoon, Moss, Ember, Rosewood and Graphite.
- My Files' floating search pill on App lock, APK extractor and the song picker. It opens a frosted search bar above the keyboard, matching Home's.
- One UI-sized (44 dp) buttons. Link cards are smaller with white labels: paste from the field's icon and press Enter to fetch.
- Card balance: new layout with a quick card switcher, one entry row and a roomier note box. The text now talks about tracking expenses and payments.
- PDF reader: smaller page indicator with the header's frost.
- Popup buttons: a lone button gets a narrow centred press highlight; side-by-side buttons highlight their full width.

## 2.7 – 2.7.11 — 2026-11-20
- The tab bar became toggles (tap a tab for its tools, tap again for all), with a blurred, shadowed tab pill.
- Floating, shadowed toolbar buttons on the all-tools Home.
- Photo compression in the Compressor.
- PDF reader: rotate to landscape and a frosted header.
- The menus' frosted look for floating buttons, popups and the page indicator; white popup buttons.
- App lock locks apps that hide their windows from accessibility (e.g. Authy). Locking the phone on the App lock page backs out of it.
- One UI spinners and progress bars; the title fold snaps correctly again.

## 2.6 — 2026-11-20
- New: **Card balance**, with the 2×4 widget. Battery moved to Device as **Battery info**.

## 2.5 — 2026-11-18
- New: **Tabs widget** (4×1), the app's tab bar on the home screen.

## 2.4 — 2026-11-16
- New: **Icon maker**. Put any logo on your icon pack's empty tile.

## 2.3 — 2026-11-16
- **Auto bypass when hot** (Charge limit): bypass charging turns on at a chosen battery temperature while plugged in, with an optional night skip.
- Ending bypass restores each Battery protection value it changed.

## 2.2 — 2026-11-13 to 15
- Labelled One UI tab bar, tuned to match Clock and My Files.
- Crash log in About. PDF drawing is S Pen only.
- Bypass actions in Modes and Routines return to the app you were in; the Quick Settings tile shows the same toasts.

## 2.1 — 2026-11-13
- Single-page zoom in the PDF reader; create PDFs from images and draw on them.

## 2.0 — 2026-11-13
- One UI 8.5 redesign.
