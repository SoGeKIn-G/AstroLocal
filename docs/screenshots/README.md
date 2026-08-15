# Screenshots

Captured images live in this directory and are linked from the root `README.md`.
Nothing here yet — this file documents how to produce them so the set stays consistent
between captures.

## Why a procedure rather than "take some screenshots"

A screenshot set is the first thing anyone looks at, and mismatched ones read as careless:
different devices, different profiles, a status bar full of notifications, an empty chart
because the capture happened before a profile was saved. Fixing the device, the profile and
the shot list once means every future recapture matches the last.

## Setup

Same device and same profile for the whole set, so the chart is identical across shots.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use a 1080x2400 (or larger) screen. Then clean up the status bar so it does not date the
screenshots or leak notification content:

```bash
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
```

Exit demo mode afterwards with `adb shell am broadcast -a com.android.systemui.demo -e command exit`.

Create one profile with a birth time that produces an interesting chart — a time of day that
puts planets across several houses rather than bunched in one, and a date old enough that the
Vimshottari timeline shows a couple of completed mahadashas.

## Shot list

Capture in this order; the filenames are what the root README expects.

| File | Screen | What it needs to show | Status |
|---|---|---|---|
| `01-home.png` | Home | Today's reading, with the signal chips visible | captured |
| `02-kundli.png` | Kundli | North Indian chart populated, planets legible | captured |
| `03-chart-wheel.png` | Kundli | Rashi chakra wheel plus the chart details table | captured |
| `04-dasha.png` | Dasha | Timeline with the current mahadasha expanded | captured |
| `05-chat.png` | Chat | A question and a grounded answer, engine pill visible | captured |
| `06-matching.png` | Matching | Ashtakoot breakdown with per-koota scores | pending |
| `07-model.png` | AI Model | Model status, whether `TEMPLATES` or `MODEL ACTIVE` | pending |

The two pending shots need data the others do not: matching wants two complete
partner entries, and the model screen sits behind Settings, which also renders the
signed-in account's email address. Capture both with a throwaway account.

## Capturing

```bash
adb exec-out screencap -p > docs/screenshots/01-home.png
```

Repeat per screen. `exec-out` matters — plain `adb shell screencap` mangles the PNG on
Windows because the shell rewrites newlines.

## Before committing

- Check no real name, real birth details or email is visible. Use a fictional profile.
- The AI Model screen shows the device's RAM; harmless, but crop it if you would rather not
  publish the exact device spec.
- Keep each file under about 500 KB. `oxipng -o4` or `pngquant` shrink these a lot with no
  visible loss, which keeps the clone size sane.
