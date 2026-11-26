#!/usr/bin/env bash
# print visible texts on the TV, marking the focused item with >
: "${ANDROID_SERIAL:?Set ANDROID_SERIAL=<tv-ip>:5555 (or <tv-ip>:<port>) first}"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb shell cat /sdcard/ui.xml | python3 -I -c '
import sys,re
x=sys.stdin.read()
stack=[]
for m in re.finditer(r"<node ([^>]*?)(/?)>|</node>",x):
    if m.group(0)=="</node>":
        stack and stack.pop(); continue
    a=m.group(1); fo="focused=\"true\"" in a
    inf=fo or any(stack)
    t=re.search(r" text=\"([^\"]*)\"",a).group(1)
    if t: print((">" if inf else " "), t[:80])
    if m.group(2)!="/": stack.append(fo)
'
