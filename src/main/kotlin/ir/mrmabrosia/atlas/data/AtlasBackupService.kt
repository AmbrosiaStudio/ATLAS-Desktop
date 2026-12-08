package ir.mrmabrosia.atlas.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable, offline backup of the catalogue and imported library.
 * Restore is staged and validated before replacing the current data directory.
 */
class AtlasBackupService(private val appDirectory: Path) {
    private val databaseName = "atlas.db"
    private val libraryName = "library"

    fun createBackup(destination: Path): Path {
        require(Files.isRegularFile(appDirectory.resolve(databaseName))) { "ATLAS database was not found." }
        Files.createDirectories(destination.toAbsolutePath().parent)
        ZipOutputStream(BufferedOutputStream(Files.newOutputStream(destination))).use { zip ->
            zip.putNextEntry(ZipEntry("atlas-backup-version.txt"))
            zip.write("1".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            addFile(zip, appDirectory.resolve(databaseName), databaseName)
            val library = appDirectory.resolve(libraryName)
            if (Files.isDirectory(library)) {
                Files.walk(library).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { file ->
                        val relative = appDirectory.relativize(file).toString().replace('\\', '/')
                        addFile(zip, file, relative)
                    }
                }
            }
        }
        return destination
    }

    fun validateBackup(backup: Path): BackupValidation {
        require(Files.isRegularFile(backup)) { "Backup file does not exist." }
        var hasDatabase = false
        var hasManifest = false
        ZipInputStream(BufferedInputStream(Files.newInputStream(backup))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val safe = safeEntryPath(entry.name)
                require(!entry.isDirectory || safe.isNotEmpty()) { "Invalid backup directory entry." }
                if (entry.name == "atlas-backup-version.txt") {
                    hasManifest = zip.readBytes().toString(Charsets.UTF_8).trim() == "1"
                } else if (entry.name == databaseName) {
                    hasDatabase = true
                    // Read the entry fully so truncated archives are rejected.
                    zip.readBytes()
                } else {
                    require(safe == libraryName || safe.startsWith("$libraryName/")) {
                        "Backup contains an unexpected path."
                    }
                    zip.readBytes()
                }
                zip.closeEntry()
            }
        }
        require(hasManifest) { "Unsupported or missing ATLAS backup manifest." }
        require(hasDatabase) { "Backup does not contain the ATLAS database." }
        return BackupValidation(valid = true, containsLibrary = true, formatVersion = 1)
    }

    fun restoreBackup(backup: Path) {
        validateBackup(backup)
        val parent = appDirectory.toAbsolutePath().parent
        Files.createDirectories(parent)
        val staging = Files.createTempDirectory(parent, ".atlas-restore-")
        val stagedLibrary = staging.resolve(libraryName)
        Files.createDirectories(stagedLibrary)
        try {
            ZipInputStream(BufferedInputStream(Files.newInputStream(backup))).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name != "atlas-backup-version.txt") {
                        val target = staging.resolve(entry.name).normalize()
                        require(target.startsWith(staging)) { "Unsafe backup path." }
                        Files.createDirectories(target.parent)
                        Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING)
                    }
                    zip.closeEntry()
                }
            }
            val stagedDatabase = staging.resolve(databaseName)
            require(Files.isRegularFile(stagedDatabase)) { "Backup database is missing." }
            Files.createDirectories(appDirectory)
            val liveDatabase = appDirectory.resolve(databaseName)
            val liveLibrary = appDirectory.resolve(libraryName)
            val rollback = staging.resolve("rollback")
            Files.createDirectories(rollback)
            var databaseBackedUp = false
            var libraryBackedUp = false
            var databaseInstalled = false
            var libraryInstalled = false
            try {
                if (Files.exists(liveDatabase)) {
                    Files.move(liveDatabase, rollback.resolve(databaseName), StandardCopyOption.REPLACE_EXISTING)
                    databaseBackedUp = true
                }
                if (Files.exists(liveLibrary)) {
                    Files.move(liveLibrary, rollback.resolve(libraryName), StandardCopyOption.REPLACE_EXISTING)
                    libraryBackedUp = true
                }
                Files.move(stagedDatabase, liveDatabase, StandardCopyOption.REPLACE_EXISTING)
                databaseInstalled = true
                if (Files.exists(stagedLibrary)) {
                    Files.move(stagedLibrary, liveLibrary, StandardCopyOption.REPLACE_EXISTING)
                    libraryInstalled = true
                }
            } catch (error: Exception) {
                if (libraryInstalled) liveLibrary.toFile().deleteRecursively()
                if (databaseInstalled) Files.deleteIfExists(liveDatabase)
                if (libraryBackedUp && Files.exists(rollback.resolve(libraryName))) {
                    Files.move(rollback.resolve(libraryName), liveLibrary, StandardCopyOption.REPLACE_EXISTING)
                }
                if (databaseBackedUp && Files.exists(rollback.resolve(databaseName))) {
                    Files.move(rollback.resolve(databaseName), liveDatabase, StandardCopyOption.REPLACE_EXISTING)
                }
                throw error
            }
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    private fun addFile(zip: ZipOutputStream, file: Path, entryName: String) {
        zip.putNextEntry(ZipEntry(entryName))
        Files.newInputStream(file).use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun safeEntryPath(entry: String): String {
        require(entry.isNotBlank() && !entry.startsWith("/") && !entry.contains('\\')) { "Unsafe backup entry." }
        val normalized = Path.of(entry).normalize()
        require(!normalized.isAbsolute && normalized.none { it.toString() == ".." }) { "Unsafe backup entry." }
        return normalized.toString().replace('\\', '/')
    }

    data class BackupValidation(val valid: Boolean, val containsLibrary: Boolean, val formatVersion: Int)
}
