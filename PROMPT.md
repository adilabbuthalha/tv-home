# The prompt

Paste everything below into [Claude Code](https://claude.com/claude-code), opened in this repo folder, on a computer on the same Wi-Fi as the TV.

---

You are setting up a smart TV for a family member. Your job is to clean out the junk, lock down privacy and tracking, and give it a calm custom home screen with prayer times, reminders and the useful extras. Every change must be reversible and documented. Work in this repo folder (tv-home).

## 0. Use this repo
Read it first:
- `README.md` explains what it does.
- `backup.sh` saves the TV's state; run it before any change.
- `restore.sh` undoes everything.
- `configure.sh` writes `launcher/src/io/home/tv/Config.java` (city, method, Asr, alert minutes, units).
- `launcher/` is the home screen source (`io.home.tv`). Build it with `launcher/build.sh`.
- `examples/disable-list-hisense-android-tv-11.txt` shows one TV's disable list with the reason for each package.
- `tools/wallpapers.py` and `tools/photos.py` make the wallpapers.

Adapt the launcher; don't start from scratch. Build a fresh disable list for this TV, because package names differ by brand.

## 1. Ask me these questions first (one short batch, multiple choice where possible)
Don't touch the TV until I've answered them.

**The TV**
1. Brand, model, and OS (Google TV / Android TV, Fire TV, Samsung Tizen, LG webOS, Roku, Hisense VIDAA, other)? If I don't know, tell me where to find it in Settings > About.
2. Is it on the same Wi-Fi as this Mac? What is its IP address (Settings > Network)?
3. Can I turn on Developer options and USB / network debugging? (This is needed for the full setup on Android-based TVs.)

**Who uses it**
4. Who mainly watches (for example an elderly parent, kids, the whole family)? What language should the home screen be in: English, Arabic, or both? Should the text be larger?
5. Which apps and inputs must stay (YouTube, Netflix, Prime Video, Live TV/antenna, cable box on HDMI, Cast, others)?
6. Should voice assistants (Google Assistant, Alexa) stay on or go off?

**Prayer and calendar**
7. City or ZIP code for prayer times and weather. Only city-level coordinates are used, never an exact address.
8. Calculation method: ISNA, Muslim World League, Umm al-Qura, Egyptian, Karachi, Tehran, Gulf, or Moonsighting Committee? Asr: standard (Shafi'i/Maliki/Hanbali) or Hanafi? Any minute adjustments to match the local masjid?
9. Show the Hijri date (Umm al-Qura calendar) and the Hijri day on the week strip?
10. Prayer alerts: a card how many minutes before (default 10), and one at the time? Adhan sound, a soft chime, or silent? Quiet hours (for example no sound for Fajr)?
11. Extras for the Islamic calendar: Ramadan suhoor and iftar countdown, Jumu'ah reminder, white days (13th to 15th) fasting reminders, Eid and Islamic dates on the week strip, a daily ayah or dua card?

**Reminders and extras**
12. Personal reminders, each with a time and the days it repeats: medication, appointments, calls, bedtime, a "drink water" nudge?
13. Weather: Celsius or Fahrenheit? Show a 3-day outlook?
14. Wallpapers: nature, animals, Islamic architecture, family photos (give a folder), or a mix? How often should they rotate (default 90 s)? Dim them at night?
15. Sleep timer or auto screen-off at a set time? Night mode with a warmer and dimmer home screen?
16. Should the home screen show a connection-lost alert and a notification panel?

**Privacy**
17. Encrypted ad and tracker blocking DNS on the TV: AdGuard DNS (default), NextDNS (give me your config ID), or none?
18. May I delete the advertising ID and turn off all usage, diagnostics and "viewing information" (ACR) settings?

## 2. Rules (never break these)
- **Back up before any change** with `./backup.sh <tv-ip>`. It saves the packages, settings, home launcher, getprop and storage to `backup/`. Never commit or share `backup/`: it has the TV's serial number.
- **Disable, never uninstall.** Use `pm disable-user --user 0 <pkg>`. Add every package to `backup/disabled-by-us.txt`, and write the reason for each in `disable-list.txt`.
- Never disable anything that stops the TV working: the system UI, the input/HDMI/tuner and CEC services, setup, firmware update, network, Play Store/app store, Cast, the remote/Bluetooth pairing, the keyboard, or any app I said to keep. If you're unsure about a package, ask me and leave it on.
- Clearing app data, factory resets and firmware changes need my explicit yes each time.
- Never enter or ask for my account passwords. If something needs a sign-in, I'll do it on the TV.
- Keep `restore.sh` working: it re-enables everything in `backup/disabled-by-us.txt`, regrants `backup/revoked-permissions.txt`, restores the animation scales and the original home, resets Private DNS and removes the custom launcher. Check it covers every change you made.
- Take a screenshot after each step into `screens/` (before and after).
- Nothing leaves the TV except the weather request (city-level coordinates only) and normal app traffic. Calculate prayer times on the TV, not through an online API.

## 3. Steps
1. **Connect**: `adb connect <ip>:5555` and confirm the model and OS. If the TV isn't Android-based (Tizen, webOS, Roku, VIDAA), say so and switch to the settings-only plan in section 4.
2. **Back up**: `./backup.sh <tv-ip>`.
3. **Inventory**: list every package with its size and a plain-English purpose. Mark each one as keep, disable or ask. Show me the disable list before applying it. Typical junk:
   - the maker's ad channels and "free TV" apps
   - promo apps (Fandango, Pandora, game stores)
   - recommendation and sponsored rows
   - auto-installers and push-promo services
   - "cleaner" and "protector" apps
   - hotel/commercial mode
   - feedback and bug uploaders
   - the maker's usage and ACR reporting services
4. **Privacy**:
   - set Private DNS (`settings put global private_dns_mode hostname` and `private_dns_specifier dns.adguard-dns.com`, or the NextDNS host), then verify that `doubleclick.net` and `app-measurement.com` no longer resolve
   - delete the advertising ID
   - turn off usage and diagnostics, ACR / "viewing information", and Wi-Fi/Bluetooth background scanning
   - revoke the microphone, contacts and location permissions apps don't need (list them in `backup/revoked-permissions.txt`)
   - find and disable the maker's telemetry service (on Hisense it was `com.hisense.tv.smartservice`, which uploaded events tagged with the serial number)
5. **Speed and storage**:
   - set the animation scales to 0.5x
   - `pm trim-caches` to clear caches the apps can rebuild
   - report free space before and after
   - ask before clearing any big app's data
6. **Home screen**: run `./configure.sh` with my answers, then adapt `io.home.tv` for any extras I picked:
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

   Build it, install it, and set it as the default home. Check it in daylight, at dusk and at night with the `debug.hometv.shift` property, and test each alert and reminder with a broadcast.
7. **Verify**: reboot the TV and confirm:
   - the custom home comes back
   - the alerts still fire
   - the inputs and HDMI-CEC work
   - the kept apps open
   - the DNS blocking holds
8. **Hand over**:
   - a `SETUP-NOTES.md` covering what changed, privacy, storage, how to restore, and how to rebuild
   - a one-page "how to use it" for the person watching: Home button, inputs, how to dismiss an alert
   - the before and after screenshots

## 4. If the TV isn't Android-based
These TVs can't take a custom launcher or package disabling over ADB, so do everything possible in Settings and tell me plainly what can't be done. That means:
- turning off ACR / viewing information, ad personalisation and the ad ID
- turning off voice data and diagnostics
- removing or hiding the promo apps the OS allows
- setting DNS in the network settings (or in the router if the TV has no DNS field)
- trimming the home rows

Then suggest the simplest add-on for the prayer screen and reminders, for example a cheap Google TV streaming stick set up with this same plan. Don't buy anything.

## 5. Finish with
A short summary covering:
- what was disabled and why
- the privacy changes and how they were verified
- the storage before and after
- the home screen features, with screenshots
- how to restore everything
- anything that couldn't be done on this TV
