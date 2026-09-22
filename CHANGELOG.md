# Changelog

All notable changes to this project are recorded here.

Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versioning
follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Added
- **Seamless Pro: four timelines and two navigation bars, unlocked once.** The app stays
  free and has no advertising in it. What is paid for is decoration and nothing else: the
  *Neumorphic Blue*, *Red Hairline*, *Immersive Yellow* and *Film strip* timelines, and the
  frosted glass and accent island navigation bars. The waveform and thread timelines and
  liquid glass stay free, as does every other thing the app does — playback, the feed,
  subtitles, locking, backup, all of it. One payment through Google Play, no subscription.
- **Both styles are now chosen from previews rather than from a list of names.** Each row in
  the timeline picker is a real bar drawing a real position, and each row in the navigation
  picker is a real capsule over a wall it can blur, because two of those three styles are
  views *of* something and a flat picture of them is a picture of a grey pill. The paid ones
  are shown the same as the rest with a small mark: what is being sold is a look, and the
  only honest way to sell a look is to show it.

### Changed
- **The timeline draws in the theme's ink when it is not over a film.** Its neutral parts — the
  played stroke, the rail, the buffered edge, the timestamps — were white, which is right over a
  picture and a ghost on a Settings card in light mode: the waveform was barely there and the
  thread looked switched off. The bar now knows what it is standing on, and on a surface it takes
  graphite in light and white in dark from colours authored per theme rather than the same white
  at a lower opacity. The styles that carry their own identity keep it in both: blue stays blue,
  red stays red, amber stays amber, and the film strip stays dark, one shade less harsh on paper.
- **The style pickers are quieter and the specimens are bigger.** One card, one stage, no glow:
  the timeline gets half again the height it has in the player so the thread's hill and the film's
  sprockets can be seen, the navigation preview's backdrop is neutral and identical in all three
  rows so the comparison is between capsules rather than between backgrounds, and the tabs in each
  preview still work — tapping one shows that style's own motion, which is the part no still
  picture can sell. Paid rows are drawn in full, never dimmed, and marked with a small badge that
  disappears once there is nothing left to buy.

- **The F-Droid build has none of it.** Google's billing library is closed source, so the
  project now builds in two flavours: *play*, which contains it, and *foss*, which does not
  and has every style unlocked — there is no way to pay there and no reason to withhold
  decoration from the people who chose the build with no Google code in it.

## [0.3.0] — 2026-09-15

### Added
- **About Seamless is a page of its own.** The last row in Settings opens the story behind the
  app, in its developer's words, on a quiet full-screen page — near black in dark mode, a soft
  paper in light — signed, and closed with a single line at its foot. One close button, top
  left, in the players' shape.
- **Share from the Shorts feed.** A Share button sits beside the heart and hands the clip to
  whatever you pick — a chat, a mail, a drive — the same way the ordinary player's menu does.
  The file itself goes, with a read grant; nothing is copied or uploaded by Seamless.
- **Six timelines, chosen in Settings, and transport buttons dressed to match.** The waveform
  is unchanged and stays the default. Beside it: *Thread*, a hairline that lifts into a hill
  under the play position and reacts when you touch it; *Neumorphic Blue*, a track pressed into the
  surface with a blue fill and a pale knob, which follows your light or dark theme;
  *Red Hairline*, a slim red line with the times at either end; *Immersive Yellow*, a thick amber bar
  carrying those times inside it; and *Film strip*, sprocket holes and all, with a turned
  knob for a thumb. Previous, play and next change with the timeline — glass discs, bare
  glyphs, raised pale buttons or turned metal rings — and the two styles that write the
  times into the bar hide the labels underneath rather than saying the same thing twice.
  Only the waveform animates; the rest redraw when the position moves and at no other time.
- **Settings can be exported and put back.** Everything the app remembers about how you like it
  — settings, hidden and locked folders, pins, favourites, the thumbnails you chose, each
  screen's order, the hints you have seen and your saved playback positions — written as one
  readable file, and read back the same way. Both directions go through Android's own file
  picker, so a backup can be saved to the phone, an SD card or Google Drive without the app
  knowing anything about any of them. Your OpenSubtitles key is deliberately left out: a backup
  is a file people mail to themselves, and a key is yours to place. Importing replaces what is
  there and asks first, in those words.

### Changed
- **Gestures and tips reads as a guide, not a wall of text.** Each part — the video player, the
  Shorts feed, the library — says in one line what it is for, then gives one row per gesture or
  control: what you do, then what happens, with the button's own glyph beside the few rows that
  are about a button. What makes each part different is said there, in passing, instead of in a
  list of features on the About page. Several descriptions had fallen behind the app: the guide
  sent you to a Subtitles entry in the ⋮ menu that no longer exists (the CC button is always
  there now), volume above 100% showed as "100%%", and the Shorts padlock, favourite
  and auto-advance were missing.
