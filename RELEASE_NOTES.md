# Release notes

Each build lists its real changes here. The CI release workflow copies the section
matching the build tag onto the GitHub release page and appends the standard
automated-build footer.

## build-69

Changes:
- Fix: opening the audio and subtitle menu while paused no longer leaves it behind the cast row. The menu takes the cast row's place, and the cast comes back when you close it.
- New: the subtitle (CC) button on the remote opens the audio and subtitle menu.
- Fix: the guest actor details panel now draws above the pause screen instead of under it.

## build-68

Changes:
- Fix: the pause screen re-applied the pause visual effect and restarted every cast photo on every refresh tick (once a second, four times a second with Skip Intro markers), which shows up as a fast judder or bounce in the pause menu on some TVs. The effect is now applied only when it actually changes, and photos load once per person.

## build-67

Changes:
- Fix: the OK key release during playback is now fully used up inside the player, so it can never slip through and trigger something else by accident.
- Fix: on a TV that can't draw the pause visual effects (grayscale/blur), the effect is skipped instead of risking the app closing when you pause.
- Fix: pausing no longer closes the app on episodes where the same actor appears twice in the pause cast row (for example credited once by the server and once by the episode guest list). Both cards now show side by side.
- New: if the app ever closes on its own, the next launch shows a short note about where it stopped - class names only, no server or login details, and it never leaves the TV. Dismiss it with OK; a photo of it tells us exactly what broke.

## build-66

Changes:
- Fix: pressing Home during playback and then returning and pressing Play no longer freezes the picture while the audio keeps going. The player now lets go of the old screen surface when the app is backgrounded and grabs the fresh one on return.

## build-65

Changes:
- Tweak: the Next Episode card is slimmer all around - narrower on screen, smaller countdown number and thumbnail, tighter spacing. Nothing about when it appears or how it works changes.

## build-64

Changes:
- Tweak: the Next Episode card now appears at the 96% mark instead of 90%, closer to the very end of the episode. Same change on the phone and browser apps.

## build-63

Changes:
- New: a Next Episode card shows up at the 90% mark of an episode, while it plays out - the next episode's thumbnail and title, with a countdown to the end. OK plays it right away, Back dismisses the card. With autoplay off it stays a plain button, no countdown. Same addition on the phone and browser apps.

## build-62

Changes:
- Fix: casting something to the TV left Driftfin playing over it. Driftfin now pauses in place the moment the TV's audio is taken over - by a cast, Google Assistant, or another video app - and Play picks up right where you left off.

## build-61

Changes:
- Fix: Down could still do nothing on the Home tab after coming back to Home - for example after marking titles watched - because the build 60 repair missed one kind of silent failure. Down now takes you back into the page every time.

## build-60

Changes:
- Fix: after something played and you came back to Home, the remote could get stuck on the Home tab - Left and Right still worked, but Down did nothing. Down now takes you back into the page every time.

## build-59

Changes:
- Fix: pressing the search key on the on-screen keyboard in Search now closes the keyboard. It used to stay on screen until you pressed Back.

## build-58

Changes:
- Fix: on newer Jellyfin servers, resuming a show on a pinned video quality could start it over from the beginning. Resume now keeps your place on every quality setting.

## build-57

Changes:
- New Video quality setting in Settings > Playback: Auto drops the quality when the network struggles instead of buffering, and picks back up where the show was. Fixed choices (1080p, 720p, 480p) cap every playback and apply the next time you play something.

## build-56

Changes:
- Player: pressing the remote's Home button while a show was playing left the sound running in the background. Leaving the app now pauses the show and saves your place, so coming back picks up right where you stopped. Pages and dialogs inside the app, like the actor page over the player, don't trigger this - only actually leaving the app does.

## build-55

Changes:
- Settings are now kept per profile: each Jellyfin profile signed in on the TV gets its own copy of the Settings toggles, so one person's choices no longer change another person's. Everything already set carries over exactly as it is; a profile only starts differing when you change something yourself.
- Wallpaper: stacked or squarish title logos (like Kingdom of the Planet of the Apes) were tiny next to the description - they now get more room and read clearly. Wide banner-style logos are unchanged, and Home and Details look exactly as they did.

## build-54

Changes:
- Pause: pressing OK on a guest star who comes only from TVMaze opens a panel with their photo, character, the episode they appear in, and their bio, with the required TVMaze credit line. OK or Back closes it.
- Pause cast: TVMaze guest credits without a person id no longer appear as a bogus blank person or merge two different guests into one entry.
- Settings: the TVMaze credit under Playback now shows the full link, OK opens tvmaze.com when the TV has a browser, and the credit line shows the same white focus ring as every other row.

