package ir.mrmabrosia.atlas.data

import ir.mrmabrosia.atlas.domain.Book
import ir.mrmabrosia.atlas.domain.BookRepository
import ir.mrmabrosia.atlas.domain.Collection
import ir.mrmabrosia.atlas.domain.WritingNote
import java.sql.ResultSet
import java.util.UUID

class SqliteBookRepository(private val database: AtlasDatabase) : BookRepository {
    override fun all(): List<Book> = query("SELECT * FROM books ORDER BY added_at DESC")

    override fun search(query: String): List<Book> {
        if (query.isBlank()) return all()
        val pattern = "%${query.trim().replace("%", "\\%").replace("_", "\\_")}%"
        database.connection().use { connection ->
            connection.prepareStatement(
                "SELECT * FROM books WHERE title LIKE ? ESCAPE '\\' OR author LIKE ? ESCAPE '\\' OR format LIKE ? ESCAPE '\\' ORDER BY title COLLATE NOCASE"
            ).use { statement ->
                statement.setString(1, pattern)
                statement.setString(2, pattern)
                statement.setString(3, pattern)
                statement.executeQuery().use { result -> return result.toBooks() }
            }
        }
    }

    override fun insert(book: Book) {
        database.connection().use { connection ->
            connection.prepareStatement(
                """INSERT INTO books
                   (id, title, author, format, relative_path, added_at, last_opened_at)
                   VALUES (?, ?, ?, ?, ?, ?, ?)"""
            ).use { statement ->
                statement.setString(1, book.id)
                statement.setString(2, book.title)
                statement.setString(3, book.author)
                statement.setString(4, book.format)
                statement.setString(5, book.relativePath)
                statement.setLong(6, book.addedAt)
                if (book.lastOpenedAt == null) statement.setNull(7, java.sql.Types.BIGINT)
                else statement.setLong(7, book.lastOpenedAt)
                statement.executeUpdate()
            }
        }
    }

    override fun markOpened(id: String) {
        database.connection().use { connection ->
            connection.prepareStatement("UPDATE books SET last_opened_at = ? WHERE id = ?").use { statement ->
                statement.setLong(1, System.currentTimeMillis())
                statement.setString(2, id)
                statement.executeUpdate()
            }
        }
    }

    override fun recentlyOpened(limit: Int): List<Book> = database.connection().use { connection ->
        connection.prepareStatement(
            "SELECT * FROM books WHERE last_opened_at IS NOT NULL ORDER BY last_opened_at DESC LIMIT ?"
        ).use { statement ->
            statement.setInt(1, limit.coerceAtLeast(1))
            statement.executeQuery().use { it.toBooks() }
        }
    }

    override fun count(): Int = database.connection().use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT COUNT(*) FROM books").use { result ->
                if (result.next()) result.getInt(1) else 0
            }
        }
    }

    override fun collections(): List<Collection> = database.connection().use { connection ->
        connection.prepareStatement(
            """SELECT c.id, c.name, c.created_at, COUNT(cb.book_id) AS book_count
               FROM collections c LEFT JOIN collection_books cb ON cb.collection_id = c.id
               GROUP BY c.id, c.name, c.created_at ORDER BY c.name COLLATE NOCASE"""
        ).use { statement ->
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) add(Collection(
                        result.getString("id"), result.getString("name"),
                        result.getLong("created_at"), result.getInt("book_count")
                    ))
                }
            }
        }
    }

    override fun createCollection(name: String): Collection {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "Collection name cannot be empty." }
        require(normalized.length <= 80) { "Collection name must be 80 characters or fewer." }
        val collection = Collection(UUID.randomUUID().toString(), normalized, System.currentTimeMillis())
        database.connection().use { connection ->
            connection.prepareStatement("INSERT INTO collections(id, name, created_at) VALUES (?, ?, ?)").use { statement ->
                statement.setString(1, collection.id)
                statement.setString(2, collection.name)
                statement.setLong(3, collection.createdAt)
                statement.executeUpdate()
            }
        }
        return collection
    }

    override fun deleteCollection(id: String) {
        database.connection().use { connection ->
            connection.prepareStatement("DELETE FROM collections WHERE id = ?").use {
                it.setString(1, id)
                it.executeUpdate()
            }
        }
    }

    override fun addBookToCollection(collectionId: String, bookId: String) {
        database.connection().use { connection ->
            connection.prepareStatement(
                "INSERT OR IGNORE INTO collection_books(collection_id, book_id, added_at) VALUES (?, ?, ?)"
            ).use {
                it.setString(1, collectionId)
                it.setString(2, bookId)
                it.setLong(3, System.currentTimeMillis())
                it.executeUpdate()
            }
        }
    }

    override fun removeBookFromCollection(collectionId: String, bookId: String) {
        database.connection().use { connection ->
            connection.prepareStatement("DELETE FROM collection_books WHERE collection_id = ? AND book_id = ?").use {
                it.setString(1, collectionId)
                it.setString(2, bookId)
                it.executeUpdate()
            }
        }
    }

    override fun booksInCollection(collectionId: String): List<Book> = database.connection().use { connection ->
        connection.prepareStatement(
            """SELECT b.* FROM books b INNER JOIN collection_books cb ON cb.book_id = b.id
               WHERE cb.collection_id = ? ORDER BY cb.added_at DESC"""
        ).use { statement ->
            statement.setString(1, collectionId)
            statement.executeQuery().use { it.toBooks() }
        }
    }

    override fun notes(): List<WritingNote> = database.connection().use { connection ->
        connection.prepareStatement(
            "SELECT id, title, body, created_at, updated_at FROM writing_notes ORDER BY updated_at DESC"
        ).use { statement ->
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) add(
                        WritingNote(
                            id = result.getString("id"),
                            title = result.getString("title"),
                            body = result.getString("body"),
                            createdAt = result.getLong("created_at"),
                            updatedAt = result.getLong("updated_at")
                        )
                    )
                }
            }
        }
    }

    override fun saveNote(note: WritingNote) {
        val title = note.title.trim()
        require(title.isNotEmpty()) { "Note title cannot be empty." }
        require(title.length <= 160) { "Note title must be 160 characters or fewer." }
        require(note.body.length <= 1_000_000) { "Note body is too large to save." }
        database.connection().use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO writing_notes(id, title, body, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    title = excluded.title,
                    body = excluded.body,
                    updated_at = excluded.updated_at
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, note.id)
                statement.setString(2, title)
                statement.setString(3, note.body)
                statement.setLong(4, note.createdAt)
                statement.setLong(5, note.updatedAt)
                statement.executeUpdate()
            }
        }
    }

    override fun deleteNote(id: String) {
        database.connection().use { connection ->
            connection.prepareStatement("DELETE FROM writing_notes WHERE id = ?").use { statement ->
                statement.setString(1, id)
                statement.executeUpdate()
            }
        }
    }

    private fun query(sql: String): List<Book> = database.connection().use { connection ->
        connection.createStatement().use { statement -> statement.executeQuery(sql).use { it.toBooks() } }
    }

    private fun ResultSet.toBooks(): List<Book> = buildList {
        while (next()) {
            val lastOpened = getLong("last_opened_at").let { if (wasNull()) null else it }
            add(Book(
                id = getString("id"), title = getString("title"), author = getString("author"),
                format = getString("format"), relativePath = getString("relative_path"),
                addedAt = getLong("added_at"), lastOpenedAt = lastOpened
            ))
        }
    }
}
