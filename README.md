# tv-home

Turn a smart TV into a calm, private home screen with prayer times, the Hijri date, reminders and weather. It also cleans out the ad junk and locks down tracking.

You don't need to code. Paste one prompt into Claude Code, answer its questions about your TV and your family, and it builds and sets up your TV for you, asking before every change.

![Home screen in the day](screens/home.png)

![Home screen at night](screens/home-night.png)

![Prayer alert](screens/alert-card.png)

*The screenshots use the example city (New York).*

## Get started
1. Install [Claude Code](https://claude.com/claude-code) on a Mac, Windows or Linux computer on the same Wi-Fi as the TV.
2. Open it in an empty folder and paste in [`PROMPT.md`](PROMPT.md).
3. Answer its questions: your TV, who watches it, the apps to keep, your city, prayer alerts, reminders, wallpapers and privacy choices.
4. It walks you through turning on debugging on the TV, backs the TV up, shows you every change before making it, then builds and installs your home screen.

The step-by-step version, with tips for filming it, is in [`TUTORIAL.md`](TUTORIAL.md).

## Check your TV first

| Your TV | Clean-up and privacy | Prayer home screen |
|---|---|---|
| Google TV (Chromecast with Google TV, TCL, Sony, Hisense, Philips) | Yes | Yes, it replaces the home screen. Google TV ranks its own home above any app, so `install.sh` tells you and `DISABLE_STOCK_HOME=1 ./install.sh <tv-ip>` turns it off (reversible). Tested on a Philips 75PQT8169 (Android 11) |
| Android TV, Android 8 or later | Yes | Yes, it replaces the home screen (tested on a Hisense A4, Android TV 11) |
| Amazon Fire TV (Fire OS 7 or 8) | Partly: some Amazon apps can't be turned off | As an app: Amazon keeps its own home screen, but the prayer alerts still pop up over anything you're watching |
| Android TV older than Android 8 | Yes | No |
| Samsung (Tizen), LG (webOS), Roku, Hisense VIDAA | Settings only | No. A cheap Google TV streaming device plugged into the TV works instead |

Not sure what you have? Look in Settings > About on the TV.

## What you get
- **A cleaner TV.** Ad channels, promo apps, sponsored rows, auto-installers and the maker's usage reporting are turned off. They're disabled, never uninstalled, so everything comes back with one command.
- **Privacy.** Encrypted DNS blocks ads and trackers for every app. The advertising ID is deleted, "viewing information" and diagnostics are off, and permissions that apps don't need are removed.
- **A new home screen:**
  - clock, the Gregorian date and the Hijri date (Umm al-Qura calendar)
  - the current prayer period with time left, and a sun path that turns into a moon at night
  - today's prayer times, with the next one lit
  - a card before and at each prayer
  - a week strip with Hijri days
  - weather with a 3-day outlook
  - rotating wallpapers
  - search, an inputs menu, Wi-Fi status, a notification panel and a connection-lost alert
  - a soft chime at prayer time (silent at Fajr), made in code with no sound file
  - a Jumu'ah reminder on Fridays
  - a suhoor and iftar countdown, shown only in Ramadan
  - Eid and other Islamic dates marked on the week strip, and a "next occasion" line
  - a daily ayah or dua card (Arabic and English; the text comes from verified Quran sources, see `launcher/src/io/home/tv/Ayahs.java`)
  - night mode (warmer and dimmer from an hour you choose until Fajr)
  - a dock you can reorder (`DOCK=...`) and names for your HDMI inputs (`INPUT_NOTES=...`)
  - anything else you ask for when the prompt asks its questions (reminders, larger text, Arabic)
- **It runs on the TV.** Prayer times are calculated on the TV, using the usual method for your country unless you pick another. The only outside request is the weather, which sends city-level coordinates to [Open-Meteo](https://open-meteo.com) (free, no account).

## Undo everything
```bash
./restore.sh <tv-ip>
```
This re-enables every app that was turned off, gives back removed permissions, puts every changed setting (DNS, Wi-Fi and Bluetooth scanning, usage reporting, animation speeds) back to the value it had before, restores the original home screen and removes this one. It also lists anything that was switched by hand in the TV's menus, so you can flip it back. Debugging needs to still be on.

## Doing it by hand
```bash
./backup.sh <tv-ip>                                   # always first: saves the TV's state to backup/
./configure.sh 40.71 -74.01 ISNA standard 10 fahrenheit  # your city, method, Asr, alert minutes, units
./launcher/build.sh                                   # needs Java 17 and Android SDK build-tools 35 + platform 34
./install.sh <tv-ip>                                  # installs it and makes it the home screen
```
- `<tv-ip>` is the TV's IP address, like `192.168.1.50`. For a TV paired with Wireless debugging, use `192.168.1.50:<port>` instead.
- On Windows, run the scripts inside WSL (Ubuntu). Git Bash also works if `adb`, a JDK 17 and `zip` are on the PATH, `ANDROID_HOME` is set in Windows style (`C:/Users/you/Android/Sdk`), and you run `export MSYS_NO_PATHCONV=1` before the adb scripts (otherwise Git Bash rewrites paths such as `/data`).
- Optional extras for `configure.sh` are environment variables, for example: `DOCK="com.netflix.ninja,livetv,com.google.android.youtube.tv,apps,settings" JUMUAH_LABEL="1:15 pm" INPUT_NOTES="HDMI 1=PlayStation 5" NIGHT_FROM=21 ./configure.sh ...` (run `./configure.sh` with no arguments to see them all).
- Change settings with `tools/setting.sh <tv-ip> global private_dns_mode hostname` (and so on) instead of a bare `adb shell settings put`. It records the change so `restore.sh` can put the original value back.
- `examples/` shows what was turned off on one TV and why. Package names differ by brand, so check each line against your own TV.
- Run `./configure.sh` with no arguments to see every option, including the prayer methods and the minute offsets that match your masjid.

## Debug helpers
- Preview another time of day: `adb shell setprop debug.hometv.shift <minutes>` (reset with `0`).
- Test an alert: `adb shell am broadcast -n io.home.tv/.PrayerAlerts -a io.home.tv.PRAYER_ALERT --es name Asr --ez lead true --el at <now ms> --el prayer <ms>`
- Print what's on screen: `ANDROID_SERIAL=<tv-ip>:5555 tools/ui.sh`

## Safety
- Apps are disabled, never uninstalled. Nothing is factory reset.
- `backup/` holds your TV's serial number and device IDs, and `my-tv/` holds your own notes and screenshots. Both are in `.gitignore`: don't publish them.
- Use city-level coordinates (2 decimals), not your exact address.
- YouTube's own in-video ads can't be blocked by DNS.
- You use this at your own risk. If your TV behaves oddly, run `restore.sh`.

## Add something cool
The prompt builds each person's TV. This repo is where the good ideas get shared, so everyone's next setup gets them for free. Some ideas:
- a settings screen on the TV, so you can change the city without rebuilding
- an adhan or chime sound, with quiet hours
- Ramadan suhoor and iftar countdowns, Jumu'ah and white-days reminders
- personal reminders (medication, calls) in the same card style
- an Arabic interface and a larger-text mode
- family photo wallpapers from a USB stick or a local folder, never a cloud
- disable lists for more TVs (TCL, Sony, Philips, Chromecast, Fire TV)

How to send one is in [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Licence
The code is MIT licensed (see [LICENSE](LICENSE)). The wallpaper photos keep their own Creative Commons licences, listed in [launcher/CREDITS.txt](launcher/CREDITS.txt).