- **Wording brought in line with the app.** An empty Shorts feed no longer points to an
  "All portrait videos" switch that was renamed long ago, and Swipe down to close now says the
  drag starts at the top, as the player's tip and the guide do.
- **The Shorts tab's header is a canopy over the wall, and it wears your navigation style.** The
  tab used to stop dead at its quick views. The wall runs the full height now and passes under
  the title and quick views, and the canopy they hang in has no edge at all: its lower part
  dissolves into the first row of clips. What it is made of follows the bar you chose — frosted
  glass blurs the most and veils calmly; the accent island blurs lightly, lets more of the wall
  through and saves its colour for the chosen quick view; liquid glass is nearly clear, catches
  a band of light and dissolves over the longest distance. The shortcut capsule and the quick
  views change with it, and the canopy firms up a little once clips scroll under the title.
- **Swiping down to close no longer blanks the picture.** The gesture could leave a black screen
  with the subtitle still floating on it, the video simply gone. The card is rounded as it
  travels, and rounding it by clipping to an outline is not something every GPU applies to the
  layer the video arrives on — on some it drops the layer entirely. The corners are painted over
  the picture now instead of clipping it: same look, nothing touched about how the video is
  composited.
- **A flicked dismissal can be seen leaving.** It committed after a tenth of the screen and then
  covered the remaining nine tenths in a fixed fifth of a second from a standing start, which
  reads as absence rather than movement. It now takes as long as the distance left and the speed
  of the throw ask for, easing out of the throw.
- **A double tap in the player shows only the jump.** The first tap of a double tap used to
  bring the controls up for a moment before the seek put them away again. A single tap now waits
  out the double-tap window before the controls appear — the same brief pause every player
  with double-tap seeking has — and a double tap leaves them exactly as they were.
- **Shuffle and speed swap places** in the player's top row: shuffle sits outermost, with speed
  beside it.
- **A new install starts in liquid glass**, written down as its navigation bar so Settings shows
  what is really in effect from the first launch. Installs from before the choice existed keep
  falling back to frosted glass.

### Fixed
- **Back gestures respect the screen lock on Android 16.** An app built for Android 16 gets
  back gestures through a newer route, and the player, the Shorts feed and a folder were
  still listening on the old one: a back swipe could close a locked player, and in a folder it
  left the folder instead of clearing the selection. All three use the new route now, which
  is also what the build's lint check had been failing on.
- **Sharing a video opened from another app no longer closes the player.** A gallery or file
  manager hands over an address that belongs to it, and sometimes a bare file path, and
  neither can simply be passed on: Android refuses a file path outright, and refuses a borrowed
  grant when its owner does not allow it to travel further. Both refusals were crashes. Share
  now swaps the address for the same file's entry in your library, found by its path or by its
  name and size, uses Seamless's own share provider for a file the library does not know, and
  says so in a message if nothing can be sent.


## [0.2.4] — 2026-09-12

### Added
- **Three navigation bars, chosen in Settings.** Under Appearance, *Navigation bar* offers:
  - *Frosted glass*, the new default, after Orion Store's bar. A translucent capsule that blurs
    whatever scrolls behind it, only as wide as its tabs. The selected tab is a solid pill in your
    accent colour holding its icon and its name; the others are icons alone. Changing tab folds the
    old pill back into a circle and fades it while the new one fades in and opens, with a soft glow
    in its own colour beneath.
  - *Accent island*, the capsule from before, with its glide slowed down and smoothed out.
  - *Liquid glass*: a clear capsule with a drop of glass under the selected tab. Touch the bar and
    the drop lifts and swells; drag and it follows your finger; let go and it travels to the tab,
    stretching with its speed and settling with a little give. The icon under it grows as it
    passes, as if seen through a lens.

  The choice applies the moment it is made. The blur needs Android 12 or later; on Android 10 and
  11 the two glass styles are solid.
- **The OpenSubtitles address is a link.** In the API key dialog, tapping
  *opensubtitles.com/consumers* opens the registration page in your browser.
- **A new install starts dark, in amber, with the library as a grid in name order.** Shorts
  already scanned the whole device for portrait clips and the player's lock already opened by
  sliding; a new install now has those written down as well. An update changes none of this:
  every setting stays as it was, including the ones that were never touched.

### Changed
- **The island's glide is slower and smooth.** It used to cover most of its distance in the first
  tenth of a second, which on a one-tab hop read as a jump, and the new tab being built stalled the
  very frames the motion was in, so the glide skipped. The motion is now a spring stepped from the
  frame clock: a slow frame pauses it instead of making it jump, and a second tap mid-glide bends
  its path instead of restarting it. The other two styles move the same way.
