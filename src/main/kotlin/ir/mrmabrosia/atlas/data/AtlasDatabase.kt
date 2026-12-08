package ir.mrmabrosia.atlas.data

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

class AtlasDatabase private constructor(private val databasePath: Path) {
    init {
        Files.createDirectories(databasePath.parent)
        connection().use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS books (
                        id TEXT PRIMARY KEY NOT NULL,
                        title TEXT NOT NULL,
                        author TEXT NOT NULL,
                        format TEXT NOT NULL,
                        relative_path TEXT NOT NULL UNIQUE,
                        added_at INTEGER NOT NULL,
                        last_opened_at INTEGER
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_books_title ON books(title COLLATE NOCASE)")
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_books_last_opened ON books(last_opened_at)")
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS collections (
                        id TEXT PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS collection_books (
                        collection_id TEXT NOT NULL,
                        book_id TEXT NOT NULL,
                        added_at INTEGER NOT NULL,
                        PRIMARY KEY(collection_id, book_id),
                        FOREIGN KEY(collection_id) REFERENCES collections(id) ON DELETE CASCADE,
                        FOREIGN KEY(book_id) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_collection_books_book ON collection_books(book_id)")
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS reading_progress (
                        book_id TEXT PRIMARY KEY NOT NULL,
                        location TEXT NOT NULL DEFAULT '',
                        progress REAL NOT NULL DEFAULT 0 CHECK(progress >= 0 AND progress <= 1),
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(book_id) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS bookmarks (
                        id TEXT PRIMARY KEY NOT NULL,
                        book_id TEXT NOT NULL,
                        location TEXT NOT NULL,
                        label TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(book_id) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS highlights (
                        id TEXT PRIMARY KEY NOT NULL,
                        book_id TEXT NOT NULL,
                        location TEXT NOT NULL,
                        selected_text TEXT NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(book_id) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_bookmarks_book ON bookmarks(book_id)")
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_highlights_book ON highlights(book_id)")
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS writing_notes (
                        id TEXT PRIMARY KEY NOT NULL,
                        title TEXT NOT NULL,
                        body TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_writing_notes_updated ON writing_notes(updated_at)")
                statement.execute("PRAGMA user_version = 3")
            }
        }
    }

    fun connection(): Connection = DriverManager.getConnection("jdbc:sqlite:$databasePath").also { connection ->
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA foreign_keys = ON")
            statement.execute("PRAGMA busy_timeout = 5000")
        }
    }

    fun path(): Path = databasePath

    companion object {
        fun open(path: Path): AtlasDatabase = AtlasDatabase(path.toAbsolutePath().normalize())

        fun openDefault(): AtlasDatabase {
            val appDirectory = Path.of(System.getProperty("user.home"), ".atlas")
            return AtlasDatabase(appDirectory.resolve("atlas.db"))
        }
    }
}
