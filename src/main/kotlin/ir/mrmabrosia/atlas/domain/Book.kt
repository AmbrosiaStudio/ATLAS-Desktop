package ir.mrmabrosia.atlas.domain

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val format: String,
    val relativePath: String,
    val addedAt: Long,
    val lastOpenedAt: Long? = null
)

data class WritingNote(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class ReadingBookmark(
    val id: String,
    val bookId: String,
    val location: String,
    val label: String,
    val createdAt: Long
)

data class ReadingHighlight(
    val id: String,
    val bookId: String,
    val location: String,
    val selectedText: String,
    val note: String,
    val createdAt: Long
)

data class Collection(
    val id: String,
    val name: String,
    val createdAt: Long,
    val bookCount: Int = 0
)

interface BookRepository {
    fun all(): List<Book>
    fun search(query: String): List<Book>
    fun insert(book: Book)
    fun markOpened(id: String)
    fun recentlyOpened(limit: Int = 8): List<Book>
    fun count(): Int

    fun collections(): List<Collection>
    fun createCollection(name: String): Collection
    fun deleteCollection(id: String)
    fun addBookToCollection(collectionId: String, bookId: String)
    fun removeBookFromCollection(collectionId: String, bookId: String)
    fun booksInCollection(collectionId: String): List<Book>

    fun notes(): List<WritingNote>
    fun saveNote(note: WritingNote)
    fun deleteNote(id: String)
    fun readingProgress(bookId: String): ir.mrmabrosia.atlas.reader.ReaderProgress?
    fun saveReadingProgress(progress: ir.mrmabrosia.atlas.reader.ReaderProgress)
    fun bookmarks(bookId: String): List<ReadingBookmark>
    fun saveBookmark(bookmark: ReadingBookmark)
    fun deleteBookmark(id: String)
    fun highlights(bookId: String): List<ReadingHighlight>
    fun saveHighlight(highlight: ReadingHighlight)
    fun deleteHighlight(id: String)
}