## build-53

Changes:
- Details: the selected season's chip now stays white and enlarged even while the remote cursor is on it, and the other season chip gets the white focus ring, so you can always tell which season you are looking at.
- Player: skipping back while paused no longer flashes the pause button and the black-and-white effect for a moment. The paused look now follows the settled pause state, and real pauses still respond right away.

## build-52

Changes:
- Driftfin now shows its own banner on the TV home screen (new launcher banner).
- The Play button is solid white with dark text, and the selected tab in the top bar highlights white when the cursor is on it.
- Home: Continue Watching and Next Up quietly refresh while Home is open and when you come back to the app. New Settings toggle "Keep Continue Watching up to date" to turn that off.
- Search: suggestions no longer offer titles you have already watched, and pressing Down from the search field lands on the first result.
- Sign-in: focus moves sensibly while the Quick Connect code is on screen, and the login card scrolls on short screens and large fonts so the buttons stay reachable.
- On Android versions before 12, the pause-effect settings (black-and-white, blur) are grayed out - those effects need Android 12's RenderEffect.
- The player reacts to pause right away: the paused look, cast strip, and screensaver respond to the pause event itself instead of waiting up to a second for the progress poll.
- Sort picker: the option grid sizes itself to the real rows - no empty space at the bottom, and long lists scroll instead of overflowing.
- Settings: the focus ring on the focused row is fully visible again - it no longer clips or disappears on large fonts or smaller screens, the focused row scrolls into view with room for its ring, and opening Settings lands the cursor on the right row.
- Actor pages: guest-star episode credits collapse into their series entry, failures show an error with a Try again button, and episode cast matching is more reliable.
- The in-app updater recognizes the renamed download file, so update checks keep working.

## build-50

Changes:
- Focused buttons now show a white outline instead of filling red: Play, Watched, Watchlist, Favorite, the season chips, the sign-in and profile buttons, and the settings action buttons keep their normal dark look while the white ring shows where the remote cursor is. The avatar's red focus ring is unchanged.

## build-49

Changes:
- The What's new card and the avatar picker opened too narrowly on TV: the card now uses the screen's real width, the OK label is readable again, and all 20 avatars show in the picker.
- Avatars get a thin ring so dark pictures don't disappear into the top bar, and the ring turns red when the remote cursor is on the avatar.
- Avatar-only mode shows a larger picture, since there's no username next to it.
- New "Shown name" in Settings > Account: change the name the top bar shows for this profile, on this TV only. Your server username and sign-in are unchanged; save it empty to show the server name again.

## build-48

Changes:
- Focus fixes after Back: returning from an actor page keeps the cursor on the button you came from, and when the episode you were on disappears from Continue Watching the cursor lands on the row and the row scrolls back on screen instead of leaving you lost on the page.
- Home is tidier: the separate per-library rows are gone; there is one Continue Watching row, one Next Up row, and combined Recently Added Movies and Recently Added Episodes rows instead of a separate set for every library.
- Pausing a show can now show that episode's cast and guest stars (from TVMaze - free, no account or key needed), so the names match the episode you're actually watching.
- Profiles can have avatars: 20 built-in pictures to pick from, scoped per server and per user. Three display modes: Avatar, Avatar + username, or Username only (the existing default).
- Shows can be sorted by Date Added using the server's real last-episode date, so a show with a brand-new episode sorts as newly added.
- New "Home banner" setting to hide the big banner at the top of Home.
- Two optional pause effects, both off by default (Android 12 and newer only): black-and-white, and blur. Each has its own setting.
- The Play, Watched, Watchlist, and Favorite buttons now glow red when focused, matching the rest of the TV interface.
- The What's new card after an update now fits the screen no matter how long the list is: the list scrolls with the remote and OK stays put.

## build-47

Changes:
- Settings scrolls when the categories don't fit, so Account and everything above it is reachable on every TV.
- A show's status (Continuing or Ended) now actually appears on its page: the app reads the field the server really sends.
- The subtitle and audio check mark moves the moment you press OK, instead of after closing and reopening the panel.
- New "What's new in this build" row in Settings > Updates replays the change list shown after an update installed.
- Update checks run on every startup and every 6 hours while the app is on screen, with a red dot left of your name while a newer build exists. A new "Update notifications" setting hides the popup and dot; checks still run and installing stays manual.
- A show's Cast row now follows the season you have selected. If that season has no actor information on the server, the row stays hidden rather than showing another season's cast.
- Focus fixes: pressing Down on the last row of a settings pane stays put, and sweeping right from Search to Home no longer drops the cursor on Play.

## build-46

