package ir.mrmabrosia.atlas.reader

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.nio.file.Files
import java.nio.file.Path

/**
 * Offline, text-first PDF reader adapter.
 *
 * The explicit limits prevent unexpectedly large PDFs from exhausting the desktop heap.
 * Scanned/image-only PDFs need OCR and are intentionally reported as unsupported text.
 */
class PdfTextReader(
    private val maxFileBytes: Long = 150L * 1024 * 1024,
    private val maxPages: Int = 5_000,
    private val maxCharacters: Int = 1_500_000,
) {
    fun read(path: Path): String {
        require(Files.isRegularFile(path)) { "The PDF file is missing." }
        require(Files.size(path) <= maxFileBytes) { "This PDF is too large for the built-in reader." }

        return Loader.loadPDF(path.toFile()).use { document ->
            require(document.numberOfPages in 1..maxPages) {
                "This PDF has too many pages for the built-in reader."
            }
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                startPage = 1
                endPage = document.numberOfPages
            }
            stripper.getText(document)
                .take(maxCharacters)
                .trim()
                .ifBlank { "No selectable text was found. This may be a scanned PDF; open it in a PDF application with OCR support." }
        }
    }
}
