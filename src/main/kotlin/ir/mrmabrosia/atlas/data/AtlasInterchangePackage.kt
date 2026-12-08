package ir.mrmabrosia.atlas.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.sql.Connection
import java.util.Base64
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Versioned, offline ATLAS library exchange package.
 * The package is intentionally independent from SQLite's binary database format.
 */
class AtlasInterchangePackage(
    private val database: AtlasDatabase,
    private val appDirectory: Path
) {
    data class ImportSummary(
        val books: Int,
        val notes: Int,
        val collections: Int,
        val bookmarks: Int,
        val highlights: Int,
        val progressRecords: Int
    )

    fun export(destination: Path): Path {
        require(destination.fileName.toString().endsWith(".atlaspack", ignoreCase = true)) {
            "ATLAS packages must use the .atlaspack extension."
        }
        Files.createDirectories(destination.toAbsolutePath().parent)
        ZipOutputStream(BufferedOutputStream(Files.newOutputStream(destination))).use { zip ->
            put(zip, "manifest.properties", "format=atlas-library-package\nversion=1\nencoding=base64url-tsv\n")
            database.connection().use { connection ->
                writeTable(zip, connection, "books.tsv",
                    "SELECT id,title,author,format,relative_path,added_at,COALESCE(last_opened_at,'') FROM books")
                writeTable(zip, connection, "notes.tsv",
                    "SELECT id,title,body,created_at,updated_at FROM writing_notes")
                writeTable(zip, connection, "progress.tsv",
                    "SELECT book_id,location,progress,updated_at FROM reading_progress")
                writeTable(zip, connection, "bookmarks.tsv",
                    "SELECT id,book_id,location,label,created_at FROM bookmarks")
                writeTable(zip, connection, "highlights.tsv",
                    "SELECT id,book_id,location,selected_text,note,created_at FROM highlights")
                writeTable(zip, connection, "collections.tsv",
                    "SELECT id,name,created_at FROM collections")
                writeTable(zip, connection, "collection-books.tsv",
                    "SELECT collection_id,book_id,added_at FROM collection_books")
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT relative_path FROM books").use { rows ->
                        while (rows.next()) {
                            val relative = safeRelativePath(rows.getString(1))
                            require(relative.startsWith("library/")) { "A book path is outside the library folder." }
                            val file = appDirectory.resolve(relative).normalize()
                            require(file.startsWith(appDirectory.normalize()) && Files.isRegularFile(file)) {
                                "A library file is missing: $relative"
                            }
                            zip.putNextEntry(ZipEntry(relative.replace(92.toChar(), '/')))
                            Files.newInputStream(file).use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
        }
        return destination
    }

    fun validate(packageFile: Path) {
        require(Files.isRegularFile(packageFile)) { "The ATLAS package file does not exist." }
        ZipFile(packageFile.toFile()).use { zip ->
            val manifest = zip.getEntry("manifest.properties")
                ?: error("The package manifest is missing.")
            val manifestText = zip.getInputStream(manifest).use { it.readBytes().toString(Charsets.UTF_8) }
            require("format=atlas-library-package" in manifestText && "version=1" in manifestText) {
                "This ATLAS package version is not supported."
            }
            val required = setOf(
                "books.tsv", "notes.tsv", "progress.tsv", "bookmarks.tsv",
                "highlights.tsv", "collections.tsv", "collection-books.tsv"
            )
            required.forEach { require(zip.getEntry("data/$it") != null) { "Package data is incomplete: $it" } }
            var entries = 0
            var totalBytes = 0L
            val iterator = zip.entries()
            while (iterator.hasMoreElements()) {
                val entry = iterator.nextElement()
                entries++
                require(entries <= MAX_ENTRIES) { "The package contains too many entries." }
                val name = entry.name
                if (name != "manifest.properties" && !name.startsWith("data/")) {
                    val archivePath = safeRelativePath(name.removeSuffix("/"))
                    require(archivePath.startsWith("library/")) { "The package contains an unexpected file path." }
                }
                if (!entry.isDirectory) {
                    totalBytes += entry.size.coerceAtLeast(0)
                    require(totalBytes <= MAX_TOTAL_BYTES) { "The package is too large to import safely." }
                }
            }
        }
    }

    fun import(packageFile: Path): ImportSummary {
        validate(packageFile)
        Files.createDirectories(appDirectory)
        val staging = Files.createTempDirectory(appDirectory.parent ?: appDirectory, "atlas-import-")
        val createdFiles = mutableListOf<Path>()
        try {
            ZipInputStream(BufferedInputStream(Files.newInputStream(packageFile))).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val relative = if (entry.name.startsWith("data/")) entry.name else safeRelativePath(entry.name)
                    val target = staging.resolve(relative).normalize()
                    require(target.startsWith(staging)) { "The package contains an unsafe path." }
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target).use { output -> input.copyTo(output) }
                }
            }

            val books = readRows(staging.resolve("data/books.tsv"), 7)
            val notes = readRows(staging.resolve("data/notes.tsv"), 5)
            val progress = readRows(staging.resolve("data/progress.tsv"), 4)
            val bookmarks = readRows(staging.resolve("data/bookmarks.tsv"), 5)
            val highlights = readRows(staging.resolve("data/highlights.tsv"), 6)
            val collections = readRows(staging.resolve("data/collections.tsv"), 3)
            val memberships = readRows(staging.resolve("data/collection-books.tsv"), 3)

            var importedBooks = 0
            var importedNotes = 0
            var importedCollections = 0
            var importedBookmarks = 0
            var importedHighlights = 0
            var importedProgress = 0
            val availableBookIds = mutableSetOf<String>()
            val collectionIdMap = mutableMapOf<String, String>()

            database.connection().use { connection ->
                connection.autoCommit = false
                try {
                    books.forEach { row ->
                        val id = row[0]
                        val exists = connection.prepareStatement("SELECT 1 FROM books WHERE id = ?").use {
                            it.setString(1, id)
                            it.executeQuery().use { result -> result.next() }
                        }
                        if (exists) {
                            availableBookIds += id
                            return@forEach
                        }
                        val oldPath = safeRelativePath(row[4])
                        require(oldPath.startsWith("library/")) { "A book path is outside the library folder." }
                        val source = staging.resolve(oldPath).normalize()
                        require(source.startsWith(staging) && Files.isRegularFile(source)) {
                            "A book file is missing from the package: $oldPath"
                        }
                        val libraryDirectory = appDirectory.resolve("library")
                        Files.createDirectories(libraryDirectory)
                        val destination = libraryDirectory.resolve("${UUID.randomUUID()}-${source.fileName}")
                        Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES)
                        createdFiles.add(destination)
                        val newRelativePath = "library/${destination.fileName}"
                        connection.prepareStatement(
                            "INSERT INTO books(id,title,author,format,relative_path,added_at,last_opened_at) VALUES(?,?,?,?,?,?,?)"
                        ).use { statement ->
                            statement.setString(1, id); statement.setString(2, row[1])
                            statement.setString(3, row[2]); statement.setString(4, row[3])
                            statement.setString(5, newRelativePath); statement.setLong(6, row[5].toLong())
                            if (row[6].isBlank()) statement.setNull(7, java.sql.Types.BIGINT)
                            else statement.setLong(7, row[6].toLong())
                            statement.executeUpdate()
                        }
                        availableBookIds += id
                        importedBooks++
                    }

                    collections.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO collections(id,name,created_at) VALUES(?,?,?)").use {
                            it.setString(1, row[0]); it.setString(2, row[1]); it.setLong(3, row[2].toLong())
                            importedCollections += it.executeUpdate()
                        }
                        val resolvedId = connection.prepareStatement("SELECT id FROM collections WHERE id = ?").use {
                            it.setString(1, row[0])
                            it.executeQuery().use { result -> if (result.next()) result.getString(1) else null }
                        } ?: connection.prepareStatement("SELECT id FROM collections WHERE name = ? COLLATE NOCASE").use {
                            it.setString(1, row[1])
                            it.executeQuery().use { result -> if (result.next()) result.getString(1) else null }
                        }
                        if (resolvedId != null) collectionIdMap[row[0]] = resolvedId
                    }
                    notes.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO writing_notes(id,title,body,created_at,updated_at) VALUES(?,?,?,?,?)").use {
                            it.setString(1, row[0]); it.setString(2, row[1]); it.setString(3, row[2])
                            it.setLong(4, row[3].toLong()); it.setLong(5, row[4].toLong())
                            importedNotes += it.executeUpdate()
                        }
                    }
                    progress.filter { it[0] in availableBookIds }.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO reading_progress(book_id,location,progress,updated_at) VALUES(?,?,?,?)").use {
                            it.setString(1, row[0]); it.setString(2, row[1]); it.setDouble(3, row[2].toDouble())
                            it.setLong(4, row[3].toLong()); importedProgress += it.executeUpdate()
                        }
                    }
                    bookmarks.filter { it[1] in availableBookIds }.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO bookmarks(id,book_id,location,label,created_at) VALUES(?,?,?,?,?)").use {
                            it.setString(1, row[0]); it.setString(2, row[1]); it.setString(3, row[2])
                            it.setString(4, row[3]); it.setLong(5, row[4].toLong())
                            importedBookmarks += it.executeUpdate()
                        }
                    }
                    highlights.filter { it[1] in availableBookIds }.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO highlights(id,book_id,location,selected_text,note,created_at) VALUES(?,?,?,?,?,?)").use {
                            it.setString(1, row[0]); it.setString(2, row[1]); it.setString(3, row[2])
                            it.setString(4, row[3]); it.setString(5, row[4]); it.setLong(6, row[5].toLong())
                            importedHighlights += it.executeUpdate()
                        }
                    }
                    memberships.filter { it[0] in collectionIdMap && it[1] in availableBookIds }.forEach { row ->
                        connection.prepareStatement("INSERT OR IGNORE INTO collection_books(collection_id,book_id,added_at) VALUES(?,?,?)").use {
                            it.setString(1, collectionIdMap.getValue(row[0])); it.setString(2, row[1]); it.setLong(3, row[2].toLong())
                            it.executeUpdate()
                        }
                    }
                    connection.commit()
                } catch (error: Exception) {
                    connection.rollback()
                    throw error
                } finally {
                    connection.autoCommit = true
                }
            }
            return ImportSummary(importedBooks, importedNotes, importedCollections, importedBookmarks, importedHighlights, importedProgress)
        } catch (error: Exception) {
            createdFiles.forEach { runCatching { Files.deleteIfExists(it) } }
            throw error
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    private fun writeTable(zip: ZipOutputStream, connection: Connection, name: String, sql: String) {
        val rows = connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                val count = result.metaData.columnCount
                buildList {
                    while (result.next()) add((1..count).map { result.getString(it).orEmpty() })
                }
            }
        }
        val text = rows.joinToString("\n") { row -> row.joinToString("\t") { encode(it) } }
        put(zip, "data/$name", text)
    }

    private fun readRows(file: Path, columns: Int): List<List<String>> {
        require(Files.isRegularFile(file)) { "Package data is missing: ${file.fileName}" }
        val text = Files.readString(file)
        if (text.isBlank()) return emptyList()
        return text.lineSequence().filter(String::isNotBlank).map { line ->
            val values = line.split('\t')
            require(values.size == columns) { "A package data row is malformed." }
            values.map(::decode)
        }.toList()
    }

    private fun put(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun safeRelativePath(value: String): String {
        val normalized = value.replace(92.toChar(), '/')
        require(!normalized.startsWith("/") && !Regex("^[A-Za-z]:").containsMatchIn(normalized)) {
            "The package contains an absolute path."
        }
        val parts = normalized.split('/')
        require(parts.isNotEmpty() && parts.none { it.isBlank() || it == "." || it == ".." }) {
            "The package contains an unsafe relative path."
        }
        return parts.joinToString("/")
    }

    private fun encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decode(value: String): String =
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)

    companion object {
        private const val MAX_ENTRIES = 20_000
        private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
    }
}
