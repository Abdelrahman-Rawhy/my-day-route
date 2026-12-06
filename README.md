# Yawmi (يومي)

**A daily-routine app built around the five prayers.** Yawmi plans your day between Fajr and Isha, reminds you on time, and turns good habits into points, streaks and family challenges. Arabic first (full right-to-left), English too.

<p>
<img src="docs/screenshots/today-dark-ar.jpg" width="240" alt="Today screen in Arabic, dark theme">
<img src="docs/screenshots/today-cream-en.jpg" width="240" alt="Today screen in English, cream theme">
<img src="docs/screenshots/add-menu-dark-en.jpg" width="240" alt="The add menu">
</p>

## Features

- **Today around the prayers:** the next prayer on the sun's path through the day, a live countdown, and your steps on one timeline between the prayers.
- **Prayers:** automatic prayer times (Egyptian General Authority method, any city or GPS), prayer check-in (on time, late, in congregation, at the mosque), real alarms.
- **Quran and adhkar:** a 604-page Mushaf with bookmarks, notes and tafsir; a Khatma plan; 18 sections of adhkar with a reader and counter; tasbih; Qibla; Hijri dates.
- **Tasks and habits:** tasks with lists, priorities, repeats and an Eisenhower matrix; habits and goals; a focus timer.
- **Rewards:** one kind of points, levels and titles, streaks, quests and prizes.
- **Family:** an end-to-end encrypted family space with shared tasks, chat and a weekly league.
- **Private journal:** PIN-protected and encrypted on the phone.
- **Everywhere:** Android app with home-screen widgets, a Windows app with desktop widgets, and encrypted sync between devices.
- **Themes:** black, dark, light and cream, with large-text options.

## Install (Android)

Download the latest APK:
**https://github.com/Abdelrahman-Rawhy/yawmi/releases/latest/download/MyDayRoute.apk**

Open it and allow "Install unknown apps" when Android asks. Then allow notifications, and in **Settings → Exact-time alarms** tap **Allow** so reminders ring on the minute.

Small updates arrive inside the app (**Update ready → Restart**). Bigger updates come as a new APK that installs over the old one and keeps your data.

## How it's built

- `www/app.html`: the whole app in one HTML file (vanilla JavaScript, no framework), stored in `localStorage`.
- `www/index.html`: the boot loader that applies in-app updates.
- `update/`: what installed apps download for small updates (`version.json` + `app.html`).
- `android/`: the Android shell ([Capacitor](https://capacitorjs.com/)) with native plugins for widgets, alarms, speech and the APK updater.
- `desktop/`: the Windows app (Electron).
- `tools/`: test and QA scripts (Playwright).
- `.github/workflows/`: builds and publishes the APK and the desktop app on every push to `main`.

### Build it yourself

You need Node.js 22, Java 21 and the Android SDK.

```
npm ci
npx cap sync android
cd android && ./gradlew assembleDebug
```

### Run the tests

```
pip install playwright && python -m playwright install chromium
python3 tools/check_version.py   # syntax + version check
python3 tools/flows.py           # functional checks
```

## Contributing

Ideas, bug reports and pull requests are welcome, especially:

- translations and Arabic wording,
- prayer-time methods for other countries,
- adhkar sources and accuracy checks,
- accessibility (screen readers, contrast, large text).

Please open an issue first for big changes.

## License

Yawmi's own code is under the [MIT License](LICENSE).

Third-party parts keep their own licenses: qrcode-generator (MIT), jsQR (Apache-2.0), the Scheherazade New font (SIL Open Font License, see `licenses/`). The Quran text comes from the King Fahd Complex Hafs edition via [fawazahmed0/quran-api](https://github.com/fawazahmed0/quran-api); check those sources for their terms.
- Mushaf quarter (rubʿ) boundaries from [quran-meta](https://github.com/quran-center/quran-meta) (MIT)
