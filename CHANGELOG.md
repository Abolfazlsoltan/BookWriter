# Changelog

## 0.5.1 — Minimal editorial UI

- Redesigned the entire shell around whitespace, typography and quiet actions.
- Home is now a focused workspace: active book title, one primary write action, and three quiet secondary actions.
- Library is a clean list without heavy cards or icon blocks.
- Top navigation is lighter, flush with the page background and uses a hairline separator.
- Softened the paper-like palette (warm off-white, restrained teal, reduced visual noise).

## 0.5.0 — Workspace UI redesign

- Moved primary navigation to the top of the app and removed the bottom navigation bar.
- Rebuilt the home dashboard and library cards with clearer information hierarchy and fewer always-visible controls.
- Redesigned the editor around a compact book header, chapter strip and focused content list.
- Moved chapter and block management actions into contextual overflow menus.
- Consolidated add-block, paste and file import into one floating action menu.
- Kept chapter/block drag reordering, editing, import, print settings, preview and PDF/DOCX export workflows available.

## 0.4.1 — Drag ordering and embedded DOCX fonts

- Added long-press drag-and-drop reordering for chapters and content blocks.
- Added edge auto-scroll while dragging through long chapter and block lists.
- Persisted precise reorder operations through the book model and kept book-wide vocabulary numbering consistent.
- Embedded downloaded custom fonts in DOCX using WordprocessingML font-table relationships, obfuscated font parts and GUID keys.
- Included the matching SIL Open Font License texts inside DOCX archives containing embedded fonts.
- Kept the up/down reorder buttons as an accessible alternative.

## 0.4.0 — Unified editor and print workspace

- Replaced separate editing and print tabs with one editor workspace and expandable print/layout controls.
- Clarified block actions with text labels and added chapter rename/delete controls.
- Added append-to-existing-block flow for pasted text, preserving the existing content and testing this operation.
- Added book title/subtitle/chapter heading visibility, alignment and color controls.
- Added block-level font size, color and paragraph alignment.
- Added on-demand font downloads (Vazirmatn, Noto Naskh Arabic, Noto Sans Arabic, Noto Kufi Arabic, Roboto), retaining each downloaded font's OFL license beside the local font file.
- Added classic, minimal and warm vocabulary table themes for PDF and DOCX.
- Improved text/background contrast and clarified the seven-column TSV instructions.
- Preserved existing local book data through backwards-compatible defaults.

## 0.3.2

- Count each structured seven-column vocabulary entry as exactly one word, regardless of the length of its meaning, pronunciation, example, or translation.
- Apply the same counting rule to the per-entry label and the book-wide word total; ordinary prose blocks continue to use whitespace-based word counting.


## 0.3.1

- Made vocabulary numbering application-managed across the entire book: every import is renumbered in printed chapter order, even when an AI restarts its input numbering at 1 or repeats serial values.
- Reuses an existing chapter with the same category title instead of creating duplicate category chapters on every import.
- Renumbers all vocabulary rows across every chapter to keep the book-wide sequence continuous after imports, removals or edits.
- Keeps the serial-number field visible but read-only during vocabulary editing.

## 0.3.0

- Replaced the earlier optional five-column vocabulary input with the exact seven-column schema used in every supplied Word sample: number, English, IPA, Persian pronunciation, Persian meaning, English example and Persian example translation.
- Made all seven fields mandatory and enforced the exact header order plus continuous numbering.
- Added direct recognition of category-labelled sample DOCX tables; category names are preserved as book chapters.
- Preserved vocabulary rows as structured data and rendered them as seven-column tables in PDF and editable DOCX exports.
- Added row-aware duplicate removal and field-by-field editing for vocabulary entries.
- Expanded validation tests for missing fields, malformed headers, numbering and category headings.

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