- **Settings has icons, a rule after each heading, and switches in your colour.** Every row sits
  on a small round disc with its icon — the same plate the player's controls sit on, from the
  same Material family, so the two screens look like one product. Each section heading runs out
  into a line in the accent colour that fades to nothing. The switches are pills: the accent when
  on, a quiet grey when off, a white knob inside with air around it. And the header's line is
  broken in two on purpose, which leaves the space on the right that makes it read as a header.
- **Playback speed is a floating card, not a list in a dialog.** A large readout of the speed; a
  slider with a step either side for fine-tuning in 0.05s; and every preset as a pill, in two rows
  so none of them has to be scrolled to, with the one playing shown in white. A single scrolling
  row came first and hid most of the presets off its end. In landscape it is centred across the
  bottom, with the same air beneath it as the subtitle panel. It applies as it moves, like the appearance panel, because a speed is judged by
  listening to it.
- **Play, previous and next sit on glass.** A translucent disc under each and a brighter one under
  play, and nothing around the three. A capsule holding them came first and, however narrow, read
  as a bar laid over the film — the one thing floating controls are not.
- **A rounder gear.** The navigation's settings icon is Material's Round variant: the same shape,
  softer teeth.
- **CC is drawn in line.** A rounded frame and two open, round-capped C's at the same weight as the
  controls around it, in place of Material's solid tile with squared letters cut out of it.
- **A folder's Shuffle button plays the folder, shuffled.** It used to flip a setting and say so in
  a toast. It starts from a random video now, with shuffle on for that session only; tapping a
  video afterwards still plays in whatever order the player's own shuffle toggle says.
- **Volume goes past 100% in Shorts too**, up to 200%, the same as the ordinary player. The boost
  lasts the session — swipe to the next clip and it stays as loud — and leaving the feed puts it
  back to the device's own maximum, as leaving the player always has.
- **Controls that are off fade less.** Shuffle, speed at 1x and CC all dim to the same 65% now; two
  of them were at 40% and the third at 55%, which next to icons at full strength looked less like
  "off" than like "unavailable".
- **The navigation is one floating object with an island that moves inside it.** A compact dark
  capsule, only just lighter than the page, with an almost invisible highlight along its top and a
  soft shadow beneath. Inside it sits one island of your accent colour, inset from the capsule by the
  same few dp on every side, which glides to the tab you choose while the capsule stays put. The
  island is lit from within rather than glowing: a faint highlight at its top, a slightly deeper tone
  at its bottom, and only the faintest bloom of its own colour. The three icons are a family drawn
  for it — a rounded folder, a vertical frame with a play mark, a six-tooth gear — in the same 2dp
  line as the player's CC control, and a pressed tab gives slightly under the finger instead of
  spreading a ripple. It was a wider capsule with a brighter edge, an island that filled its whole
  third, and icons from three different sets.
- **A subtitle found automatically is announced at the bottom, in glass.** The notice was a grey box
  near the top with UNDO in capitals, which looked like a system toast that had wandered into the
  player. It is a floating pill centred along the bottom now, clear of the transport controls, with a
  tick on a glass disc and Undo as a small pill button of its own; it rises in and fades away.
- **The subtitle panel is the floating card it was drawn as.** It was a bottom sheet, and no
  amount of margin turns one of those into a card resting on the picture: a bottom sheet belongs
  to the edge of the screen, stretches the full width, and reads as a drawer pulled out of the
  frame. It is inset from the end and the bottom now, capped in width, and it grows out of the
  corner the CC button sits in and shrinks back into it — scale and opacity together, weighted
  so it appears to come *from* the control rather than fade in over it.
- **Radios rather than ticks, hairlines rather than boxes, a chevron on the rows that open
  something, and no grabber.** An unselected row shows an empty ring, which says it could be
  chosen; a blank space says nothing.
- **The CC button is a plain fade, like shuffle beside it.** Lit when a subtitle is playing,
  dimmed when one is not. An accent ring for "on" and a filled accent disc for "panel open" was
  more information than anyone wanted, and it made one control in a row of six louder than the
  rest.
- **Settings has a header, shorter words and a line between its rows.** "Settings", one line
  saying what the page is for, then the same sections in the same order — but with the toolbar
  replaced by plain text, because a `MaterialToolbar` centres its title and subtitle as one
  group and pushes the title off the top edge at Material 3 sizes. That bug has already been
  fixed once on the Shorts tab. Roughly twenty settings lost words they did not need: "Apply
  certain matches at once" is "Auto-apply exact matches", "Force portrait for other apps" is
  "Force portrait outside Seamless", and the unlock method finally shows which method it is set
  to instead of a sentence explaining what unlock methods are.

