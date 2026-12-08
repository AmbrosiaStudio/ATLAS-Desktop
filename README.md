# ATLAS Desktop

**Your world of knowledge.** A calm, local-first desktop library and reading workspace.

ATLAS Desktop is the Windows-first desktop companion to ATLAS for Android. It has its own desktop-native experience and repository while following the same product identity and visual language.

## Current capabilities

- Compose Desktop shell with monochrome light/dark themes and persisted local theme preference.
- SQLite catalogue with additive, startup-safe schema creation; existing `.atlas/atlas.db` and imported library paths are preserved.
- Multi-file import with duplicate-safe generated storage names, metadata extraction for EPUB/FB2, and rollback of copied files when catalogue insertion fails.
- Real user-created collections with add/remove/delete operations.
- Search by title, author, and format; recently opened items.
- Built-in text view for TXT/Markdown and an offline EPUB text reader that follows the EPUB spine order.
- Portable backup archive for the SQLite catalogue and imported library, with validation and staged restore.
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

EPUB now opens in the built-in offline text reader. It follows the publication spine and extracts XHTML text; advanced pagination, images, table-of-contents navigation, bookmarks/highlights UI, and typography controls remain in the next reader iteration. TXT and Markdown open in the built-in text view. Other formats are handed to the operating system's default application until dedicated reader adapters are implemented.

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
