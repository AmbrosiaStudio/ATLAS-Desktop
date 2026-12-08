package ir.mrmabrosia.atlas.reader

/**
 * Portable reader location model shared by desktop export/import formats.
 * Locations are format-specific opaque strings; progress is normalized to 0.0..1.0.
 */
data class ReaderProgress(
    val bookId: String,
    val location: String,
    val progress: Double,
    val updatedAt: Long
) {
    init {
        require(bookId.isNotBlank())
        require(progress in 0.0..1.0)
    }
}
