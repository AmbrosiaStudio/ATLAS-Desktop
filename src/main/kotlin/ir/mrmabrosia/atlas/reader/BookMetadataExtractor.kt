package ir.mrmabrosia.atlas.reader

import org.w3c.dom.Element
import java.nio.file.Path
import java.nio.file.Files
import java.util.zip.ZipFile
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class BookMetadata(val title: String, val author: String)

class BookMetadataExtractor {
    fun extract(path: Path): BookMetadata {
        val fallback = path.fileName.toString().substringBeforeLast('.').ifBlank { path.fileName.toString() }
        return runCatching {
            when (path.fileName.toString().substringAfterLast('.', "").lowercase()) {
                "epub" -> epub(path, fallback)
                "fb2" -> fb2(path, fallback)
                else -> BookMetadata(fallback, "Unknown author")
            }
        }.getOrDefault(BookMetadata(fallback, "Unknown author"))
    }

    private fun epub(path: Path, fallback: String): BookMetadata = ZipFile(path.toFile()).use { zip ->
        val container = zip.getEntry("META-INF/container.xml") ?: return@use BookMetadata(fallback, "Unknown author")
        val containerDoc = zip.getInputStream(container).use(::parseXml)
        val root = containerDoc.getElementsByTagNameNS("*", "rootfile").item(0) as? Element
            ?: return@use BookMetadata(fallback, "Unknown author")
        val packageEntry = zip.getEntry(root.getAttribute("full-path"))
            ?: return@use BookMetadata(fallback, "Unknown author")
        val doc = zip.getInputStream(packageEntry).use(::parseXml)
        val title = doc.getElementsByTagNameNS("*", "title").item(0)?.textContent?.trim().orEmpty()
        val creator = doc.getElementsByTagNameNS("*", "creator").item(0)?.textContent?.trim().orEmpty()
        BookMetadata(title.ifBlank { fallback }, creator.ifBlank { "Unknown author" })
    }

    private fun fb2(path: Path, fallback: String): BookMetadata = Files.newInputStream(path).use { input ->
        val doc = parseXml(input)
        val title = doc.getElementsByTagNameNS("*", "book-title").item(0)?.textContent?.trim().orEmpty()
        val first = doc.getElementsByTagNameNS("*", "first-name").item(0)?.textContent?.trim().orEmpty()
        val middle = doc.getElementsByTagNameNS("*", "middle-name").item(0)?.textContent?.trim().orEmpty()
        val last = doc.getElementsByTagNameNS("*", "last-name").item(0)?.textContent?.trim().orEmpty()
        val author = listOf(first, middle, last).filter(String::isNotBlank).joinToString(" ")
        BookMetadata(title.ifBlank { fallback }, author.ifBlank { "Unknown author" })
    }

    private fun parseXml(input: java.io.InputStream) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }.newDocumentBuilder().parse(input)
}