Changes:
- Settings has a new layout: a category rail on the left with a preview pane on the right, so options are easier to find and each shows what it does.
- A series page now shows whether the show is Continuing or Ended in the details line with the premiere date and genres. One-season shows show it too.
- Pausing shows a short summary of what you're watching and the name of the next episode, over a lightly dimmed screen that keeps the picture's color. A new "Episode and movie info while paused" setting turns this off.

## build-45

Changes:
- Posters and backdrop artwork now download as WebP instead of JPEG: about a quarter of the size in tests against a real server. Title logos are unchanged. Needs a server that can encode WebP (Jellyfin has for years; verified on server 12.4).
- The app now lets more image downloads run at the same time, instead of capping them at five.

## build-44

Changes:
- A movie that plays to the end now counts as watched: the app waits for the server to record it before leaving the player, so the page behind shows Play (never Resume) and the red watched check. The same finish handling now also covers an episode that ends with no next episode, and the autoplay and next-page paths mark the finished episode watched too.
- Actor pages show the person's birth date under their name, with the death date when the server has one ("Born Jun 1, 1926 · Died Aug 4, 1962"). Dates come from the server; when it has none, nothing is invented.
- In Search, a selected actor's card no longer clips its outline at the row's edges, and the actor's photo and name sit centered in the card.
- On a show's page, the season buttons now end with the show's status from the server: "Returning Series" or "Ended".

## build-43

Changes:
- On a show's page, the watched check now marks the episode named in Play/Resume, not the whole series. Marking an episode watched shows its red check in the episode list right away and points Play/Resume at the next episode.
- When an episode ends and there is a next one, the app opens the next episode's page if it isn't going to autoplay (autoplay off, or the "Up next" card not used). Autoplay itself is unchanged.
- On a show's page, the episode's length now sits beside its air date ("Aired Mar 8, 2026 · 52m"). If an episode has no runtime, the date shows alone.
- The Cast row now includes the episode's own actors when the series' cast list is sparse, so guest cast shows up too.
- Search's recommendation rows now reload on a fresh visit instead of staying blank after the first search.
- The screensaver shows the title's logo art when the server has one.
- The updater no longer makes you start the same download twice.

## build-42

Changes:
- On a show's page, the title or logo and the air-date row move down to the compact spacing shown in the approved preview; the gap above the buttons is back to what was agreed. The buttons themselves stay exactly where they were, and the dates, genre line, and episode-named button from build-41 are unchanged.

## build-41

Changes:
- On a show's page, the episode's air date now sits in the top info row ("Aired Oct 22, 2026"), the show's premiere date leads the genre line ("Premiered May 15, 2020 · Drama · Comedy"), and the episode is named in the Play/Resume button ("Resume S3:E6"). The separate "S3:E6 · Aired ..." line above the buttons is gone.

## build-40

Changes:
- The Home banner no longer disappears when every unwatched, non-animated movie has been started but not finished: it now falls back to those started-but-unfinished movies instead of showing nothing. Watched movies and the animation option still apply.
- On a show's page, the Play/Resume button no longer repeats the episode number that the line right above it already shows; when that line is absent, the button still names the episode.
- On a show's page, the standalone year is no longer repeated next to the premiere date; the premiere date and the episode's air date stay.
- On the "Up next" card, Back now cancels the card as its own hint says, instead of leaving the player. The countdown number and the draining bar now run on the same clock, so they stay in step.
- Search now says when a search failed instead of staying quiet, and if the next episode can't be looked up when an episode ends, the player says so instead of ending silently.
- The startup screen is calmer: the DRIFTFIN logo on black with one slim dimmed row of posters along the bottom, replacing the angled poster wall.

## build-39

Changes:
- The "Up next" countdown card shown before the next episode starts is smaller, so it covers less of the picture. The wording, the 5-second countdown, and the OK and Back keys are unchanged.

## build-38

Changes:
- On a show's page, a line above the buttons now shows the episode that Play or Resume will start and when it aired, for example "S1:E3 · Aired Apr 21, 2023". The show's own premiere date stays where it was. If the server has no air date for that episode, the line is left out. Nothing else on the page changes.

## build-37

Changes:
- Settings now looks for an update when you open it, so a TV that has been running since before a release shows "Download" instead of "Check". Press OK on Download to download and verify the update and hand it to Android's installer; Android still asks you to confirm the install. If the look fails, the row stays on "Check".

## build-36

Changes:
- Movies and Shows have a new "Show" choice next to Sort and Filter: All, Kids only, or No kids. It works from your two libraries named "Kids Movies" and "Kids Shows", and saves your pick per tab. If a library with that name isn't found, it says so instead of showing everything.
- On a show's page, the backdrop picture now carries down behind the description and season buttons and fades out just below them. Picture size, text, buttons and the starting view are unchanged. Movies pages are unchanged.

