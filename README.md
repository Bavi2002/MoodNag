# MoodNag 🎭

> A mood-aware task manager that guilt-trips you into finishing your tasks on time.

[![GitHub release](https://img.shields.io/github/v/release/Bavi2002/MoodNag?style=flat-square)](https://github.com/Bavi2002/MoodNag/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](LICENSE)
[![IzzyOnDroid](https://img.shields.io/endpoint?url=https://apt.izzysoft.de/fdroid/api/v1/shield/com.moodnag.app&style=flat-square)](https://apt.izzysoft.de/fdroid/index/apk/com.moodnag.app)

---

## Download

| Channel | Link |
|---------|------|
| **GitHub Releases** (direct APK) | [Latest Release →](https://github.com/Bavi2002/MoodNag/releases/latest) |
| **IzzyOnDroid** (F-Droid compatible) | [IzzyOnDroid Repo →](https://apt.izzysoft.de/fdroid/index/apk/com.moodnag.app) *(pending review)* |

> **Install from GitHub:** Download the `.apk` from Releases, enable *Install from unknown sources* in your Android settings, then tap the file.

---

## Features

- 🎭 **Mood-reactive characters** — personas change emotion based on task urgency
- 📋 **Four task types** — Timed, Daily repeating, Generic (anytime-today), Goal
- 🔔 **Escalating notifications** — 15 min warning → 1 hour warning → overdue, all with exact time remaining
- 🔥 **7-day streak tracking** — build a daily completion habit
- 🏠 **Resizable home screen widget** — top 3 tasks, character emotion, streak, quick-add
- 🎨 **Multiple themes** — Cyber Chaos, Aurora Dark, and more
- 🔒 **Fully offline & private** — no account, no cloud, all data on-device

---

## Screenshots

<!-- Add screenshots here -->

---

## Permissions

| Permission | Reason |
|-----------|--------|
| `POST_NOTIFICATIONS` | Send task reminders and guilt nudges |
| `SCHEDULE_EXACT_ALARM` | Precise due-time escalation alerts |
| `RECEIVE_BOOT_COMPLETED` | Re-schedule alarms after device reboot |

---

## Building from source

```bash
git clone https://github.com/Bavi2002/MoodNag.git
cd MoodNag
./gradlew assembleRelease
```

Requires Android SDK with `compileSdk 36`, JDK 17.

---

## License

MIT © 2026 Bavithran
