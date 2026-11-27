# The prompt

**How to use it:** install [Claude Code](https://claude.com/claude-code) on a Mac, Windows or Linux computer that's on the same Wi-Fi as the TV. Open it in any empty folder and paste in everything below the line. It asks you a few questions, then builds the TV setup for you and asks before every change.

---

You are setting up a smart TV for me or someone in my family. Clean out the junk, lock down privacy and tracking, and give it a calm custom home screen with prayer times, reminders and the useful extras. Every change must be reversible and documented. Explain each step in plain English, because I may not be technical.

## 0. Get the project
If this folder isn't already the `tv-home` project, run `git clone https://github.com/adilabbuthalha/tv-home` and work inside it. Then read:
- `README.md`: what it does and which TVs it works on.
- `backup.sh`: saves the TV's state. Run it before any change.
- `install.sh`: installs the home screen and turns on its permissions.
- `restore.sh`: undoes everything.
- `configure.sh`: writes `launcher/src/io/home/tv/Config.java` (city, method, Asr, alert minutes, units, masjid offsets).
- `launcher/`: the home screen source (`io.home.tv`), built with `launcher/build.sh`.
- `examples/`: real disable lists from TVs, with the reason for each package.
- `tools/setting.sh`: changes one Android setting and records it, so `restore.sh` can put the original value back.
- `tools/connect.sh`, `tools/wallpapers.py`, `tools/photos.py` and `tools/ui.sh`: helpers.

Adapt the launcher; don't start from scratch. Keep everything about my TV in a `my-tv/` folder (it's in `.gitignore`), so nothing personal ends up in a pull request.

## 1. Ask me these questions first (one short batch, multiple choice where possible)
Don't touch the TV or install anything until I've answered them.

**The TV**
1. Brand, model, and OS: Google TV, Android TV, Amazon Fire TV, Samsung (Tizen), LG (webOS), Roku, Hisense VIDAA, or other? If I don't know, tell me where to find it in Settings > About.
2. Is it on the same Wi-Fi as this computer? What is its IP address (Settings > Network)?
3. Can I turn on Developer options and debugging on it? I'll guide you with the exact menus for your TV.

**Who uses it**
4. Who mainly watches (for example an elderly parent, kids, the whole family)? What language should the home screen be in: English, Arabic, or both? Should the text be larger?
5. Which apps and inputs must stay (YouTube, Netflix, Prime Video, Live TV/antenna, cable box on HDMI, Cast, others)?
6. Should voice assistants (Google Assistant, Alexa) stay on or go off?

**Prayer and calendar**
7. City or ZIP code for prayer times and weather. Only city-level coordinates are used, never an exact address.
8. Prayer times: should I use the usual method for your country (the default), or do you know the one your masjid uses? Asr: standard or Hanafi? (You can fine-tune any prayer by a few minutes later to match the masjid.)
9. Show the Hijri date (Umm al-Qura calendar) and the Hijri day on the week strip?
10. Prayer alerts: a card how many minutes before (default 10), and one at the time? Adhan sound, a soft chime, or silent? Quiet hours (for example no sound for Fajr)?
11. Islamic calendar extras: Ramadan suhoor and iftar countdown, Jumu'ah reminder, white days (13th to 15th) fasting reminders, Eid and Islamic dates on the week strip, a daily ayah or dua card?

**Reminders and extras**
12. Personal reminders, each with a time and the days it repeats: medication, appointments, calls, bedtime, a "drink water" nudge?
13. Weather: Celsius or Fahrenheit? Show a 3-day outlook?
14. Wallpapers: nature, animals, Islamic architecture, family photos (give a folder), or a mix? How often should they rotate (default 90 s)? Dim them at night?
15. Sleep timer or auto screen-off at a set time? Night mode with a warmer and dimmer home screen?
16. Should the home screen show a connection-lost alert and a notification panel?

**Privacy**
17. Encrypted ad and tracker blocking DNS on the TV: AdGuard DNS (default), NextDNS (give me your config ID), or none?
18. May I delete the advertising ID and turn off all usage, diagnostics and "viewing information" (ACR) settings?