### Fixed
- **Letting go of a press-and-hold brought up the player's controls.** A hold held still until it
  became the 2x boost has no touch events between its down and its up, so the up was the first
  chance to claim it — and the gesture layer cleared its claim before checking it, letting the
  release through to Media3's player view, which read the down and the up as a tap and raised the
  controls. The release is swallowed now: holding shows the 2x badge, letting go hides it, and
  nothing else appears.
- **The subtitle delete button never appeared, and folder subtitles said "In this video".**
  One cause, for three rounds. Each subtitle this app attaches is given an id that says where it
  came from, and the origin was read off the *start* of the id. But Media3 plays a video with
  subtitles as a merge of separate sources, and `MergingMediaPeriod` rewrites every track id on
  the way through by putting the source's index in front of it — so `seamless-sub:BESIDE:0` comes
  back as `1:seamless-sub:BESIDE:0`, the start of it is `1`, and every downloaded subtitle and
  every file beside a video was taken for a track inside the container, which has nothing to
  delete. Confirmed against the bytecode of Media3 1.11 rather than guessed at. The origin is
  found wherever it sits in the id now; the delete button appears for downloaded subtitles and
  for files beside the video (a file you put there asks first, and names itself); and
  `tools/subtitle_probe.py` runs the merged form of the id so this cannot quietly come back.
- **The subtitle panel ran to the bottom of the screen in both orientations.** It floats now,
  with air underneath it.
- **Half the appearance controls did not exist on a landscape video.** A phone lying down gives
  a panel about 360dp, the appearance column wants more than that, and there was no scroll — so
  Background and Position were simply unreachable unless you happened to open a portrait video.
  The controls scroll now with Reset pinned below them, and everything in the player's panels is
  a size smaller in landscape.
- **A panel could grow taller than the screen it was on.** The height cap was on the track list,
  which says nothing about how tall the *panel* ends up once a header, two hairlines and three
  action rows are added on top; a list allowed most of a short screen produced a card that ran
  off the top of it and covered the controls it was opened from. The cap is on the card now and
  the list gives up whatever is left.
- **"Clear downloaded subtitles" deleted them on one tap with no way back.** The row is
  "Downloaded subtitles" now, with its size, and the deleting happens behind a question.
- **The caption you were restyling could end up behind the panel restyling it.** The lift that
  moves it clear was a fixed fraction of the screen, and a fixed fraction cannot be right for a
  panel that is as tall as its own contents in an orientation that changes them. The panel
  measures itself now and the caption goes just above whatever it turned out to be.

---

## [0.2.3] — 2026-09-10

Subtitles, and then the three rounds of fixing them that the first attempt needed. The
engine landed in 0.2.0 and did not work at all until 0.2.2; this is the first version where
the whole feature — finding a subtitle, choosing one, being rid of one — is worth using.

### Changed
- **One CC control, always in the same place, with its state on its face.** Subtitles used to be
  reachable from the button *and* from the overflow menu, because the button only appeared once a
  video turned out to have captions — so there had to be some other way to go looking for one.
  Two doors to one room teach you that neither is the door. The button is now always present and
  the menu entry is gone, and the control says which of three things is true without a badge or a
  word on it: plain when nothing is on, a thin accent ring when a subtitle is playing, ringed and
  filled while the panel is open. The accent is the one you chose in Settings, mixed light enough
  to read over any frame.
- **The subtitle panel, rebuilt around the question it is actually asked.** Which subtitle am I
  watching, at the top, where it belongs; **Find subtitles** and **Choose subtitle file** below a
  line; **Appearance** below a second line, because it is real and it is not why anyone opened
  the panel. The panel grows out of the corner the control sits in rather than arriving as a
  dialog, and it carries a close button of its own — the only thing to tap outside it is the film.
- **"Add a subtitle file…" is now "Choose subtitle file…"**, with a folder rather than a plus.
  Subtitles beside the video are found without being asked for, so this is the fallback for a
  file that is somewhere else, not a second way to do the ordinary thing.

### Fixed
- **The appearance controls went missing on any video with a few subtitle tracks.** They were
  never missing. The whole panel was one column of `wrap_content`, so four or five tracks pushed
  Find subtitles, Choose subtitle file and Appearance off the bottom of a screen that had no way
  to scroll to them — worst in landscape, which is where films are watched. Only the track list
  scrolls now, and it gives up its own height before anything else does.
- **Downloading English four times listed English four times, with no way to be rid of any of
  them.** The store deduplicated identical bytes and nothing else, and two uploads of the same
  subtitle differ by a line of timing. One subtitle per video per language now: a second English
  replaces the first, because the reason there is a second is that the first was wrong. Files
  that piled up before this rule are cleared on the next play, newest kept. Anything left that
  this app put on the device has a quiet delete button at the end of its row — and only those,
  never a track inside the video, and never a `.srt` sitting in a folder of yours.
