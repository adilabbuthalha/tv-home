# tv-home

Clean up an Android TV or Google TV, lock down its privacy, and give it a calm home screen with prayer times, the Hijri date, reminders and weather.

![Home screen in the day](screens/home.png)

![Home screen at night](screens/home-night.png)

![Prayer alert](screens/alert-card.png)

*Screenshots use the example city (New York) from `configure.sh`.*

## What you get
- **A cleaner TV.** Ad channels, promo apps, sponsored rows, auto-installers and the maker's usage reporting are turned off. They're disabled, never uninstalled, so everything comes back with one command.
- **Privacy.** Encrypted DNS blocks ads and trackers for every app. The advertising ID is deleted, "viewing information" and diagnostics are off, and permissions that apps don't need are removed.
- **A new home screen:**
  - clock, the Gregorian date, and the Hijri date (Umm al-Qura calendar)
  - the current prayer period with time left, and a sun path that turns into a moon at night
  - today's prayer times, with the next one lit
  - a card before and at each prayer
  - a week strip with Hijri days
  - weather with a 3-day outlook
  - rotating wallpapers
  - search, an inputs menu, Wi-Fi status, a notification panel and a connection-lost alert
- **It runs on the TV.** Prayer times are calculated on the TV with no prayer-time service. The only outside request is the weather, which sends city-level coordinates to [Open-Meteo](https://open-meteo.com) (free, no account).

## Works on
Android TV 11 or later and Google TV. That covers Hisense, TCL, Sony, Philips and others, plus Chromecast with Google TV and other streaming sticks. Tested on a Hisense A4 (Android TV 11).

Samsung (Tizen), LG (webOS), Roku and VIDAA TVs can't run the custom home screen. On those, the prompt does the privacy and clean-up steps in Settings only.

## The easy way: let Claude Code do it
1. On the TV, go to Settings > Device Preferences > About and click **Build** 7 times. Then go to Developer options and turn on **USB debugging** (and **Network debugging** if your TV shows it).
2. On a Mac or PC on the same Wi-Fi, install [Claude Code](https://claude.com/claude-code) and `adb` (Android platform tools), then clone this repo.
3. Open Claude Code in this folder and paste in [`PROMPT.md`](PROMPT.md). It asks you some questions first (your city, prayer method, the apps you want to keep, reminders, privacy). Then it backs up the TV and does the rest, showing you each list before it changes anything.

## The manual way
```bash
./backup.sh <tv-ip>                       # always first: saves the TV's state to backup/
./configure.sh 40.71 -74.01 ISNA standard 10 fahrenheit   # your city, method, Asr, alert minutes, units
./launcher/build.sh                       # needs the Android SDK build-tools 35 and platform 34
adb -s <tv-ip>:5555 install -r launcher/build/Home.apk
adb -s <tv-ip>:5555 shell cmd package set-home-activity io.home.tv/.MainActivity
```
`examples/disable-list-hisense-android-tv-11.txt` shows what was turned off on one TV and why. Package names differ by brand, so check every line against your own TV before you disable anything, and add each package you disable to `backup/disabled-by-us.txt`.

Methods in `configure.sh` are ISNA, MWL, Egypt, Karachi and Tehran. Asr is either standard or hanafi.

## Undo everything
```bash
./restore.sh <tv-ip>
```
This re-enables every app that was turned off, restores the animation speeds and permissions, resets the DNS, puts the original home screen back and removes this one. USB debugging needs to still be on.

## Debug helpers
- Preview another time of day: `adb shell setprop debug.hometv.shift <minutes>` (reset with `0`).
- Test an alert: `adb shell am broadcast -n io.home.tv/.PrayerAlerts -a io.home.tv.PRAYER_ALERT --es name Asr --ez lead true --el at <now ms> --el prayer <ms>`
- Print what's on screen: `ANDROID_SERIAL=<tv-ip>:5555 tools/ui.sh`

## Safety
- Apps are disabled, never uninstalled. Nothing is factory reset.
- `backup/` holds your TV's serial number and device IDs. It's in `.gitignore`: don't publish it.
- Use city-level coordinates (2 decimals), not your exact address.
- YouTube's own in-video ads can't be blocked by DNS.
- You use this at your own risk. If your TV behaves oddly, run `restore.sh`.

## Ideas and contributions welcome
- A settings screen on the TV, so you can change the city and method without rebuilding.
- More prayer methods: Umm al-Qura and Gulf (Isha a fixed time after Maghrib), and Moonsighting Committee.
- An optional adhan or chime sound, with quiet hours.
- Ramadan suhoor and iftar countdowns, Jumu'ah and white-days reminders.
- Personal reminders (medication, calls) in the same card style.
- An Arabic interface and a larger-text mode.
- Family photo wallpapers from a USB stick or a local folder, never a cloud.
- Ready-made disable lists for TCL, Sony, Philips and Chromecast with Google TV.

Open an issue or a pull request. Please don't include anything from your own `backup/` folder.

## Licence
The code is MIT licensed (see [LICENSE](LICENSE)). The wallpaper photos keep their own Creative Commons licences, listed in [launcher/CREDITS.txt](launcher/CREDITS.txt).
