package ir.mrmabrosia.atlas.domain

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class LibraryServiceTest {
    @Test
    fun `import copies supported files and preserves the original`() {
        val root = Files.createTempDirectory("atlas-library-test")
        try {
            val source = root.resolve("A small book.txt")
            Files.writeString(source, "Original content")
            val repository = InMemoryBookRepository()
            val service = LibraryService(repository, root.resolve(".atlas/library"))

            val result = service.importFiles(listOf(source))

            assertEquals(1, result.imported)
            assertTrue(result.rejected.isEmpty())
            assertEquals("Original content", Files.readString(source))
            assertEquals(1, repository.all().size)

            val imported = repository.all().single()
            assertEquals("A small book", imported.title)
            assertEquals("TXT", imported.format)
            assertEquals("Original content", Files.readString(service.resolve(imported)))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `resolve rejects paths outside the library root`() {
        val root = Files.createTempDirectory("atlas-library-test")
        try {
            val library = root.resolve(".atlas/library")
            Files.createDirectories(library)
            val service = LibraryService(InMemoryBookRepository(), library)
            val outside = root.resolve("private.txt")
            Files.writeString(outside, "private")
            val forged = Book("id", "private", "Unknown", "TXT", "../private.txt", 1)
            assertFailsWith<IllegalArgumentException> { service.resolve(forged) }
        } finally { root.toFile().deleteRecursively() }
    }

    @Test
    fun `failed catalogue insert removes copied file`() {
        val root = Files.createTempDirectory("atlas-library-test")
        try {
            val source = root.resolve("book.txt")
            Files.writeString(source, "contents")
            val failing = object : InMemoryBookRepository() { override fun insert(book: Book) { error("database unavailable") } }
            val library = root.resolve(".atlas/library")
            val result = LibraryService(failing, library).importFiles(listOf(source))
            assertEquals(0, result.imported)
            assertEquals(listOf("book.txt"), result.rejected)
            assertEquals(0L, Files.list(library).use { it.count() })
            assertEquals("contents", Files.readString(source))
        } finally { root.toFile().deleteRecursively() }
    }
    @Test
    fun `unsupported files are rejected without entering the catalogue`() {
        val root = Files.createTempDirectory("atlas-library-test")
        try {
            val source = root.resolve("payload.exe")
            Files.writeString(source, "not a book")
            val repository = InMemoryBookRepository()
            val service = LibraryService(repository, root.resolve(".atlas/library"))

            val result = service.importFiles(listOf(source))

            assertEquals(0, result.imported)
            assertEquals(listOf("payload.exe"), result.rejected)
            assertTrue(repository.all().isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private open class InMemoryBookRepository : BookRepository {
        private val books = mutableListOf<Book>()

        override fun all(): List<Book> = books.toList()
        override fun search(query: String): List<Book> =
            books.filter { it.title.contains(query, ignoreCase = true) }
        override fun insert(book: Book) { books += book }
        override fun markOpened(id: String) = Unit
        override fun recentlyOpened(limit: Int): List<Book> = emptyList()
        override fun count(): Int = books.size
        private val shelves = mutableListOf<Collection>()
        private val memberships = mutableMapOf<String, MutableSet<String>>()
        override fun collections(): List<Collection> = shelves.map { it.copy(bookCount = memberships[it.id]?.size ?: 0) }
        override fun createCollection(name: String): Collection {
            val value = Collection(java.util.UUID.randomUUID().toString(), name.trim(), System.currentTimeMillis())
            shelves += value
            return value
        }
        override fun deleteCollection(id: String) { shelves.removeAll { it.id == id }; memberships.remove(id) }
        override fun addBookToCollection(collectionId: String, bookId: String) { memberships.getOrPut(collectionId) { mutableSetOf() }.add(bookId) }
        override fun removeBookFromCollection(collectionId: String, bookId: String) { memberships[collectionId]?.remove(bookId) }
        override fun booksInCollection(collectionId: String): List<Book> = books.filter { it.id in (memberships[collectionId] ?: emptySet()) }

        override fun notes(): List<WritingNote> = emptyList()
        override fun saveNote(note: WritingNote) = Unit
        override fun deleteNote(id: String) = Unit
        override fun readingProgress(bookId: String): ir.mrmabrosia.atlas.reader.ReaderProgress? = null
        override fun saveReadingProgress(progress: ir.mrmabrosia.atlas.reader.ReaderProgress) = Unit
        override fun bookmarks(bookId: String): List<ReadingBookmark> = emptyList()
        override fun saveBookmark(bookmark: ReadingBookmark) = Unit
        override fun deleteBookmark(id: String) = Unit
        override fun highlights(bookId: String): List<ReadingHighlight> = emptyList()
        override fun saveHighlight(highlight: ReadingHighlight) = Unit
        override fun deleteHighlight(id: String) = Unit
    }
}