- **Deleting the subtitle you were watching now stands the player back up** rather than leaving
  it pointed at a file that is gone: it falls back to another track in your preferred language,
  or to off if there is none.
- **Subtitles did not work at all, and the reason was four lines of table-building.** The
  language table was built inside a `buildMap` block by a helper declared as
  `fun put(code, vararg names)` — which shadows `MutableMap.put`, so the `put(it, code)` in its
  body called itself. Infinite recursion in a static initialiser, throwing a
  `StackOverflowError`; and an `Error` is not an `Exception`, so it walked past every handler on
  the way out and every later touch of that object failed with `NoClassDefFoundError` instead.
  Nothing about the symptoms pointed anywhere near it: online search reported a generic failure
  and local subtitle files silently never appeared, because the first thing either does is ask
  what language something is in. Found by running the code rather than reading it —
  `tools/subtitle_probe.py` is new and does exactly that, and `tools/verify.py` now refuses a
  local function named after a method of the builder it sits inside.
- **"Blade Runner 2049 (2017)" was a film from 2049.** The parser took the first four-digit year
  in a name, which is the title's own whenever a title contains one — so `1917.2019.720p` was
  searched for as "1917 2019 720p WEBRip x264 AAC" from 1917. It takes the last one now, which
  is right in every case where a title carries a year, and trailing brackets are stripped so
  `Movie (2019).mkv` no longer searches for `Movie (`.
- **A subtitle search that failed said "Searching…" instead of saying what went wrong.** Not a
  slow search — a lost one. `Background` logged any exception its work threw and returned, so a
  caller waiting on a result waited for ever; and the download step let an `IOException` from a
  timed-out connection travel straight past the handler meant to catch it. Between them, a
  network hiccup produced a panel that spun until the app was closed. Failure is now delivered
  rather than swallowed, everything the network can throw is converted where it is thrown, and
  the panel carries a **Copy details** button with the whole exchange — status codes and all — so
  a failure on someone else's phone, network and account can be reported rather than described.
- **Three likely causes of the failure itself, while in there.** The request now sends
  `Content-Type: application/json`, which the API has been observed to require even on a GET;
  the search text is lower-cased, which its cache expects; and `Accept-Encoding` is no longer set
  by hand, which had left gzip to be decoded on our side of a fence the platform normally owns.
- **Network requests have their own thread.** They shared one with MediaStore, so a request
  sitting on a timeout would hold up the library scan queued behind it.

### Changed
- **Each quick view on the shorts tab keeps its own order.** Sorting Favourites by date used to
  sort All, Recent and Longest by date too — they shared one setting, which defeated the point
  of having four views: date suits Recent and not Longest, a shuffle suits Favourites and
  neither of the others. Longest still opens longest-first and Recent newest-first, but that is
  now a default rather than a rule, and either can be re-sorted on its own. The sheet names the
  view it is sorting, and offers **Use this order for every view** for anyone who wanted them
  level all along. An order chosen under the old shared setting carries over to All and
  Favourites rather than being quietly reset.

### Added
- **Subtitles.** Three sources — text tracks inside the file, companion files in the same
  folder, and an optional online lookup — behind one CC control that only appears when the
  video actually has captions. What makes the online half worth having is that it matches on
  the file's own 128 KiB fingerprint as well as its name: a fingerprint match is the same
  encode, frame for frame, so the subtitle is correctly timed rather than merely about the
  right film. That case is downloaded, switched on, and reported with a line of text and an
  Undo; a merely plausible match shows a short list with what each one is and how well it
  matches; an unlikely one says no confident match and suggests what to try, instead of
  guessing. Off by default, and inert until you supply your own free API key — so a default
  install still makes no network request of any kind. Details, and the reasoning, in
  [docs/SUBTITLES.md](docs/SUBTITLES.md).
- **Subtitle appearance, on the panel rather than in Settings.** Size, weight, edge,
  background opacity and vertical position, applied as they move, with the caption lifted
  into the middle of the picture while the panel is open so the effect is visible. The
  defaults are the point: white text with a thin outline, not the opaque black bar that
  makes subtitled films look like training videos. The caption also moves up when the
  transport controls appear, because "never behind a control" is a requirement rather than a
  hope.
- **Audio track selection**, in the overflow menu, hidden when a file has only one. It came
  free: "which audio track" and "which subtitle track" are one question asked about two
  renderers, so they share the panel and the selection code.
