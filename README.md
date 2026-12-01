# MoodNag 🎭

> A mood-aware task manager that guilt-trips you into finishing your tasks on time.

[![GitHub release](https://img.shields.io/github/v/release/Bavi2002/MoodNag?style=flat-square)](https://github.com/Bavi2002/MoodNag/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](LICENSE)

---

## Download

- **[Download Latest APK (`MoodNag.apk`) →](https://github.com/Bavi2002/MoodNag/releases/latest/download/MoodNag.apk)**
- **[View GitHub Releases →](https://github.com/Bavi2002/MoodNag/releases/latest)**

> **How to install:** Download `MoodNag.apk`, allow *Install unknown apps* if prompted by Android, then tap the file to install or update.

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
