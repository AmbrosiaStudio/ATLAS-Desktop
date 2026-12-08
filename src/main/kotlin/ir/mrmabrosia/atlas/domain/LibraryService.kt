package ir.mrmabrosia.atlas.domain

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import ir.mrmabrosia.atlas.reader.BookMetadataExtractor

class LibraryService(
    private val repository: BookRepository,
    private val libraryDirectory: Path
) {
    private val metadataExtractor = BookMetadataExtractor()
    private val supportedExtensions = setOf("epub", "pdf", "txt", "md", "markdown", "fb2", "cbz", "mp3", "m4a", "m4b", "flac", "ogg")

    fun importFiles(files: List<Path>): ImportResult {
        Files.createDirectories(libraryDirectory)
        var imported = 0
        val rejected = mutableListOf<String>()

        files.forEach { source ->
            val extension = source.fileName?.toString()?.substringAfterLast('.', "")?.lowercase().orEmpty()
            if (!Files.isRegularFile(source) || extension !in supportedExtensions) {
                rejected += source.fileName?.toString() ?: source.toString()
                return@forEach
            }
            var destination: Path? = null
            try {
                val id = UUID.randomUUID().toString()
                val safeName = source.fileName.toString().replace(Regex("[^A-Za-z0-9._-]"), "_")
                val storedName = "$id-$safeName"
                destination = libraryDirectory.resolve(storedName).normalize()
                require(destination.startsWith(libraryDirectory.normalize())) { "Invalid destination path." }
                Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES)
                val metadata = metadataExtractor.extract(source)
                repository.insert(Book(
                    id = id,
                    title = metadata.title,
                    author = metadata.author,
                    format = extension.uppercase(),
                    relativePath = "library/$storedName",
                    addedAt = System.currentTimeMillis()
                ))
                imported++
            } catch (_: Exception) {
                destination?.let { runCatching { Files.deleteIfExists(it) } }
                rejected += source.fileName?.toString() ?: source.toString()
            }
        }
        return ImportResult(imported, rejected)
    }

    fun resolve(book: Book): Path {
        val root = libraryDirectory.toRealPath()
        val resolved = root.parent.resolve(book.relativePath).toAbsolutePath().normalize()
        require(resolved.startsWith(root)) { "The stored library path is invalid." }
        val realFile = resolved.toRealPath()
        require(realFile.startsWith(root)) { "The stored library file resolves outside the library." }
        require(Files.isRegularFile(realFile)) { "The imported file is missing." }
        return realFile
    }

    fun open(book: Book): Path {
        val file = resolve(book)
        repository.markOpened(book.id)
        return file
    }

    data class ImportResult(val imported: Int, val rejected: List<String>)
}
