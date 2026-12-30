# BookWriter

BookWriter is a native Android workspace for turning AI-generated material into structured, editable books and print-ready files.

## Version 0.4.0

- Unified book editor: text editing, book metadata, typography, page layout, print preview and export are now managed in one workspace.
- Clear, labelled controls for adding, extending, editing, reordering and deleting text blocks and chapters.
- Append pasted text to an existing text block without replacing its current contents.
- Book title, subtitle and chapter headings can be hidden from print output, aligned and assigned independent colors.
- Global typography settings and per-block size, color and alignment controls.
- On-demand font downloads: Vazirmatn, Noto Naskh Arabic, Noto Sans Arabic, Noto Kufi Arabic and Roboto; each selected font is saved locally with its SIL Open Font License text.
- Table themes for vocabulary exports: classic, minimal and warm.
- Higher-contrast editorial colors and clearer labels across the main screens.
- Existing books remain compatible; newly added formatting fields load with safe defaults.
- PDF preview, PDF export and editable DOCX export share the updated formatting rules.
- Existing seven-column vocabulary structure and continuous book-wide numbering are preserved.

## Exact sample-matching vocabulary format

BookWriter uses the same seven-column structure found in all supplied Word sample files. **All seven columns are mandatory for every entry**:

1. شماره — positive integer; the app assigns the final continuous number automatically
2. English — English word or phrase
3. IPA — IPA transcription
4. تلفظ فارسی — Persian-script pronunciation guide
5. معنی فارسی — Persian meaning
6. Example — complete English example sentence
7. معنی مثال — Persian translation of that same example

The first TSV line must contain the exact headers in the exact order below. Every data row must have exactly seven non-empty fields and a positive integer in the number column. The number supplied by AI is only a placeholder: BookWriter automatically renumbers every entry in one continuous sequence across the entire book, following chapter and page order. Repeated numbering or restarting from 1 in a new AI response is accepted. Missing fields and incomplete rows are rejected.

~~~tsv
شماره	English	IPA	تلفظ فارسی	معنی فارسی	Example	معنی مثال
1	mango	/ˈmæŋɡoʊ/	مَنگو	انبه	She peels the mango.	او انبه را پوست می‌گیرد.
2	grapes	/ɡreɪps/	گرِیپس	انگور	She washes the grapes.	او انگورها را می‌شوید.
~~~

The copied AI instruction includes the exact headers and requires every field. The importer also recognizes the original category heading before the table in the supplied DOCX samples. Imports with the same category title are appended to the existing chapter; new categories get their own chapter. The app—not the AI—assigns continuous numbering across the entire book, including when a new AI batch starts again at 1 or a new category chapter is added. Vocabulary entries remain structured and are exported as seven-column tables in both PDF and DOCX.

See VOCABULARY_FORMAT.md and examples/vocabulary.tsv for the schema and sample input.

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
- Downloaded fonts are used directly for PDF rendering. DOCX exports store font family names, so the receiving device may substitute a font if that family is not installed there.
- Duplicate cleanup is normalized exact-line matching, not semantic duplicate detection.
- Chapter and block order currently uses clearly labelled up/down controls rather than drag-and-drop.
- Image-heavy layouts, footnotes, automatic table of contents, cloud sync and shared collaboration remain future work.

## Data and privacy

Books and print preferences are stored locally in the app's private data directory. Network access is used for checking and downloading public GitHub releases. Exported files are written to the location selected by the user.

## Repository

https://github.com/Abolfazlsoltan/BookWriter