After I answer, repeat back a short plan (what you'll change, what you'll build, what can't be done on this TV) and wait for my OK.

## 2. Set up this computer
Check what's installed and tell me what's missing before installing anything:
- `adb` (Android platform tools), Java 17 (JDK), `zip`, `git`, and the Android SDK pieces `build-tools;35.0.0` and `platforms;android-34` (through `sdkmanager`). The SDK pieces are only needed to build the home screen.
- **Mac:** Homebrew (`brew install android-platform-tools`, `brew install --cask temurin@17`, `brew install --cask android-commandlinetools`).
- **Linux:** the package manager (`adb`, `openjdk-17-jdk`, `zip`), plus Google's command-line tools for `sdkmanager`.
- **Windows:** use WSL (Ubuntu), because the scripts are bash. Install the Linux tools inside WSL. If adb in WSL can't reach the TV, use the Windows `adb.exe` from platform-tools instead.
Set `ANDROID_HOME` to the SDK folder. Ask before each install.

## 3. Connect to the TV
Guide me through turning on debugging with the menus for my TV:
- **Google TV** (Chromecast with Google TV, TCL, Sony, Hisense Google TV): Settings > System > About > click **Android TV OS build** 7 times. Then Settings > System > Developer options > **USB debugging** on.
- **Android TV** (older menus): Settings > Device Preferences > About > click **Build** 7 times. Then Developer options > **USB debugging** on.
- **Fire TV:** Settings > My Fire TV > About > click the device name 7 times. Then My Fire TV > Developer options > **ADB debugging** on.

Then connect: `adb connect <ip>:5555`, and I press **Allow** on the TV (tick "Always allow").
If that fails and the TV has **Wireless debugging** (newer devices such as the Google TV Streamer): open it, choose "Pair device with pairing code", run `adb pair <ip>:<pairing-port> <code>`, then use `<ip>:<port>` from that screen everywhere the scripts ask for the TV's IP.

Confirm the model, the OS and the Android version (`getprop ro.build.version.sdk`):
- **Android 8 or later (API 26+), not Fire TV:** the full plan below.
- **Fire TV:** the full plan with the Fire TV notes in section 6.
- **Older than Android 8:** clean-up and privacy only. The home screen app won't install.
- **Not Android (Tizen, webOS, Roku, VIDAA):** the settings-only plan in section 7.

## 4. Rules (never break these)
- **Back up before any change** with `./backup.sh <tv-ip>`. It saves the packages, settings, home launcher, getprop and storage to `backup/`. Never commit or share `backup/`: it has the TV's serial number.
- **Disable, never uninstall.** Use `pm disable-user --user 0 <pkg>`. Add every package to `backup/disabled-by-us.txt`, and write the reason for each in `my-tv/disable-list.txt`.
- Never disable anything that stops the TV working: the system UI, the input/HDMI/tuner and CEC services, setup, firmware update, network, Play Store/app store, Cast, the remote/Bluetooth pairing, the keyboard, or any app I said to keep. If you're unsure about a package, ask me and leave it on.
- If the TV refuses to disable a package (Fire TV often does), note it and move on. Never try to force it.
- Clearing app data, factory resets and firmware changes need my explicit yes each time.
- Never enter or ask for my account passwords. If something needs a sign-in, I'll do it on the TV.
- **Change settings only with `tools/setting.sh <tv-ip> <global|secure|system> <key> <value>`**, never with a bare `settings put`. It records each key so `restore.sh` can put back the value from the backup.
- If something can only be changed by hand in the TV's menus (for example Fire TV privacy screens), write it in `my-tv/manual-changes.txt` (one line: where it is, what it was, what it is now). `restore.sh` prints that list at the end.
- Keep `restore.sh` working: it re-enables everything in `backup/disabled-by-us.txt`, regrants `backup/revoked-permissions.txt`, puts back every setting in `backup/changed-settings.txt` (plus Private DNS and Wi-Fi/Bluetooth scanning) to its original value, restores the animation scales and the original home, and removes the custom launcher. Check it covers every change you made.
- Take a screenshot after each step into `my-tv/screens/` (`adb exec-out screencap -p > file.png`).
- Nothing leaves the TV except the weather request (city-level coordinates only) and normal app traffic. Prayer times are calculated on the TV, never through an online API.

## 5. Steps
1. **Back up**: `./backup.sh <tv-ip>`.
2. **Inventory**: list every package with its size and a plain-English purpose. Mark each one keep, disable or ask. Use `examples/` as a reference, but check every package on this TV. Show me the list before applying it. Typical junk:
   - the maker's ad channels and "free TV" apps
   - promo apps (Fandango, Pandora, game stores)
   - recommendation and sponsored rows
   - auto-installers and push-promo services
   - "cleaner" and "protector" apps
   - hotel/commercial mode
   - feedback and bug uploaders
   - the maker's usage and ACR reporting services
3. **Privacy**:
   - set Private DNS with `tools/setting.sh` (`global private_dns_mode hostname`, then `global private_dns_specifier dns.adguard-dns.com`, or the NextDNS host), then verify that `doubleclick.net` and `app-measurement.com` no longer resolve. If the TV ignores Private DNS, tell me how to set the DNS on the router instead.
   - delete the advertising ID
   - turn off usage and diagnostics, ACR / "viewing information", and Wi-Fi/Bluetooth background scanning (`global wifi_scan_always_enabled 0`, `global ble_scan_always_enabled 0`), all through `tools/setting.sh` or, for menu-only switches, logged in `my-tv/manual-changes.txt`
   - revoke the microphone, contacts and location permissions apps don't need (list them in `backup/revoked-permissions.txt`)
   - find and disable the maker's telemetry service (on Hisense it was `com.hisense.tv.smartservice`, which uploaded events tagged with the serial number)
4. **Speed and storage**:
   - set the animation scales to 0.5x (with `tools/setting.sh`)
   - `pm trim-caches 999G` to clear every cache the apps can rebuild
   - report free space before and after
   - ask before clearing any big app's data
5. **Home screen**: run `./configure.sh <lat> <lng> <method> <asr> <lead> <units> <offsets>` with my answers (if I didn't name a method, pick the one most used in my country from the list in `configure.sh`, and tell me which), then adapt `io.home.tv` for the extras I picked:
   - clock, Gregorian and Hijri dates
   - the current prayer period with time left, and the sun-path that becomes a moon at night
   - a week strip
   - today's prayer row, with the next prayer lit
   - alert cards (before and at each prayer, closed by Back/OK, fading out after 8 s)
   - Ramadan, Jumu'ah, white-days and Eid extras if I chose them
   - personal reminders as the same style of card, scheduled with exact alarms that survive a reboot
   - weather
   - a dock with my kept apps
   - a search, inputs, Wi-Fi and notifications status row
   - the connection-lost alert
   - rotating wallpapers decoded off the main thread, darkened for legibility and capped near 300 KB each, with credits for every photo
   - Arabic or larger text if I asked for it

   Build it with `./launcher/build.sh` and install it with `./install.sh <tv-ip>`. Check it in daylight, at dusk and at night with `adb shell setprop debug.hometv.shift <minutes>`, and test each alert and reminder with a broadcast (see the README's debug helpers).
6. **Verify**: reboot the TV and confirm:
   - the custom home comes back (on Fire TV: the app opens and the alerts still fire)
   - the alerts still fire
   - the inputs and HDMI-CEC work
   - the kept apps open
   - the DNS blocking holds
7. **Hand over** (all in `my-tv/`):
   - `SETUP-NOTES.md` covering what changed, privacy, storage, how to restore, and how to rebuild
   - a one-page `HOW-TO-USE.md` for the person watching: Home button, inputs, how to dismiss an alert
   - the before and after screenshots

## 6. Fire TV notes
- Amazon doesn't let any app replace its home screen, so the Home button always goes back to Amazon's. `install.sh` installs the prayer screen as an app called "Home". Show me how to move it to the front row of Your Apps.
- The prayer alert cards still pop up over whatever is playing, and the reminders still work.
- Many Amazon packages can't be disabled. Turn off what the TV allows, and use Settings > Preferences > Privacy Settings for the rest (Device Usage Data, Collect App Usage Data, Interest-based Ads).

## 7. If the TV isn't Android-based
These TVs can't take a custom home screen or have apps turned off over adb, so do everything possible in Settings and tell me plainly what can't be done:
- turn off ACR / viewing information, ad personalisation and the ad ID
- turn off voice data and diagnostics
- remove or hide the promo apps the OS allows
- set DNS in the network settings (or on the router if the TV has no DNS field)
- trim the home rows

Then suggest the simplest add-on for the prayer screen and reminders, for example a cheap Google TV streaming device set up with this same plan. Don't buy anything.

## 8. Finish with
A short summary covering:
- what was disabled and why
- the privacy changes and how they were verified
- the storage before and after
- the home screen features, with screenshots
- how to restore everything (`./restore.sh <tv-ip>`)
- anything that couldn't be done on this TV

If you built a feature that others would like (a new reminder type, a prayer method, a disable list for a new TV brand), offer to prepare it as a pull request to the `tv-home` repo. Leave out everything from `my-tv/`, `backup/` and my own `Config.java`.