- **`INTERNET`, for the subtitle lookup and nothing else.** This is a real change to the
  app's position and is documented as one, at length, in the manifest and in
  [PRIVACY.md](PRIVACY.md). The whole of the app's networking is now one file that refuses
  plain HTTP and refuses to run on the main thread; `tools/verify.py` fails the build if a
  second file opens a connection, or if the manifest ever declares `INTERNET` without
  cleartext disabled or without backup rules. The provider credentials are kept in their own
  preferences file so they can be excluded from cloud backup, which they are.

### Fixed
- **"Shorts" is back at the top left of the shorts tab.** It was a `MaterialToolbar` title,
  and a toolbar measures its title and subtitle as one vertical group and centres that group
  in its own bounds. With both present at Material 3's sizes the group is taller than
  `?attr/actionBarSize`, so the overflow went above the top edge — clipping the title away
  entirely and leaving the count sitting alone where the title should have been. It is two
  ordinary text views now, which cannot do that at any font scale.
- **A quick view is now the feed you get.** Tapping a clip in Favourites played that clip and
  then everything else on the device; the same in Recent and Longest. The chip narrowed the
  wall and nothing else, because the wall applied the filter and the feed re-resolved the
  list from scratch without it. Membership now has exactly one definition, in `ShortsQuery`,
  which both go through — so what you are looking at and what you get cannot drift apart
  again. Folder mode is unchanged: it has no chips, so it can only ever mean everything in
  the chosen folders.
- **Settings no longer crashes the app when you open it.** The resume-threshold preference
  had both a summary provider declared in XML and a summary written in code, and
  `Preference.setSummary` throws outright on a preference that has a provider — so the whole
  tab went down on open. `tools/verify.py` now refuses that combination: it is a conflict
  that only exists where the XML meets the Kotlin, so neither half looked wrong on its own.

### Fixed
- **The shorts tab no longer bounces you back into the feed.** Whole-device mode opened the
  feed on arrival and left the tab itself showing one sentence explaining that it had, which
  meant backing out of the feed landed on a screen that immediately sent you back in. The
  tab is now a wall of clips: it shows what it found and you pick one.

### Fixed
- **The swipe-down dismissal no longer stutters.** Two things were forcing a full-screen
  offscreen buffer on every frame of the drag: fading a ViewGroup that reports overlapping
  content makes the framework flatten it into a layer before applying the alpha, and an
  earlier attempt at fixing this stutter had added `LAYER_TYPE_HARDWARE`, which does the
  same thing again for the same reason. Both are gone. The gesture now moves the picture
  with translation, scale and a rounding outline — RenderNode properties, which cost a
  matrix update and nothing else — and carries it the rest of the way out rather than
  handing over to a system transition that read as a second, unrelated animation.
- **Clips in the shorts feed no longer come up black.** The feed borrowed a player per page
  but only handed it back when RecyclerView *recycled* the page, and RecyclerView parks two
  pages in a cache before recycling anything. Three visible pages plus two parked ones
  needed five players from a pool of four, so after a few swipes the pool was permanently
  empty — and a page that could not get a player silently stayed blank for ever. Players are
  now returned when a page leaves the window, a page that has to wait is served the moment
  one comes free, and the pool has one player of headroom for the overlap during a fling.
- **The controls no longer leave in two stages.** Media3's controller animation only knows
  how to animate views it finds by its own ids, and this app's custom controller layout
  contains just one of them — the timeline — so the seek bar slid away on its own while
  everything else waited to be switched off. That animation is now disabled and the whole
  layer of chrome fades together.
- **Press and hold returns to the speed you were watching at**, taken from the player rather
  than from settings, so letting go can never leave the video at a speed nobody chose.
- The unlock slider no longer stretches across a whole landscape screen.
- Play/pause is a circular button the size of its neighbours, instead of an oversized bare
  glyph — Media3's icon was being scaled to the full height of the button.

### Added
- **A header and quick views on the shorts tab.** "Shorts" sits top-left the way "Library"
  does, with the clip count under it in both source modes, and a row of chips below that:
  All, Recent, Favourites, Longest. Each is a filter, an order, or both — whatever makes its
  label true. Recent narrows to the last 30 days rather than only re-ordering, because
  ordering by date is already the default and a chip that changes nothing is worse than no
  chip.
- **The shorts tab is a wall you choose from, in three presentations.** Masonry by default —
  two columns, each tile at its clip's own shape — with a uniform two-column grid and the
  existing list a tap away. Switching re-lays out what is already in memory: no re-read of
  MediaStore, no thumbnail reloaded, and your place in the wall is kept.
- **Favourites.** Double tap the middle of a clip in the feed to mark it, or use the heart in
  the action row. The edges of the screen still seek five seconds, which is what double tap
  meant before and still means — the middle third was the part of the picture that meant
  nothing. Marked clips carry a heart in the wall.
