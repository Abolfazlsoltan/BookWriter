# BookWriter

BookWriter is a native Android app for collecting AI-generated material and turning it into organized, editable books that can be previewed and exported for printing.

## First release: 0.1.0

The first version includes:

- A local library with multiple books, chapters and editable content blocks.
- A large-text paste flow for adding content directly from AI conversations.
- Multi-file import for TXT, Markdown, CSV, DOCX and selectable-text PDF files.
- Chapter and block creation, editing, renaming, deletion, search and manual reordering.
- Exact repeated-line cleanup across the complete book, preserving the first occurrence.
- Print layout controls: A4, A5 and B5, system font family, font size, page margins, line spacing, RTL/LTR, page numbers and chapter page breaks.
- A preview rendered from the generated PDF itself, with page navigation.
- PDF export and editable DOCX export.
- Automatic local saving of the library and print preferences.
- A check for newer GitHub Releases, followed by download and Android installer hand-off.

## Build configuration

- Kotlin and Jetpack Compose.
- Minimum Android version: Android 8.0 (API 26).
- Compile SDK: Android 37.1.
- Java: 17.
- Gradle: 9.5.0.
- Android Gradle Plugin: 9.3.0.

## CI and signed releases

Pushes to `main` run unit tests and build the debug APK. When the signing secret is available, the same workflow also builds and verifies the release APK and publishes the first release for the version declared in `app/build.gradle.kts`.

The repository must contain an Actions secret named `BOOKWRITER_SIGNING_CONFIG`. Its value is a JSON object with these four fields:

```json
{
  "keystoreBase64": "BASE64_ENCODED_JKS",
  "storePassword": "YOUR_STORE_PASSWORD",
  "keyAlias": "YOUR_KEY_ALIAS",
  "keyPassword": "YOUR_KEY_PASSWORD"
}
```

The workflow uses this secret only on the GitHub-hosted build runner. It validates the keystore alias, signs the release APK, and runs `apksigner verify` before publishing. The private keystore is never committed to the repository.

**Keep the same keystore and passwords for every future release.** If the signing key is changed, Android will reject an in-place update over an already installed release. Keep a secure private backup of the original keystore and the credentials.

To publish a later version, increment both `versionCode` and `versionName` in `app/build.gradle.kts`, then push to `main`. The workflow derives a release tag such as `v0.1.1` from `versionName`. A pushed version tag such as `v0.1.1` can also trigger a release, but it must match the version in the Gradle file.

## Known limitations in 0.1.0

- PDF import extracts selectable text. Scanned/image-only pages are not OCR-processed.
- DOCX import extracts text and represents table-cell boundaries as tab-separated text. It does not preserve the source Word document's complete formatting.
- DOCX export is editable; the PDF export is the print-layout output.
- Available typefaces are the device's serif, sans-serif and monospace system families. User-imported font embedding is not included yet.
- Duplicate cleanup is exact normalized line matching, not semantic duplicate detection.
- Chapter/block order is changed with up/down controls; drag-and-drop ordering is not included yet.
- Image-heavy layouts, footnotes, auto-generated tables of contents, cloud sync and shared collaboration are future work.

## Data and privacy

Book content and print settings are stored locally in the app's private data directory. The app only contacts GitHub to check for published updates. Exported files are written to the location selected by the user.

## Repository

https://github.com/Abolfazlsoltan/BookWriter