## build-35

Changes:
- On a show's page, the backdrop picture now stays in place while the page scrolls down to the seasons and episodes, so you see the top of the picture instead of only its bottom edge. The starting view and layout are unchanged.
- Episode rows show the air date after the runtime, and a show's page shows "Premiered <date>" next to the year, when the server provides the date.

## build-34

Changes:
- The next-episode countdown is redesigned to match the player: a dark card with a faint outline and soft shadow, an "UP NEXT" label, the episode title in bold, a large countdown number, "OK plays now / Back cancels" on its own line, and a thicker bar that drains over the same 5 seconds. The countdown length and the OK and Back keys behave as before.

## build-33

Fixes:
- Search no longer opens just because focus rests on its icon. It opens only when you press OK on it or use the double-Left shortcut.
- Home without a banner now puts focus on the first row, and Up from the first row goes to the Home tab, so Down and Up keep working instead of landing on Search.
- Pressing OK on the Home tab you are already on clears leftover menu-sweep state first, so focus can return to the page.
- When Home reloads (for example after changing the animated-movie setting) and the banner request fails, the banner that was showing stays instead of disappearing. A banner request that succeeds with no eligible titles still shows no banner, and the empty banner area no longer leaves a gap.

## build-32

Fixes:
- The Skip Intro prompt is now a compact dark button with a gray outline and white text, about 40% of its former width, instead of a large white pill. Pressing OK checks the live playback position at that moment, so a press right as the intro starts is not dropped.
- Audio language and subtitle choices are remembered by language. New playback starts with English audio and subtitles Off unless you pick otherwise in the player panel; a pick is saved and reused for the next item and after restart. If the item has no English track, the player's default applies. For transcoded (HLS) playback the app asks the server for the preferred audio language and for no subtitle stream; whether the server honors that, and whether any subtitles are burned into the video, depends on the server and is not guaranteed.
- The screensaver shows the full description. A long description scrolls slowly after a short pause and the next slide waits until it has been read.
- Search headings read "Recommended Movies" and "Recommended Shows" with more space under the search bar.

Changes:
- Search also finds actors by name and shows them in an Actors row above the results. OK opens that actor's page.

## build-31

Fixes:
- Sign-in now uses this TV's own saved device ID from the first password or Quick Connect request, rather than a shared fallback. This prevents that shared-ID collision between TVs; it cannot restore a token already rejected by the server, so one new sign-in may be needed.
- Settings > Switch profile keeps the current session until another login succeeds. Back cancels pending sign-in work and returns to the previous screen. Explicit sign-out and forgetting a profile still sign out.
- The Home Trailer button now uses the clapperboard icon, matching Details.

Changes:
- Quick Connect sits directly below the server address, before profiles and password sign-in.
- Settings adds "Exclude animated movies from Home banner". When enabled, movies tagged Animation are excluded from that banner only; library rows stay unchanged. The choice is saved.
- Settings groups related controls under headings and uses rectangular panels with slightly softened corners. Check for updates remains first, with account actions pinned below the scrollable columns.

## build-30

Changes:
- Home fetches library rows in parallel, with at most four requests in flight, while preserving row order. This optimization passed controlled latency tests; real TV loading time has not been measured.
- The release workflow passes the build tag to the notes selector so it picks the matching section.

Fixes:
- Corrects build 29's release-note wording. Build 28 already displayed the corrected notes and My Stuff rename; the earlier claim that it repeated build 27's notes was wrong.

## build-29

New:
- Home fetches library rows in parallel, with at most four requests in flight, while preserving row order.

Fixes:
- The release workflow now passes the build tag to the notes selector so it picks the matching section.

## build-27

Fixes:
- The startup poster wall now stays up at least 3 seconds on the first load, so it no longer flashes away before you can see it.
- Details pages keep more of the banner's upper artwork in frame (crop adjustment toward the top of the art).

