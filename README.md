# BookWriter

BookWriter is a native Android-first book production workspace. It turns pasted AI-generated text and imported documents into structured, editable books, then prepares print-ready PDF and Word (DOCX) files.

## Current implementation

- Native Android app built with Kotlin and Jetpack Compose.
- Local-first book, chapter and content-block storage.
- Import plain text, Markdown, CSV, DOCX and text-based PDF documents.
- Paste content directly into a chapter without generating another file.
- Edit, add, remove, search and reorder chapters and blocks.
- Detect and remove repeated paragraphs/lines across the whole book.
- Print settings for A4/A5/B5, font family, type size, margins, line spacing and RTL/LTR direction.
- PDF export and editable DOCX export.
- Print preview rendered from the actual generated PDF, rather than a separate mock preview.
- Optional GitHub Releases update check and APK download/install flow.
- GitHub Actions debug APK builds on pushes and signed release builds on version tags.

## Build

Open the repository in Android Studio or run:

```bash
./gradlew assembleDebug
```

The GitHub Actions workflow builds the debug APK on pushes and pull requests.

## Signed releases and in-app updates

Android requires an update APK to be signed with the same signing certificate as the installed APK. For that reason, a release workflow must use one stable keystore. Create a GitHub Actions repository secret named `BOOKWRITER_SIGNING_CONFIG` containing a JSON object with:

```json
{
  "keystoreBase64": "BASE64_ENCODED_JKS",
  "storePassword": "YOUR_STORE_PASSWORD",
  "keyAlias": "YOUR_KEY_ALIAS",
  "keyPassword": "YOUR_KEY_PASSWORD"
}
```

The workflow creates a signed APK and attaches it to a GitHub Release when a `v*` tag is pushed. Without this secret, CI still creates a debug APK artifact, but it does not publish an update-capable release. Never commit the keystore or passwords to the repository.

## Content model

A book contains ordered chapters. Each chapter contains editable text blocks with an optional heading and body. Imported tables are preserved as tab-separated text where possible, so data can be reviewed and refined before print layout.

## Current scope and known limitations

- PDF import extracts selectable text; scanned/image-only PDFs need OCR and are not converted automatically.
- DOCX import preserves readable paragraphs and table cell separation, not every original Word style.
- The PDF preview is the exact generated PDF page render. A custom typeface can be selected from the built-in system families; embedding an arbitrary font file is a planned extension.
- Online update discovery uses the public GitHub Releases endpoint. Installation still requires the Android package installer and user approval.

## License

This repository is currently an application project. Add a license before redistributing it.
