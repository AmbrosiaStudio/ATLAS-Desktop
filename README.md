# ATLAS Desktop

**Your world of knowledge.** A calm, local-first desktop library and reading workspace.

ATLAS Desktop is the Windows-first desktop companion to ATLAS for Android. It has its own desktop-native experience and repository while following the same product identity and visual language.

## Current capabilities

- Compose Desktop shell with monochrome light/dark themes and persisted local theme preference.
- Six low-glare reading palettes (Paper, Sepia, Sage Mist, Charcoal, Dusk Blue, AMOLED) with persisted reader theme and font-size controls.
- SQLite catalogue with additive, startup-safe schema creation; existing `.atlas/atlas.db` and imported library paths are preserved.
- Multi-file import with duplicate-safe generated storage names, metadata extraction for EPUB/FB2, and rollback of copied files when catalogue insertion fails.
- Real user-created collections with add/remove/delete operations.
- Local Writing Studio with create, edit, autosaved-on-demand, and delete notes stored in SQLite.
- Search by title, author, and format; recently opened items.
- Built-in text view for TXT/Markdown and an offline EPUB 2/3 reader with spine-ordered chapters and parsed navigation-document / NCX contents.
- Portable backup archive for the SQLite catalogue and imported library, with validation and staged restore. Writing notes are included automatically because they live in the catalogue.
- Local-only reading data tables for progress, bookmarks, and highlights.
- Internal CBZ page viewer with fit-to-window, zoom, page slider, and keyboard navigation.
- MP3/M4A/M4B audiobook playback with seeking, playback speed, and per-file resume position.
- Versioned `.atlaspack` import/export for books, notes, collections, bookmarks, highlights, reading progress, and copied library files.

## Technology

- Kotlin/JVM
- Compose Multiplatform for Desktop
- JDK 17
- Gradle Kotlin DSL
- SQLite (local catalogue)
- Windows MSI distribution

## Install on Windows

1. Download the latest **ATLAS-Desktop-Windows-MSI** asset from [GitHub Releases](https://github.com/AmbrosiaStudio/ATLAS-Desktop/releases).
2. Open the `.msi` file and follow the installer. The package is configured for a per-user installation and should not require administrator elevation.
3. Launch **ATLAS** from the Start menu.

The installer bundles the application runtime. JDK and Gradle are only needed when building from source.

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

EPUB opens offline with chapter navigation and text pagination; embedded EPUB images and complex fixed-layout publications are not rendered yet. FB2 opens through a hardened XML text extractor; PDF opens through PDFBox with file, page, and character limits. TXT and Markdown open in the built-in text view. CBZ uses the internal zoomable page viewer. MP3/M4A/M4B use the built-in audiobook player; FLAC and OGG continue to use the operating system's default application. Scanned PDFs require OCR and show a text-unavailable notice.

## Interoperability

Desktop exports and imports a versioned `.atlaspack` ZIP package. Its normalized tables are documented in [the interchange format specification](docs/INTERCHANGE-PACKAGE.md). The Android counterpart must implement the same format before packages can be exchanged directly between platforms. No cloud account, telemetry, or network sync is required.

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
- EPUB contents navigation uses EPUB 3 navigation documents or EPUB 2 NCX labels and jumps to the corresponding chapter page. Embedded image rendering remains pending.
- Bookmarks and highlights are stored locally per book and can be reviewed or removed from Reading Activity. Highlight text is entered in the reader's annotation field; automatic OS text-selection capture is not available yet.
- CBZ archives open in an internal zoomable page viewer. MP3/M4A/M4B audiobooks have built-in playback, seeking, speed selection, and resume; FLAC/OGG remain external.
- Writing Studio notes and reader annotations remain in the local SQLite database.

## Offline transfer

Use **Export library package** and **Import library package** in the sidebar to move a portable `.atlaspack` archive. The existing backup/restore service remains a full desktop backup and is not interchangeable with `.atlaspack`. Android support for the documented package format is a separate implementation task.
