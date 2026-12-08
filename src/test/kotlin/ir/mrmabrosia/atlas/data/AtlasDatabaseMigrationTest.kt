package ir.mrmabrosia.atlas.data

import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AtlasDatabaseMigrationTest {
    @Test
    fun `opening legacy database preserves catalogue and adds current tables`() {
        val root = Files.createTempDirectory("atlas-migration-test")
        val databasePath = root.resolve("atlas.db")
        try {
            DriverManager.getConnection("jdbc:sqlite:$databasePath").use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeUpdate("""
                        CREATE TABLE books (
                            id TEXT PRIMARY KEY NOT NULL,
                            title TEXT NOT NULL,
                            author TEXT NOT NULL,
                            format TEXT NOT NULL,
                            relative_path TEXT NOT NULL UNIQUE,
                            added_at INTEGER NOT NULL,
                            last_opened_at INTEGER
                        )
                    """.trimIndent())
                    statement.executeUpdate("""
                        INSERT INTO books(id, title, author, format, relative_path, added_at)
                        VALUES ('legacy-1', 'Legacy title', 'Legacy author', 'EPUB', 'library/legacy.epub', 42)
                    """.trimIndent())
                    statement.execute("PRAGMA user_version = 1")
                }
            }

            val database = AtlasDatabase.open(databasePath)
            database.connection().use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT title FROM books WHERE id = 'legacy-1'").use {
                        assertTrue(it.next())
                        assertEquals("Legacy title", it.getString(1))
                    }
                    val tables = mutableSetOf<String>()
                    statement.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'").use { rows ->
                        while (rows.next()) tables += rows.getString(1)
                    }
                    assertTrue(setOf("reading_progress", "bookmarks", "highlights", "collections", "writing_notes").all { it in tables })
                    statement.executeQuery("PRAGMA user_version").use {
                        assertTrue(it.next())
                        assertEquals(3, it.getInt(1))
                    }
                }
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
