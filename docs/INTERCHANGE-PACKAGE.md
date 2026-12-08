# ATLAS Library Package (ALP) — version 1

The `.atlaspack` file is a ZIP archive designed for offline transfer between ATLAS clients. It is not a copy of the desktop SQLite database. The archive uses a versioned manifest and normalized, platform-neutral records so Android can implement the same contract without depending on SQLite.

## Archive layout

```
manifest.properties
data/
  books.tsv
  notes.tsv
  progress.tsv
  bookmarks.tsv
  highlights.tsv
  collections.tsv
  collection-books.tsv
library/
  <stored library files>
```

The manifest is UTF-8 properties text:

```properties
format=atlas-library-package
version=1
encoding=base64url-tsv
```

Unknown versions must be rejected without modifying the current library. Unknown top-level paths must also be rejected.

## Record encoding

Each data file is UTF-8 text. Each line is one record; fields are separated by a literal tab. Every field is independently encoded using Base64 URL-safe encoding without padding. Empty values are represented by an empty Base64 field. This avoids quoting, delimiter, newline, and locale problems.

Field order:

| File | Fields |
|---|---|
| `books.tsv` | id, title, author, format, relative_path, added_at, last_opened_at |
| `notes.tsv` | id, title, body, created_at, updated_at |
| `progress.tsv` | book_id, location, progress, updated_at |
| `bookmarks.tsv` | id, book_id, location, label, created_at |
| `highlights.tsv` | id, book_id, location, selected_text, note, created_at |
| `collections.tsv` | id, name, created_at |
| `collection-books.tsv` | collection_id, book_id, added_at |

Timestamps are Unix milliseconds. Progress is a normalized decimal from 0.0 to 1.0. Locations are opaque format-specific strings; clients must preserve unknown location strings rather than rewriting them.

## Library files

Book records use relative paths rooted under `library/`. The matching archive entry must exist. Importers must reject absolute paths, parent traversal, duplicate unsafe paths, and files outside the library root. A client may rename copied files internally, but must update the local book record while preserving the package book ID.

## Import semantics

- Validate the manifest, all required data files, row field counts, path safety, and archive limits before writing.
- Stage archive contents before modifying the catalogue.
- Preserve existing records on ID conflicts; imports are additive and idempotent.
- Do not overwrite an existing note, bookmark, highlight, progress record, or collection.
- Skip relationship records whose referenced book or collection is unavailable.
- Commit database changes transactionally. If the transaction fails, remove any files copied during that import.
- Keep the user's existing library and database intact on invalid or unsupported packages.

## Compatibility

Version 1 includes books, imported files, writing notes, collections, collection membership, reading progress, bookmarks, and highlights. It does not include app preferences, cached thumbnails, credentials, cloud data, or machine-specific absolute paths.

Desktop implements version 1 export, validation, and import. The Android app must implement this same archive contract before direct Android/Desktop package exchange is considered complete.
