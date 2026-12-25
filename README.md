# Aatmn

Aatmn is a dock app for the Sony Xperia Z Ultra C6802 running Android 5.1.1. It runs locally on stock Android and works with an OTG mouse. The core features work with both Macs and the Surface off.

## Install or update

1. Copy the [signed Aatmn APK](https://github.com/saikisri97/Aatmn/releases/latest/download/Aatmn.apk) to the phone’s Downloads folder or a microSD card. If the USB port is in use, reconnect the OTG mouse after the transfer.
2. Open the APK in the phone’s file manager. If prompted, enable **Settings → Security → Unknown sources** for the installation, then restore its previous setting.
3. Choose **Update** if Jarvis Desk or Jarvis OS is already installed. Aatmn uses the same package and signing certificate. Uninstalling clears saved data. Browser notes live in separate storage.
4. Launch Aatmn once on Wi-Fi. The app defaults to proximity controls where available and opens when connected to power. Any charger can trigger it. It also requests a launch after reboot on external power. You may need to unlock the phone first. The top-right sliders let you change these defaults.

## Today and synced calendars

The main noticeboard uses large digital Germany and India times with aligned baselines. Light mode and Dark mode can be switched at the top or through hand controls under Settings → Appearance. Automatic uses light colours from 07:00 to 21:00 Germany time. The appearance choice is saved on the phone.

Version 2.9 adds a scoped public CA certificate to weather HTTPS requests for Android 5.1 and displays per-location errors. Refresh weather works from the noticeboard or hand controls. Weather failures and missing phone location have separate messages.

The GitHub repository contains app code and signed releases. A private calendar feed URL must never be committed there. A future feed connection can store its URL in the phone's private app preferences with backup disabled. That feed connection has not been implemented yet. This version still reads Android's synced calendars.

Version 2.8 arranges Germany clock, schedule, and India clock in three columns. Each clock has weather beneath it. The Germany panel requests the phone's approximate network location while Aatmn is open and sends those coordinates to Open-Meteo for a local forecast. Enable Android Location after installing the update. Missing location or weather is labelled. Indian weather remains fixed to Uppal, Nallagandla and Paramkudi. Forecasts refresh every 30 minutes while the app is in the foreground.

Sign into Google on the Sony through Account settings. A ChatGPT or browser login on another device cannot be transferred into Android calendar sync. Google account setup still requires the setup mouse and the Android account screen.

Version 2.7 gives the noticeboard its own layout, with clocks on the left, schedule on the right and weather at the bottom. Account settings opens Android's account sync page. Add a Google account there, enable Calendar sync and choose Sync now. Then return to Aatmn and choose Refresh. The calendar status checks whether a Google calendar sync adapter exists and whether any calendars have been synced locally.

Browser sign-in alone does not populate Android's calendar database. A phone without Google's calendar sync component cannot supply Google events through this connection. The app reports that condition rather than claiming your cloud calendar is empty.

The noticeboard opens first in Aatmn 2.6. It has large Germany and India clocks and a compact weather strip for Uppal, Nallagandla and Paramkudi. The clocks work offline. Weather needs Wi-Fi and may be unavailable on older Android TLS.

The noticeboard fills the Xperia screen without Android's status or navigation bars. Its older tools remain under hand controls. Hold a palm to open the controls, use a short pass to move through schedule cards, or hold longer to return Home. An OTG mouse can click the noticeboard to open controls during setup. Swipe from the edge if you need Android's system bars.

At 21:00 Germany time the app darkens and stops requesting an always-on screen. It brightens at 06:30 if Android has kept the app running. A locked phone may require waking manually. This does not control charging or enforce an 80% battery limit.

Aatmn 2.4 adds Today to the mode carousel. Sign in to your Google account in Android and enable Calendar sync on the Xperia. Today reads the phone's synced calendars and shows upcoming events. A short palm pass advances to the next card. Hold to open controls, or hold longer to return Home. Aatmn vibrates once when a timed event is within 15 minutes while the app is open.

Today also shows your Aatmn next step as a separate card. Google Tasks and Google Home controls are not connected in this release. Calendar details stay on the phone and are read from Android's Calendar provider.

## Use the front camera if proximity stays Near

1. If you're on Aatmn 2.2, use the setup mouse on Wi-Fi. Open the top-right sliders, choose **Check now → Install app update**, then confirm the update in Android. Version 2.3 adds the camera permission. You can also install the signed APK above over your current app.
2. Open **Desk settings → Hand controls → Front camera**. Camera input is opt-in. The phone remembers the choice and ignores proximity for gestures. Sensor lab still shows the physical proximity reading.
3. Leave Aatmn 2.3 idle on Home on Wi-Fi for the signed dashboard update. When **Palm range · Extended** appears, keep your hand out of view for two seconds in a lit room. With **Clear** showing, face an open palm toward the front camera. Try 10–15 cm away to start, then move nearer until you see **Palm**. Hold until **Release for modes** and move your hand out of view.
4. For Kitchen, make one short pass lasting about half a second and lift away. Hold for the Kitchen cue and release. A 2.5–3 second hold takes you back.

The green camera icon indicates camera use while Aatmn is in the foreground. The app processes preview frames in memory, sends just brightness, detail and colour averages to the local dashboard, and releases the camera when it leaves the foreground. It saves and uploads no images. Choose **Off** or **Proximity sensor** to stop camera input.

### Adjust palm range without a mouse

Make a short pass to open controls. Choose **Settings → Palm range** with waves and holds. The same choices appear in Desk settings. The phone remembers the choice and recalibrates for two seconds after a change.

- **Extended** is the default in Aatmn 2.3 Dashboard 2. Your palm can occupy part of the view.
- **Sensitive** picks up smaller changes. Try this if **Clear** rarely changes to **Palm**. A close pass still works to enter the menus.
- **Close only** keeps the original close-up gesture for busy surroundings.

The camera measures changes in colour, detail and light across the whole view. It cannot measure distance or identify a hand. Other objects or abrupt lighting changes can trigger it. The useful range depends on your lighting and background. For **Too dark**, add room light. For **Unavailable**, close other camera apps and switch Hand controls off and back to Front camera. Camera use draws extra power. Check the charging trend in settings when testing on the dock.

## Switch modes with your hand

When **Hold 1 s for modes** appears on Home or Desk, the switcher is ready. Close any open menus. From any mode, raise a palm in front of the camera or cover the proximity sensor until you see **Release for modes** and move your hand away. The carousel starts on the current mode.

1. Make a short pass to highlight the next mode. Uncover the sensor fully between passes.
2. Hold for 1–2 seconds and release to enter the highlighted mode.
3. To cancel, hold for 2.5–3 seconds and release, or wait 10 seconds. Browsing leaves your timer and active clipboard session intact.

For a quick test from Home, hold, wave once and hold again. The companion should appear in a chef hat. A long hold from this view returns home. If Android speech recognition is available, choose **Speak** and say “Modes”, “Kitchen mode” or “Good night”. For setup and desktop previews, click the Aatmn logo, then use the arrow keys and Enter or Escape.

### Check the proximity sensor

Proximity mode shows a live reading beside **Wave for controls**. With the SONY logo upright, find the [small sensor just left of the front camera](https://www.bhphotovideo.com/lit_files/93400.pdf#page=6). Leave it clear for two seconds (**Far**), cover it for about 1.5 seconds (**Near**) and lift your hand fully (**Far**). Aatmn can use this sequence to open the mode selector even if Android misses the separate gesture timing event.

If it stays **Near**, check whether the case, dock or a screen protector covers the sensor. If it stays **Far**, cover the sensor directly with a fingertip. **No reading** means Android supplied no value after one retry.

## Use Aatmn without a mouse

Once the camera reads **Clear** or proximity reads **Far**, pass a hand in front of it. Each short pass advances the highlight. Hold for about 1–2 seconds and release to choose. Hold for about 2.5–3 seconds and release to go back. Watch the release cue. Holds longer than 3.5 seconds are ignored. Menus close after 25 seconds of inactivity unless you are editing text.

Try **Timer → 5 min focus** or **Launch Orbit**. The menu changes in Sensor lab and Clipboard to expose their controls. During Orbit a pass triggers a roll and the companion lands automatically.

If Android offers speech recognition, choose **Speak** and say “Focus for 20 minutes”, “Remember to buy oats”, “Show notes”, “Sensor lab” or “Launch”. The recognizer may send audio online. It opens only on request. Voice is unavailable during a sharing session because switching apps stops sharing. Without speech, use **Notebook → New note** or **Next step** to choose a letter group, then a letter. **More keys** has numbers, punctuation and case. Choose **Save** when done.

Keep the OTG mouse for setup, system permission dialogs and Android installations. The dashboard can’t unlock Android or dismiss a system prompt.

## Try the seven modes

- **Home** shows the companion. It follows the pointer, waves when clicked, dozes in low light, reacts to a sudden movement and celebrates completed work. Motion sensitivity depends on the desk and dock.
  - **Orbit 03** plays once when the updated phone is idle on Companion, unless reduced motion is enabled. Choose **Launch** or run the command “orbit” to replay the 15-second flight. Click the sky or make a short pass over your selected input for a barrel roll. Choose **Return** or press Back to land early.
- **Desk** stores a next step, searchable notes and timer state on the phone. Try “Next check the figures”, “Focus for 40 minutes”, “Pause”, “Resume timer”, “Stop timer”, “Break”, “Remember to send the draft”, “Where was I?” or “Find draft”. The timer restores after reopening. Keep Aatmn visible for the completion vibration. The daily total counts completed focus sessions. **Speak** appears when Android offers a speech recognizer. The external service may send audio online.
- **Kitchen** provides cooking timers from 1 to 45 minutes through **Wave → Timer**. Camera recognition and grocery tracking are future features.
- **Health** offers 2, 5 and 10 minute stretch breaks. All modes share a single timer, so switching leaves a running or paused countdown in place.
- **Night** shows a sleeping companion with a dim clock or the active countdown. The dimming applies only to Aatmn.
- **Sensor lab** graphs vibration, light, proximity, magnetic field, angular speed and acceleration. Vibration shows the largest change between accelerometer samples in each display interval. Click a channel to see its trace. Freeze a reading to inspect it or reset the history. A dash means no reading yet. These short histories stay in memory.
- **Clipboard** shares text, links and code snippets, up to 64 KiB, with a browser on the same private Wi-Fi. Follow the pairing steps below.

While plugged in, the dashboard keeps the display awake. Compare the starting and current battery percentages in settings after 15–30 minutes to check how well the dock supplies power.

## Pair a browser

1. On the Xperia open **Clipboard → Start 15-minute session**. Use trusted Wi-Fi. The local HTTP connection carries the text and code in cleartext. Keep sensitive content out of the session.
2. On the other device enter the exact address shown, including the port, in a browser. Enter the eight-digit code. Both devices need direct access to one another. Guest Wi-Fi can isolate clients.
3. Select **Send text** in the browser or **Share phone clipboard** on the Xperia. Every paired browser can read and replace the shared text. Use **Copy** or **Save note** on the Xperia to keep a message. For the other direction, copy a notebook entry before sharing it.
4. Use **Stop sharing** to end the session. Leaving the app, changing the Wi-Fi address, five incorrect codes or reaching 15 minutes also closes the session. A new session starts empty. Copied text and saved notes remain on their respective devices.

## Automatic updates on the Xperia

The German vocabulary panel uses a separate public data feed. A scheduled
workflow publishes overlapping three-day windows to the `vocabulary-feed`
branch. Aatmn 3.0 checks for new data on Wi-Fi while open and retains the most
recent successful download for offline use. The current feed focuses on nouns
with an article, plural, English meaning, and a translated usage example.
Cards switch on the hour and half-hour. An expired offline feed repeats until
the phone can refresh it.

Vocabulary is adapted from [English Wiktionary](https://en.wiktionary.org/)
via [Kaikki’s German data](https://kaikki.org/dictionary/German/). The last field
in each feed row is the Wiktionary entry title for contributor attribution.
Dictionary-derived cards are available under
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

Install Aatmn 2.2 or newer once, then leave it open on Wi-Fi. On launch, on return to the foreground and every five minutes while visible, Aatmn checks this repository’s `main` branch. GitHub’s cache may add a few minutes. The sliders in the top right open **Desk settings**. Use **Check now** to request a fresh check and see the dashboard revision.

The companion, commands, layout, sensor graphs and clipboard browser page update automatically. Close settings and leave the app idle for at least ten seconds. Running or paused timers, drafts, open panels, speech, the sensor lab and active sharing postpone the switch. The phone loads the last working dashboard without Wi-Fi. Notes and timers stay in the app’s local storage.

An update to Android code, hardware access or permissions needs a new APK. When a dot appears on the sliders, choose **Desk settings → Install app update** and confirm in Android. If the phone blocks the installer, use the APK instructions above.

Only the updater fetches files from GitHub. It uses HTTPS, checks the signature with the installed app’s public key, and accepts only newer revisions for the same native version. The additional [ISRG Root X1 certificate](https://letsencrypt.org/certificates/) is scoped to the updater for older Android versions. The WebView still has network access blocked. An update that fails to initialize within 15 seconds falls back to the previous dashboard. Native downloads must match the APK digest in the signed update.

## Publish from this checkout

The local pre-commit hook signs the staged pages and adds `release/Aatmn.update` to the same commit. For a dashboard change, edit either page and run

```sh
git add Aatmn.html android/clipboard.html
git commit -m "Update the dashboard"
git push origin main
```

In another trusted checkout with the original key, install the hook once using `install -m 755 android/publish-dashboard.sh .git/hooks/pre-commit` if you have no existing hook. Alternatively run `bash android/publish-dashboard.sh` after staging the pages and before committing. A GitHub web edit or a push without the matching signed file does not reach the phone. The dashboard workflow checks the signature and source files without receiving any private key.

For Android changes, increment the version code and version name in `android/AndroidManifest.xml`, then run

```sh
bash android/build.sh --release
git add Aatmn.html android release/Aatmn.apk
git commit -m "Update Aatmn"
git push origin main
```

The build produces `build/Aatmn.apk` and verifies the Android 5.1 signature against the original Jarvis Desk certificate before copying it to `release/`. A new APK starts at dashboard revision 1. GitHub Actions verifies the new APK and update file on main and publishes the APK to GitHub Releases. Run `bash android/publish-dashboard.sh verify` for offline checks or `bash android/publish-dashboard.sh live` after pushing to verify the GitHub downloads.

The original signing key and password live in the ignored `.jarvis-signing/` folder. Keep a private backup. A new checkout creates a separate key for local test builds. Publishing the existing app requires the original key on the build machine.

This Mac has a local toolchain under the ignored `build/toolchain/` directory. Elsewhere, use JDK 17, Android SDK Platform 22 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK root or set `ANDROID_JAR` and `BUILD_TOOLS` directly. Use `bash android/build.sh` for a test build.

## Web preview

Open `Aatmn.html` in a browser to preview the companion and desk. The installed app supplies sensor readings, power controls and the clipboard server. GitHub Pages is optional. To publish the preview, choose GitHub Actions as the Pages source, then run the web preview workflow manually. Set the repository variable `ENABLE_PAGES` to `true` to publish future pushes automatically. The visible hosted page checks for updates once a minute and defers while timers, dictation, panels or drafts are active.
# Xperia dashboard source

The live noticeboard for the Xperia is maintained on the `main` branch. Use `main` for automatic dashboard updates; `jarvis-local` is the earlier companion prototype.