- **Random, as a sort order.** Seeded rather than reshuffled on every pass, so the list stays
  put while you scroll it, with a "Shuffle again" button where the direction control would be
  for any other order.
- **Ascending and descending**, as two labelled buttons. The direction used to be a neutral
  button in a dialog that flipped it without ever saying which way it had flipped to.
- **A grid of clips on the shorts tab**, three columns of 9:16, with a list view for anyone
  who would rather read names. Tapping one opens the feed on that clip, with the rest still
  shuffled behind it.
- Whole-device is the default source for the shorts feed on a new install: it is the mode
  with nothing to set up.
- Settings shows the app version.
- `tools/svg_to_vector.py`, for the ordinary case of a flat SVG that needs to become a
  VectorDrawable. It refuses gradients, strokes and transforms rather than dropping them
  quietly.
- **First-run tips, where the thing they describe actually is.** One sentence the first time
  you reach each screen, rather than a carousel on first launch that arrives before any of it
  means anything. Settings has the full guide, and a way to put the tips back.
- **Copy** in the video Info dialog, since the useful half of it is codec strings and a path.
- **Pin folders and videos to the top.** Long press, then **Pin to top**. Pinning sits
  outside the sort order rather than being another sort key, so changing the sort rearranges
  everything else and leaves the pinned things where they are.
- **The library search is global.** It used to match folder *names* only, so a file you could
  see perfectly well inside a folder was unfindable from the screen above it. It now also
  lists matching videos from anywhere, each labelled with the folder it came from. Locked
  folders are excluded — a search box that listed their contents by name would undo the lock
  completely.
- A folder can borrow its thumbnail from any video inside it: long press the folder, then
  **Change thumbnail**.
- **Last played** in the library toolbar, to pick up where you left off. Locked folders
  still ask for authentication when reached this way.
- The feed shows each clip's own thumbnail until its first frame is decoded, so a swipe
  lands on a picture rather than on black.
- A themed (monochrome) launcher icon for Android 13 and newer.

### Changed
- **The launcher icon is a plain drawable, not an adaptive one.** Every launcher tried drew a
  soft rounded plate behind it in default settings — Nova, Smart Launcher, crDroid — and
  swapping in an icon-pack icon removed it on all three. That plate is the adaptive icon's
  mask shadow: a launcher generates it from the mask path rather than from the artwork, so a
  transparent background layer leaves it showing and nothing in the drawing can take it away.
  A plain drawable never enters that code path. The cost is Android 13+ themed icons, which
  need an adaptive icon; the adaptive pair is still in the tree and the manifest says how to
  switch back.
- **Tiles in the shorts wall carry no filename.** A wall of `VID_20240817_204411.mp4` is a
  wall of noise, and the frame is what tells one clip from another. Duration sits over a
  short gradient rather than in a box, and the name is one tap away in list mode.
- **The order of a list belongs to that list.** Sorting was one global setting, which is
  wrong the moment you have two kinds of folder: the library reads best by name, a camera
  roll by date, a folder of clips in no order at all. Every screen now keeps its own key,
  direction and shuffle seed. Screens that were never given an order fall back to the old
  global setting, so nothing moves under anyone who had already chosen one.
- **Layout and order are one toolbar button**, opening a sheet with both. Two icons for two
  halves of the same question was one too many in a row that small, and the sheet stays open
  while you try orders — sorting is something you arrive at, not something you know.
- **The three tabs are a floating capsule** rather than a bar across the bottom of the
  screen, with the content passing behind it. Not a restyled `BottomNavigationView`: that
  view is a full-width surface by definition, and every route to making it a narrow pill
  fights its own measuring.
- **Settings is grouped into cards**, with section headings that have room to breathe. The
  resume threshold became a list of sensible values rather than a slider from 1 to 60 —
  nobody wants seventeen minutes, and a `SeekBarPreference` brings a row layout of its own
  that could not join a card.
- **The padlock on a locked folder is the traced artwork**, in its own colours rather than
  tinted flat.
- **The launcher icon is drawn 8% larger.** The old size was set by measuring the card's
  bounding-box corner against the mask, but the furthest *painted* point of a rounded
  rectangle is one radius further in, so it was smaller than it needed to be. What that
  leaves is less of the plate a launcher draws behind every adaptive icon — which is
  generated from the mask shape rather than from the artwork, and cannot be removed by an
  app.
- **The launcher icon is generated from the traced SVG** in `art/icon.svg` by
  `tools/icon_from_svg.py`, rather than retyped into Android's XML by hand. It is the same
  drawing, exactly, including the slate's dividers and the diagonal shading.
- **The toolbar actions sit in a frosted capsule.** A menu cannot give its items a shared
  background, so they are a view in the toolbar instead. This is a translucent surface with a
  gradient, not a true backdrop blur — Android has no public API for blurring what is behind
  an in-app view.
