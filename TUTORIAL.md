# Tutorial: set up your TV with Claude Code

The project: https://github.com/adilabbuthalha/tv-home

About 30 to 45 minutes. You need the TV, its remote, and a Mac, Windows or Linux computer on the same Wi-Fi.

## 1. Check your TV (1 min)
Look in **Settings > About** on the TV. This works on Google TV, Android TV (Android 8 or later) and Amazon Fire TV. On Samsung, LG, Roku and VIDAA TVs it can only do the privacy settings. The table in the [README](README.md#check-your-tv-first) has the details.

## 2. Turn on debugging on the TV (5 min)
- **Google TV:** Settings > System > About > click **Android TV OS build** 7 times until it says you're a developer. Then Settings > System > Developer options > turn on **USB debugging**.
- **Android TV (older menus):** Settings > Device Preferences > About > click **Build** 7 times. Then Developer options > turn on **USB debugging**.
- **Fire TV:** Settings > My Fire TV > About > click the device name 7 times. Then My Fire TV > Developer options > turn on **ADB debugging**.

Then note the TV's IP address from **Settings > Network** (it looks like `192.168.x.x`).

## 3. Install Claude Code (5 min)
Follow the steps at https://claude.com/claude-code. On Windows, set up WSL (Ubuntu) first and install Claude Code inside it, because the scripts are bash.

You don't need to install anything else yourself: Claude Code checks for adb, Java and the Android tools and asks before installing what's missing.

## 4. Paste the prompt (20 to 30 min)
Open Claude Code in an empty folder:
```bash
claude
```
Paste in everything from [`PROMPT.md`](PROMPT.md). Claude Code will:
1. **Download this project** into the folder.
2. **Ask you questions:** your TV, who watches it, the apps to keep, your city, prayer alerts, reminders, weather units, wallpapers and privacy choices. Then it repeats back the plan and waits for your OK.
3. **Set up your computer:** adb, Java and the Android tools, asking before each install.
4. **Connect to the TV:** the TV shows "Allow USB debugging?" Tick **Always allow from this computer** and press **OK**.
5. **Back up the TV** with `./backup.sh`. Never skip this.
6. **List every app** with a plain-English purpose, sorted into keep, turn off or ask. You approve the list before anything changes.
7. **Turn off the junk** (disable only, never uninstall) and **lock down privacy**: encrypted DNS, deleting the ad ID, and turning off tracking and diagnostics. Then it checks that the ad domains are blocked.
8. **Build your home screen** with your answers, install it and test the prayer alerts.
9. **Restart the TV** and check everything still works.

It asks before every command that changes the TV, so you stay in control.

### If it can't connect
- `unauthorized`: look at the TV for the "Allow debugging?" prompt and press OK.
- `failed to connect`: check the TV and the computer are on the same Wi-Fi and debugging is on.
- Newer TVs with **Wireless debugging** (like the Google TV Streamer): open Developer options > Wireless debugging > "Pair device with pairing code". Claude Code runs `adb pair` with the code shown and then connects using the port on that screen.

## 5. Undo anytime
```bash
./restore.sh 192.168.x.x
```

## 6. Made something cool?
If you added a feature or got it working on a new TV, ask Claude Code to prepare it as a pull request. See [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Tips for filming it
- Blur the TV's IP address, your Wi-Fi name and any notifications in the edit.
- Show the questions and your answers: that's the part viewers copy.
- Do the backup on camera: it's the step that makes people trust the rest.
- Show the before and after home screens side by side.
