# BookWriter

**BookWriter** is a native Android workspace for turning AI-generated text and imported documents into structured, editable books and print-ready files.

## What is in the first implementation

- Kotlin + Jetpack Compose Android application, designed for phone screens.
- Local-first library with multiple books, chapters and editable content blocks.
- Paste long AI responses directly into the app; another file-generation step is not required.
- Import TXT, Markdown, CSV, DOCX and text-based PDF through Android's document picker.
- Edit, add, remove, search and reorder chapters and content blocks.
- Detect and remove exact repeated lines across the whole book. The first occurrence is kept.
- Print settings: A4, A5 and B5; font family; font size; page margins; line spacing; RTL/LTR; page numbers; chapter page breaks.
- PDF export and editable DOCX export.
- Print preview rendered from the generated PDF itself, rather than a separate mockup.
- Optional update check against the latest public GitHub Release.
- GitHub Actions builds a debug APK on pushes and can publish signed APK releases from version tags.

## Build

Open the repository in a recent Android Studio version or use a local Gradle 9.5 installation:

```bash
gradle :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions uploads it as the `BookWriter-debug` artifact.

## Signed releases and in-app updates

Android only accepts an in-place update when the new APK is signed with the same signing certificate as the installed app. Keep one stable private keystore for all release versions.

Create a repository Actions secret named `BOOKWRITER_SIGNING_CONFIG`. Its value must be a JSON object:

```json
{
  "keystoreBase64": "BASE64_ENCODED_JKS",
  "storePassword": "YOUR_STORE_PASSWORD",
  "keyAlias": "YOUR_KEY_ALIAS",
  "keyPassword": "YOUR_KEY_PASSWORD"
}
```

The release workflow decodes this secret only on the runner. Push a tag such as `v0.1.1` to build a signed release APK and attach it to a GitHub Release. The app checks the latest release, downloads the APK and opens Android's package installer. The user must approve installation.

Without this signing secret, normal CI still builds a debug APK, but tag pushes do not publish an update-capable release. Never commit signing keys or passwords to this repository. Do not change the signing keystore after distributing the first release.

## Import and content limitations

- PDF import extracts selectable text. Scanned pages and image-only PDFs are not OCR-processed.
- DOCX import extracts text and keeps table cell separation as tab-delimited text. It does not preserve the source document's exact Word formatting.
- DOCX export is an editable Word document. PDF is the print-layout output.
- Built-in font families are system serif, sans-serif and monospace. A future extension can support user-supplied font files and font embedding.
- Exact duplicate cleanup ignores case, common punctuation, spacing, Arabic/Persian ي/ک variants and Arabic diacritics. It does not use semantic similarity.

## Roadmap

1. Structured vocabulary records (English, IPA, Persian pronunciation, meaning, example, translation) with table-aware DOCX import.
2. Rich section types, tables, lists, images, footnotes, index and automatic table of contents.
3. Drag-and-drop chapter/block ordering and a fuller page-layout editor.
4. Custom font import/embedding and print-quality typography controls.
5. Backup/restore, cloud sync and export presets.
6. Content quality tools for missing fields, inconsistent translations and duplicate vocabulary records.

## License

No license has been assigned yet. Add one before redistribution.