- **The shorts tab stops asking.** Where the clips come from is a decision made once, so it
  moved to Settings. Whole-device mode now opens the feed straight away; folder mode still
  shows the folder list, because choosing what to watch *is* the point of that mode.
- Press and hold shows a "2x >>" capsule instead of a plain grey label.
- Play/pause is larger, and the transport row is balanced around it.
- The padlock on a locked folder is drawn at a size that suits a grid tile, with the keyhole
  punched out rather than painted on — `android:tint` colours every path in a vector, so a
  lighter keyhole drawn on top would have been tinted into invisibility.
- A new shorts tab icon: a tall clip with the cards behind it showing at the edges.
- **The timeline is a waveform.** What you have watched is drawn as three braided, drifting
  wave strands; what is left is a flat line. Media3 drives any view carrying the id
  `exo_progress` that implements its `TimeBar` interface, so this replaces the stock bar
  without patching the controller.
- **Volume and brightness show a level, not a sentence.** A vertical column with an icon and
  a percentage, on the same side of the screen as the gesture that summoned it. Amplified
  volume continues past 100% in a different colour, so it is obvious you have left the
  normal range.
- **Search moved into the toolbar.** It was a bar standing permanently below the toolbar,
  spending a row of every screen on something used occasionally. Now it is a button that
  reveals the field, and Back closes it.
- Transport buttons are bare white glyphs again. The translucent discs behind them made the
  row read as a strip of tiles rather than as controls floating over the picture; the
  circular proportions and the oval-clipped ripple stay.
- **Press and hold on the picture is a flat 2x** and says so on the badge. It briefly
  multiplied the current speed instead, so holding at 1.5x gave 3x — defensible on paper,
  confusing in the hand. It still never *slows* anything: above 2x the hold does nothing.
- **Press and hold the speed button resets to 1x** and stays there, instead of starting a
  boost. Gestures now keep out of the controls entirely, so a press on a button is that
  button's business.
- New launcher icon, drawn as vectors so it stays sharp at every size.
- Touch feedback on the floating player buttons is clipped to the button, instead of
  flashing a square behind a round control.
- The launcher icon has no coloured tile behind it. The adaptive icon's background layer
  is transparent, so what the home screen shows is the mark's own silhouette.

### Removed
- **Open folder** from the player's overflow menu. Android has no standard intent for
  "show me this file's directory", so the action worked on some devices and did nothing on
  others. Info still shows the folder path.

---

## [0.1.0] — 2026-09-04

First release. Everything below is new.

### The shorts feed
- Vertical swipe feed with no perceptible gap between clips, built on a pool of live
  `ExoPlayer` instances and Media3's `DefaultPreloadManager`
- Session-unique shuffle: a fresh permutation each time, nothing repeating until the list
  is exhausted
- Two source modes — chosen folders, or a whole-device scan filtered by shape and length
- Auto-advance or loop; end-of-list prompt to reshuffle or stop
- Gestures: vertical swipe to move, horizontal drag for brightness and volume, double tap
  to seek ±5s, long press for 2× speed

### The ordinary player
- Custom floating controls over the picture, with elapsed and remaining time
- Auto-advance decided by video shape: portrait clips roll on, landscape and long-form
  return to the list
- Fit / Crop / Stretch, remembered per player
- Resume positions for videos past an adjustable length threshold
- Screen lock with slide or four-corner unlock
- Drag down from the top edge to dismiss
- Opening a video from another app returns you to that app on exit
- Info, Share and Open folder in an overflow menu

### Library
- Two-up grid or list, with search and sorting by name, date, size, duration or count
- Rename, move, delete and share through long-press selection, handling scoped-storage
  consent on both Android 10 and 11+
- Hide folders from every scan
- Lock folders behind biometrics or the device PIN; a locked folder shows no preview and
  is excluded from the feed

### Appearance
- System / Light / Dark themes, and eleven accent colours

### Reliability
- Playback failures are surfaced with the decoder error and codec rather than showing a
  black page
- A watchdog catches the silent case where a clip decodes but never renders a frame
- Decoder fallback enabled, so a decoder that refuses a clip is not the end of it

[Unreleased]: https://github.com/ihtesham-chowdhury/Seamless/compare/v0.3.0...HEAD
[0.3.0]: https://github.com/ihtesham-chowdhury/Seamless/releases/tag/v0.3.0
[0.2.4]: https://github.com/ihtesham-chowdhury/Seamless/releases/tag/v0.2.4
[0.2.3]: https://github.com/ihtesham-chowdhury/Seamless/releases/tag/v0.2.3
[0.1.0]: https://github.com/ihtesham-chowdhury/Seamless/releases/tag/v0.1.0
