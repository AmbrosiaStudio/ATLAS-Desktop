# ATLAS Desktop

**Your world of knowledge.** A calm, local-first desktop library and reading workspace.

ATLAS Desktop is the Windows-first desktop companion to ATLAS for Android. It has its own desktop-native experience and repository while following the same product identity and visual language.

## Current capabilities

- Compose Desktop shell with monochrome light/dark themes and persisted local theme preference.
- SQLite catalogue with additive, startup-safe schema creation; existing `.atlas/atlas.db` and imported library paths are preserved.
- Multi-file import with duplicate-safe generated storage names, metadata extraction for EPUB/FB2, and rollback of copied files when catalogue insertion fails.
- Real user-created collections with add/remove/delete operations.
- Local Writing Studio with create, edit, autosaved-on-demand, and delete notes stored in SQLite.
- Search by title, author, and format; recently opened items.
- Built-in text view for TXT/Markdown and an offline EPUB text reader that follows the EPUB spine order.
- Portable backup archive for the SQLite catalogue and imported library, with validation and staged restore. Writing notes are included automatically because they live in the catalogue.
- Local-only reading data tables for progress, bookmarks, and highlights.

## Technology

- Kotlin/JVM
- Compose Multiplatform for Desktop
- JDK 17
- Gradle Kotlin DSL
- SQLite (local catalogue)
- Windows MSI distribution

## Run locally

Use JDK 17 or newer and Gradle 9.2.1:

```powershell
gradle test
gradle run
```

Package a Windows installer from Windows:

```powershell
gradle packageMsi
```

## Local data

ATLAS stores its local database and imported copies under:

```
%USERPROFILE%\\.atlas\\
  atlas.db
  library\\
```

Importing copies supported files into the ATLAS library. Original source files are never modified or deleted. Backups can be created with `AtlasBackupService`; restore validates the archive and stages its contents before replacing the local data.

## Supported import formats

EPUB, PDF, TXT, Markdown, FB2, CBZ, MP3, M4A, M4B, FLAC, and OGG.

EPUB opens offline in spine order; FB2 opens through a hardened XML text extractor; PDF opens through PDFBox with file, page, and character limits. TXT and Markdown open in the built-in text view. The current built-in readers are text-first: EPUB pagination, embedded images, TOC UI, and reader-side bookmark/highlight controls remain follow-up work. Scanned PDFs require OCR and show a text-unavailable notice; CBZ and audiobook playback still use the operating system's default application.

## Interoperability

The desktop and Android applications remain separate products. The portable `ReaderProgress` model defines a stable, format-specific location and normalized progress value for a future offline ATLAS Library Package exchange. No cloud account, telemetry, or network sync is required.

## Project principles

- Local-first. A user's library belongs to them.
- Preserve original imported files; never silently rewrite them.
- Keep platform-specific APIs behind adapters.
- Stable IDs and portable relative storage keys; never persist machine-specific absolute paths as identity.
- Backups must be validated before restore.
- No account, telemetry, cloud sync, or network dependency in the initial release.
- Desktop-first interaction: keyboard access, resizable layouts, drag-and-drop, and native file dialogs.


## Reader and annotations

- Text-first offline readers support EPUB, FB2, and selectable-text PDF. The desktop reading surface paginates long text and persists page progress.
- EPUB contents navigation currently uses generated page navigation; a parsed EPUB navigation-document / NCX chapter table of contents is still pending.
- Bookmarks and highlights are stored locally per book and can be reviewed or removed from Reading Activity. Highlight text is entered in the reader's annotation field; automatic OS text-selection capture is not available yet.
- CBZ archives open in an internal page viewer. MP3 audiobooks have built-in play/stop playback; other audiobook formats continue to use the operating system's default application.
- Writing Studio notes and reader annotations remain in the local SQLite database.

## Offline transfer status

The desktop backup archive contains the local catalogue database and imported library files and can be used as a full desktop backup/restore. It is not yet the cross-platform ATLAS interchange format: Android and Desktop do not yet exchange a versioned, normalized package for books, notes, bookmarks, highlights, and reading progress. Do not treat a desktop backup as an Android import package.