New:
- Settings uses two columns, so there's much less scrolling, and the two account buttons sit side by side at the bottom.
- Home banner shows the age rating and community score under the title, above the description. Settings: "Age rating and score on Home" turns it off.
- Search shows recommended movie and show rows before you type anything (your server's suggestions when it has them, otherwise top-rated unwatched). Settings: "Recommended rows on Search" turns it off.
- The My Driftfin tab is now called My Stuff.

## build-26

Fixes:
- Search now clears when you leave it and come back, instead of keeping your last query.
- The update Download button in Settings now starts the download on a single press.
- My Driftfin: pressing OK on an already-selected section no longer reloads the same list.
- Settings: the frame-timing test control is removed.

New:
- My Driftfin: Favorites, Watchlist and Collections switch as you move across them with the remote, like the top navigation tabs.
- Actor pages: read an actor's full biography with the remote - move Left onto the bio, press OK to open it as an overlay, Back to close it.
- Home banner adds a Trailer button alongside Play and More Info.
- Sign in with Quick Connect: approve a code from another device instead of typing your password on the TV.

## build-25

Fixes:
- Pressing Down from the Watchlist button on My Driftfin no longer gets stuck on the button; it moves on to the Sort row or into your list.

New:
- Watchlist has the same Sort and Filter controls as Favorites: sort the list, or filter by watched state, genre or year. It still opens in your starred order, newest first, until you pick a sort.

## build-24

New:
- Watchlist: star movies and shows to watch later. The star sits before the heart on a movie or show page - outline when not starred, gold when starred. Your Watchlist lives under My Driftfin between Favorites and Collections, newest first. It's your own list per profile on this device, separate from Jellyfin favorites. Settings can hide the star and section.
- Paused playback now shows the show's cast when the episode itself lists no actors.

## build-23

Fixes:
- Movie and show pages you reopen start at the top again instead of jumping down to the cast. Coming Back from an actor or the player still returns to your exact spot.
- While a video is paused, the progress bar and times stay bright and readable with the cast row showing.
- The Search icon stays visible when the Search tab is selected.
- The What's New card now shows each update's real changes.

Changes:
- The Home banner switches titles every 10 seconds.
- Home rows are now: Continue Watching, Next Up, Recently Added Movies, Recently Added Episodes, Favorites, then your libraries.

## build-22

Fixes:
- Search could still open from a single Left press at the far left edge right after scrolling that way. Now it always takes two separate presses at the edge, and holding Left never opens it.
- Back on Home now returns to the top bar with Home focused, so pressing Right moves along the tabs. Returning to Home from another section no longer lands on the hero Play button.
- On Movies and Shows, after pressing Back to jump to the tab bar (grid stays scrolled where you left it) and moving to another tab, pressing Down enters the grid again right where you were.

## build-21

Fixes:
- On Movies, Shows and My Driftfin, pressing Up out of the grid returns to the tab you came from instead of jumping to Search.
- Switching between tabs no longer drops the selection onto an old movie or show you scrolled to earlier; it stays on the tab until you press Down or OK.
- Search no longer pops up by accident when scrolling left: on Home, Shows, Movies and My Driftfin it takes a double press at the far left edge (holding Left just stops at the edge), and on details, actor and other pages Left never opens Search.
- Actor pages show the biography slightly smaller.

## build-20

Fixes:
- Top tabs: moving across Home, Shows, Movies, Search and Settings keeps the selection on the tab until you press Down or OK; it no longer drops onto a movie while you browse the tabs.
- Settings and Search open properly from the top bar again (Down or OK enters the page), and every Settings row can be reached.
- Smoother browsing: artwork for rows, grids and the next hero image is loaded in advance, before it scrolls into view.
- New poster wall while Home loads the first time. Turn it off in Settings ("Poster wall on startup").

## build-19

Fixes:
- Home: focus no longer gets trapped; returning from Home or the library no longer clips the top row.
- Hero banner now picks 6 random titles from your 50 most recent unwatched.
- Left edge of the screen opens Search; Back returns to the previous screen.
- Tabs activate when focused.
- Actor pages: bio and portrait fixes, Back no longer jumps the scroll position, and a person's page now lists their shows as well as their movies.
- Details: backdrop image centered in its box.
- Player: paused cast strip gets a dark bottom fade so photos and names stay readable on bright frames; leaving and re-entering the app no longer lands on the screensaver; finishing an episode while an actor page is open no longer closes the actor page; OK on a cast member opens only the actor page (a title opens on a second OK, not by itself); Back closing the cast strip no longer also exits the player.
- Trailers: YouTube captions off by default (CC); clapperboard trailer icon.
- Library: new 4K filter (Movies and Shows).
- Settings: "Check for updates" moved to the top; update availability shows a fading notice on startup; after an update, a "What's new" popup appears once per version.
- README: badges, Downloader install instructions, device coverage wording, screenshots.

## build-18

- Actor pages: tap a cast member to see their bio, portrait, and other movies in your library.
- Pause screen shows the cast; pick an actor while paused to open their page.
- Details shows HDR and Dolby Vision badges from your server's metadata for the title; whether they play in HDR depends on your TV.
- Profile picker fixes and title logo fixes.

## build-16

- (Notes not recorded at release time.)
