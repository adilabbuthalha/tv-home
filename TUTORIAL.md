# Tutorial: set up your TV with Claude Code and adb

About 30 to 45 minutes. You need the TV, a Mac or PC on the same Wi-Fi, and the TV remote.

## 1. Turn on debugging on the TV (5 min)
1. Go to **Settings > System > About** (on some TVs it's **Settings > Device Preferences > About**).
2. Scroll to **Build** and click it 7 times until it says "You are now a developer".
3. Go back to **Developer options** and turn on **USB debugging**. If you see **Network debugging** or **Wireless debugging**, turn that on too.
4. Find the TV's IP address under **Settings > Network & Internet > (your Wi-Fi)**. It looks like `192.168.x.x`.

## 2. Install the tools on your computer (10 min)
- **adb** (Android platform tools):
  - Mac: `brew install android-platform-tools`
  - Windows: download "SDK Platform-Tools" from developer.android.com and unzip it
- **Claude Code:** follow the install steps at https://claude.com/claude-code
- **This repo:** `git clone https://github.com/<you>/tv-home && cd tv-home`
- **Optional, to build the home screen yourself:** the Android SDK command-line tools with build-tools 35 and platform 34, plus Java 17. Claude Code can install these for you.

## 3. Connect to the TV (2 min)
```bash
adb connect 192.168.x.x:5555
```
The TV asks "Allow USB debugging?" Tick **Always allow from this computer** and press **OK**. Check that it worked:
```bash
adb devices        # shows 192.168.x.x:5555  device
```
If it says `unauthorized`, look at the TV for the prompt. If it says `failed to connect`, check that the TV and the computer are on the same Wi-Fi and that debugging is on.

## 4. Let Claude Code do the work (15 to 25 min)
```bash
claude
```
Paste in everything from [`PROMPT.md`](PROMPT.md). Claude Code will:
1. **Ask you questions:** your TV, who watches it, the apps to keep, your city, prayer method and Asr, alert timing, reminders, weather units, wallpapers and privacy choices.
2. **Back up the TV** with `./backup.sh`. Never skip this.
3. **List every app** with a plain-English purpose, sorted into keep, turn off or ask. You approve the list before anything is changed.
4. **Turn off the junk** (disable only, never uninstall).
5. **Lock down privacy:** encrypted DNS, deleting the ad ID, turning off tracking and diagnostics, and removing permissions apps don't need. Then it checks that the ad domains are blocked.
6. **Build and install the home screen** with your settings, then test the prayer alerts.
7. **Restart the TV** and check everything still works.

Claude Code asks before every command that changes the TV, so you stay in control.

## 5. Undo anytime
```bash
./restore.sh 192.168.x.x
```

## Doing it by hand instead
Use the commands under "The manual way" in the [README](README.md). The ones you'll use most:
```bash
adb shell pm list packages                     # every app on the TV
adb shell pm disable-user --user 0 <package>   # turn an app off (reversible)
adb shell pm enable <package>                  # turn it back on
adb shell settings put global private_dns_mode hostname
adb shell settings put global private_dns_specifier dns.adguard-dns.com
adb shell settings put global window_animation_scale 0.5
```

## Tips for filming it
- Blur the TV's IP address, your Wi-Fi name and any notifications in the edit.
- Do the backup on camera: it's the step that makes people trust the rest.
- Show the before and after home screens side by side.
