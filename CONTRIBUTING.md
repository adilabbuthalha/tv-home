# Adding to tv-home

Everyone builds their own TV with [`PROMPT.md`](PROMPT.md). If you made something others would enjoy, send it back here so the next person's setup gets it too.

## Good things to send
- a new home screen feature (a reminder type, a countdown, a sound, a settings screen)
- a disable list for a TV we don't have yet: `examples/disable-list-<brand>-<os>.txt`, with one line per package and the reason
- fixes for a TV that didn't work, with its brand, model and Android version
- clearer steps in the README or the tutorial

## How
1. Fork the repo and make your change on a branch.
2. Put the example city back before you commit: `./configure.sh 40.71 -74.01 ISNA standard 10 fahrenheit`.
3. Check that it builds: `./launcher/build.sh`.
4. Open a pull request that says what it does and which TV you tested it on. A screenshot helps.

If you use Claude Code, ask it: "prepare my change as a pull request to tv-home, without anything personal."

## Never include
- anything from `backup/` (it has your TV's serial number and device IDs)
- anything from `my-tv/` (your notes, screenshots and disable list)
- your own city, address, Wi-Fi name or the TV's IP address
- photos you don't have the rights to share (every wallpaper needs a line in `launcher/CREDITS.txt`)

## Keep it simple
- No extra libraries: the home screen builds with only the Android SDK.
- Everything stays on the TV. The weather call (city-level only) is the one exception.
- Disable, never uninstall, and keep `restore.sh` able to undo anything new you add.
