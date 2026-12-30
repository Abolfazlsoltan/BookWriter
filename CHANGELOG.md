# Changelog

## 0.2.0

- Refreshed the interface with a light editorial visual system, clearer hierarchy, a redesigned home screen and an application icon.
- Added a compact headerless TSV vocabulary format and an in-app AI prompt/template guide.
- Added direct TSV file import and a vocabulary mode for pasted AI output.
- Added automatic release checks on launch and on foreground resume, with a manual check screen.
- Hardened update downloads with GitHub SHA-256 digest verification, package identity/version checks and signing-certificate matching before Android's installer is opened.
- Added tests for TSV parsing and numeric version comparisons.
- Preserved the stable release signing certificate from 0.1.0 so Android can update the existing installation.

## 0.1.0

- Initial native Android book-writing workspace.
- Multi-book library, chapter and content-block editing, imports, duplicate cleanup, print layout, PDF preview and PDF/DOCX export.
- Initial signed Android release.
