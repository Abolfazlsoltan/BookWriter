# BookWriter

BookWriter is a native Android workspace for turning AI-generated material into structured, editable books and print-ready files.

## Version 0.2.0

- Local library with multiple books, chapters and editable content blocks.
- Paste long AI responses directly into the app.
- Import TXT, Markdown, CSV, TSV, DOCX and selectable-text PDF.
- Compact TSV vocabulary input with word, Persian meaning, IPA, example and example translation fields.
- Edit, add, remove, search and reorder chapters and content blocks.
- Detect and remove exact repeated lines across a book.
- Print controls for A4/A5/B5, font family, size, margins, line spacing, RTL/LTR, page numbers and chapter page breaks.
- Real PDF-based print preview, PDF export and editable DOCX export.
- Local persistence for books and print settings.
- Automatic update checks when the app starts and returns to the foreground, plus a manual check screen.
- Update integrity checks: GitHub SHA-256 asset digest, package ID, higher version code and installed-app signing certificate match before Android's installer is opened.
- Refreshed light editorial interface and custom application icon.

## Compact AI vocabulary format

Use headerless TSV (tab-separated values), not JSON. One line is one vocabulary item; no braces, key names, quotes, numbering or column header are needed.

Column order:
1. English word — required
2. Persian meaning — required
3. IPA pronunciation — optional
4. English example — optional
5. Persian example translation — optional

Example (tabs separate the columns):

~~~tsv
apple	سیب	/ˈæp.əl/	I eat an apple.	من یک سیب می‌خورم.
borrow	قرض گرفتن
~~~

The two required columns are enough. Keep optional empty columns only when later columns are needed, for example:

~~~tsv
set	مجموعه		A set of keys.	یک دسته کلید
~~~

The app imports .tsv files directly. When pasting into the app, enable «ورودی واژگان TSV». A vocabulary row becomes one editable entry in the selected chapter.

The in-app compact vocabulary guide can copy this instruction for an AI model:

~~~text
هر خط یک واژه باشد و ستون‌ها با Tab جدا شوند. سربرگ ننویس.
ترتیب ستون‌ها: واژه انگلیسی، معنی فارسی، IPA، مثال انگلیسی، ترجمه مثال.
فقط دو ستون اول اجباری‌اند؛ ستون‌های بعدی را در صورت نداشتن خالی بگذار.
هیچ توضیح یا شماره‌گذاری اضافه نکن.
~~~

## Update behavior and Android limits

The app checks GitHub Releases on launch and when it returns to the foreground. Checks are throttled to once per 15 minutes unless the user requests a manual check.

Before opening the Android installer, the updater:
- requires the APK's SHA-256 digest published by GitHub Releases to match;
- checks that the package ID is BookWriter and the version is newer;
- checks that the APK signing certificate matches the currently installed app.

Android does not allow an ordinary app to silently replace itself. After the checks, the user must allow installation from this app if Android requests it and approve the system installer. This is the supported in-app update flow; it does not bypass Android's confirmation.

## Build and stable signing

- Kotlin and Jetpack Compose.
- Minimum Android version: Android 8.0 (API 26).
- Compile SDK: Android 37.1.
- Java: 17.
- Gradle: 9.5.0.
- Android Gradle Plugin: 9.3.0.

Pushes to main run unit tests, build APKs, verify the release signature and publish a release matching versionName in app/build.gradle.kts.

The repository Actions secret BOOKWRITER_SIGNING_CONFIG contains the permanent private keystore data and credentials. Do not change the keystore or its credentials after distributing an APK. Android will reject future in-place updates if the signing certificate changes.

## Known limitations

- PDF import extracts selectable text only; scanned/image-only pages are not OCR-processed.
- DOCX import extracts text and represents table cell boundaries as tabs. It does not preserve the source document's complete Word formatting.
- DOCX export is editable; PDF is the print-layout output.
- Built-in typefaces are the device's serif, sans-serif and monospace families. Custom font embedding is not included yet.
- Duplicate cleanup is normalized exact-line matching, not semantic duplicate detection.
- Chapter and block order uses up/down controls rather than drag-and-drop.
- Image-heavy layouts, footnotes, automatic table of contents, cloud sync and shared collaboration remain future work.

## Data and privacy

Books and print preferences are stored locally in the app's private data directory. Network access is used for checking and downloading public GitHub releases. Exported files are written to the location selected by the user.

## Repository

https://github.com/Abolfazlsoltan/BookWriter
