package ir.mrmabrosia.atlas.data

import ir.mrmabrosia.atlas.domain.Book
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SqliteBookRepositoryTest {
    @Test
    fun `collections persist membership and cascade on delete`() {
        val root = Files.createTempDirectory("atlas-sqlite-test")
        try {
            val database = AtlasDatabase.open(root.resolve("atlas.db"))
            val repository = SqliteBookRepository(database)
            val book = Book("book-1", "The Book", "A. Writer", "EPUB", "library/book.epub", 1)
            repository.insert(book)

            val collection = repository.createCollection("Favorites")
            repository.addBookToCollection(collection.id, book.id)
            assertEquals(1, repository.collections().single().bookCount)
            assertEquals(listOf(book.id), repository.booksInCollection(collection.id).map { it.id })

            repository.removeBookFromCollection(collection.id, book.id)
            assertEquals(0, repository.collections().single().bookCount)
            repository.addBookToCollection(collection.id, book.id)
            repository.deleteCollection(collection.id)
            assertEquals(emptyList(), repository.collections())
            assertEquals(1, repository.count())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `writing notes persist and can be updated or deleted`() {
        val root = Files.createTempDirectory("atlas-notes-test")
        try {
            val repository = SqliteBookRepository(AtlasDatabase.open(root.resolve("atlas.db")))
            val note = ir.mrmabrosia.atlas.domain.WritingNote(
                id = "note-1",
                title = "First thought",
                body = "A durable local note.",
                createdAt = 10,
                updatedAt = 10
            )
            repository.saveNote(note)
            assertEquals(note, repository.notes().single())

            repository.saveNote(note.copy(title = "Updated thought", body = "Edited locally.", updatedAt = 20))
            assertEquals("Updated thought", repository.notes().single().title)
            assertEquals("Edited locally.", repository.notes().single().body)

            repository.deleteNote(note.id)
            assertEquals(emptyList(), repository.notes())
        } finally {
            root.toFile().deleteRecursively()
        }
    }


    @Test
    fun `reading progress bookmarks and highlights persist`() {
        val root = Files.createTempDirectory("atlas-reader-data-test")
        try {
            val repository = SqliteBookRepository(AtlasDatabase.open(root.resolve("atlas.db")))
            repository.insert(Book("reader-1", "Reader", "Author", "EPUB", "library/reader.epub", 1))
            val progress = ir.mrmabrosia.atlas.reader.ReaderProgress("reader-1", "page:4", 0.4, 10)
            repository.saveReadingProgress(progress)
            assertEquals(progress, repository.readingProgress("reader-1"))

            val bookmark = ir.mrmabrosia.atlas.domain.ReadingBookmark("mark-1", "reader-1", "page:4", "Important", 11)
            repository.saveBookmark(bookmark)
            assertEquals(listOf(bookmark), repository.bookmarks("reader-1"))
            repository.deleteBookmark(bookmark.id)
            assertEquals(emptyList(), repository.bookmarks("reader-1"))

            val highlight = ir.mrmabrosia.atlas.domain.ReadingHighlight("highlight-1", "reader-1", "page:4", "A meaningful passage", "Remember this", 12)
            repository.saveHighlight(highlight)
            assertEquals(listOf(highlight), repository.highlights("reader-1"))
            repository.deleteHighlight(highlight.id)
            assertEquals(emptyList(), repository.highlights("reader-1"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `search treats wildcard characters as literal input`() {
        val root = Files.createTempDirectory("atlas-sqlite-test")
        try {
            val repository = SqliteBookRepository(AtlasDatabase.open(root.resolve("atlas.db")))
            repository.insert(Book("1", "100% real", "Writer", "TXT", "library/a.txt", 1))
            repository.insert(Book("2", "1000 real", "Writer", "TXT", "library/b.txt", 2))
            assertEquals(listOf("100% real"), repository.search("%").map { it.title })
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
