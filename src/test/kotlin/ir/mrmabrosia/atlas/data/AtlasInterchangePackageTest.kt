package ir.mrmabrosia.atlas.data

import ir.mrmabrosia.atlas.domain.Book
import ir.mrmabrosia.atlas.domain.ReadingBookmark
import ir.mrmabrosia.atlas.domain.ReadingHighlight
import ir.mrmabrosia.atlas.domain.WritingNote
import ir.mrmabrosia.atlas.reader.ReaderProgress
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AtlasInterchangePackageTest {
    @Test
    fun `package round trip preserves library notes collections and reading state`() {
        val root = Files.createTempDirectory("atlas-package-test")
        try {
            val sourceDirectory = root.resolve("source")
            val sourceLibrary = sourceDirectory.resolve("library")
            Files.createDirectories(sourceLibrary)
            val sourceDb = AtlasDatabase.open(sourceDirectory.resolve("atlas.db"))
            val source = SqliteBookRepository(sourceDb)
            val sourceBookFile = sourceLibrary.resolve("sample.txt")
            Files.writeString(sourceBookFile, "A small book.")
            source.insert(Book("book-1", "Sample", "Writer", "TXT", "library/sample.txt", 100))
            source.saveNote(WritingNote("note-1", "Idea", "Keep this note.", 10, 20))
            source.saveReadingProgress(ReaderProgress("book-1", "page:3", 0.6, 30))
            source.saveBookmark(ReadingBookmark("mark-1", "book-1", "page:3", "Important", 40))
            source.saveHighlight(ReadingHighlight("highlight-1", "book-1", "page:3", "Selected passage", "Remember", 50))
            val shelf = source.createCollection("Favorites")
            source.addBookToCollection(shelf.id, "book-1")

            val packageFile = root.resolve("library.atlaspack")
            AtlasInterchangePackage(sourceDb, sourceDirectory).export(packageFile)
            assertTrue(Files.size(packageFile) > 0)

            val targetDirectory = root.resolve("target")
            Files.createDirectories(targetDirectory)
            val targetDb = AtlasDatabase.open(targetDirectory.resolve("atlas.db"))
            val target = SqliteBookRepository(targetDb)
            val summary = AtlasInterchangePackage(targetDb, targetDirectory).import(packageFile)

            assertEquals(1, summary.books)
            assertEquals(1, summary.notes)
            assertEquals(1, summary.bookmarks)
            assertEquals(1, summary.highlights)
            assertEquals(1, summary.progressRecords)
            assertEquals("Sample", target.all().single().title)
            assertEquals("A small book.", Files.readString(targetDirectory.resolve(target.all().single().relativePath)))
            assertEquals("Keep this note.", target.notes().single().body)
            assertEquals("page:3", target.readingProgress("book-1")?.location)
            assertEquals("Important", target.bookmarks("book-1").single().label)
            assertEquals("Selected passage", target.highlights("book-1").single().selectedText)
            assertEquals("Favorites", target.collections().single().name)
            assertEquals(listOf("book-1"), target.booksInCollection(target.collections().single().id).map { it.id })
            val repeatedImport = AtlasInterchangePackage(targetDb, targetDirectory).import(packageFile)
            assertEquals(0, repeatedImport.books)
            assertEquals(0, repeatedImport.notes)
            assertEquals(0, repeatedImport.bookmarks)
            assertEquals(1, target.all().size)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
