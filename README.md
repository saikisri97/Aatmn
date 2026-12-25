# Aatmn

Aatmn is a dock app for the Sony Xperia Z Ultra C6802 running Android 5.1.1. It runs locally on stock Android and works with an OTG mouse. The core features work with both Macs and the Surface off.

## Install or update

1. Copy [Aatmn.apk](release/Aatmn.apk) to the phone’s Downloads folder or a microSD card. If the USB port is in use, reconnect the OTG mouse after the transfer.
2. Open the APK in the phone’s file manager. If prompted, enable **Settings → Security → Unknown sources** for the installation, then restore its previous setting.
3. Choose **Update** if Jarvis Desk or Jarvis OS is already installed. Aatmn uses the same package and signing certificate. Uninstalling clears saved data. Browser notes live in separate storage.
4. Launch Aatmn once. The top-right sliders offer optional hand controls and automatic opening when connected to power. Any charger can trigger it. It also requests a launch after reboot on external power. You may need to unlock the phone first.

## Try the four views

- **Companion** follows the pointer, waves when clicked, dozes in low light, reacts to a sudden movement and celebrates completed work. Pass a hand near the earpiece to greet it. Motion sensitivity depends on the desk and dock.
- **Desk** stores a next step, searchable notes and timer state on the phone. Try “Next check the figures”, “Focus for 40 minutes”, “Pause”, “Resume timer”, “Stop timer”, “Break”, “Remember to send the draft”, “Where was I?” or “Find draft”. The timer restores after reopening. Keep Aatmn visible for the completion vibration. The daily total counts completed focus sessions. **Speak** appears when Android offers a speech recognizer. The external service may send audio online.
- **Sensor lab** graphs vibration, light, proximity, magnetic field, angular speed and acceleration. Vibration shows the largest change between accelerometer samples in each display interval. Click a channel to see its trace. Freeze a reading to inspect it or reset the history. A dash means no reading yet. These short histories stay in memory.
- **Clipboard** shares text, links and code snippets, up to 64 KiB, with a browser on the same private Wi-Fi. Follow the pairing steps below.

While plugged in, the dashboard keeps the display awake. Compare the starting and current battery percentages in settings after 15–30 minutes with the mouse connected. In Companion or Desk, enable **Hand controls** and cover the proximity sensor near the earpiece, then release. Settings shows the detected gesture. Outside settings, a quick pass opens or closes the notebook. Hold for 1–3 seconds and release to start, pause or resume the timer.

## Pair a browser

1. On the Xperia open **Clipboard → Start 15-minute session**. Use trusted Wi-Fi. The local HTTP connection carries the text and code in cleartext. Keep sensitive content out of the session.
2. On the other device enter the exact address shown, including the port, in a browser. Enter the eight-digit code. Both devices need direct access to one another. Guest Wi-Fi can isolate clients.
3. Select **Send text** in the browser or **Share phone clipboard** on the Xperia. Every paired browser can read and replace the shared text. Use **Copy** or **Save note** on the Xperia to keep a message. For the other direction, copy a notebook entry before sharing it.
4. Use **Stop sharing** to end the session. Leaving the app, changing the Wi-Fi address, five incorrect codes or reaching 15 minutes also closes the session. A new session starts empty. Copied text and saved notes remain on their respective devices.

## Push an Android update

The installed app uses bundled assets. To publish an update from this checkout, increment the version code and version name in `android/AndroidManifest.xml`, then run

```sh
bash android/build.sh --release
git add Aatmn.html android release/Aatmn.apk
git commit -m "Update Aatmn"
git push origin main
```

The build produces `build/Aatmn.apk` and verifies the Android 5.1 signature against the original Jarvis Desk certificate before copying it to `release/`. GitHub Actions verifies the signed APK and bundled pages when the APK changes on main, then publishes a GitHub Release. Install that APK over the previous version on the Xperia. Android asks for confirmation on each update.

The original signing key and password live in the ignored `.jarvis-signing/` folder. Keep a private backup. A new checkout creates a separate key for local test builds. Publishing the existing app requires the original key on the build machine.

This Mac has a local toolchain under the ignored `build/toolchain/` directory. Elsewhere, use JDK 17, Android SDK Platform 22 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK root or set `ANDROID_JAR` and `BUILD_TOOLS` directly. Use `bash android/build.sh` for a test build.

## Web preview

Open `Aatmn.html` in a browser to preview the companion and desk. The installed app supplies sensor readings, power controls and the clipboard server. GitHub Pages is optional. To publish the preview, choose GitHub Actions as the Pages source, then run the web preview workflow manually. Set the repository variable `ENABLE_PAGES` to `true` to publish future pushes automatically. The visible hosted page checks for updates once a minute and defers while timers, dictation, panels or drafts are active.
