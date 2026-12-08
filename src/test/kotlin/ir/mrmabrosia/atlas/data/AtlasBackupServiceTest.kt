package ir.mrmabrosia.atlas.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AtlasBackupServiceTest {
    @Test
    fun `backup validates and restores catalogue and imported files`() {
        val root = Files.createTempDirectory("atlas-backup-test")
        try {
            val app = root.resolve(".atlas")
            Files.createDirectories(app.resolve("library"))
            Files.writeString(app.resolve("atlas.db"), "database")
            Files.writeString(app.resolve("library/book.txt"), "book")
            val backup = root.resolve("atlas-backup.zip")
            val service = AtlasBackupService(app)

            service.createBackup(backup)
            assertTrue(service.validateBackup(backup).valid)
            Files.writeString(app.resolve("atlas.db"), "changed")
            Files.writeString(app.resolve("library/book.txt"), "changed")

            service.restoreBackup(backup)
            assertEquals("database", Files.readString(app.resolve("atlas.db")))
            assertEquals("book", Files.readString(app.resolve("library/book.txt")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
