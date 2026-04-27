# Call Log Exporter

A small personal Android utility that exports the device call log to JSON.

## What it does

- Requests `READ_CALL_LOG` only when the user asks to export.
- Lets the user choose an inclusive date range.
- Exports raw phone numbers and available call metadata to JSON.
- Supports grouping by date or by contact/number.
- Saves through Android's system file picker using `ACTION_CREATE_DOCUMENT`.
- Does not request internet access, upload data, run background jobs, or keep a local database.

## Build

Open the folder in Android Studio, install the requested SDK/JDK if prompted, and run the `app` configuration.

Command-line builds require JDK 17 and the Android SDK:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

This app is intended for personal/sideloaded use. Google Play restricts public apps that request Call Log permissions.

