package ir.mrmabrosia.atlas.reader

import org.w3c.dom.Element
import java.nio.file.Path
import java.util.zip.ZipFile
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Extracts readable XHTML text from EPUB 2/3 archives without extracting archive entries.
 * This is the first offline reader adapter; layout, pagination, images and TOC navigation
 * are intentionally left to the next reader iteration.
 */
class EpubTextReader {
    fun read(path: Path): String = ZipFile(path.toFile()).use { zip ->
        val containerEntry = zip.getEntry("META-INF/container.xml")
            ?: error("This EPUB is missing its container metadata.")
        val container = zip.getInputStream(containerEntry).use(::parseXml)
        val rootfile = container.getElementsByTagNameNS("*", "rootfile").item(0) as? Element
            ?: error("This EPUB does not declare a package document.")
        val packagePath = rootfile.getAttribute("full-path").takeIf(String::isNotBlank)
            ?: error("This EPUB package path is empty.")
        val packageEntry = zip.getEntry(packagePath) ?: error("The EPUB package document is missing.")
        val packageDocument = zip.getInputStream(packageEntry).use(::parseXml)
        val base = packagePath.substringBeforeLast('/', "")
        val manifest = packageDocument.getElementsByTagNameNS("*", "item")
        val hrefById = buildMap {
            for (index in 0 until manifest.length) {
                val item = manifest.item(index) as? Element ?: continue
                put(item.getAttribute("id"), item.getAttribute("href"))
            }
        }
        val spine = packageDocument.getElementsByTagNameNS("*", "itemref")
        val chapters = buildList {
            for (index in 0 until spine.length) {
                val item = spine.item(index) as? Element ?: continue
                val href = hrefById[item.getAttribute("idref")] ?: continue
                val entryPath = normalizeArchivePath(if (base.isBlank()) href else "$base/$href")
                val entry = zip.getEntry(entryPath) ?: continue
                val chapter = zip.getInputStream(entry).use(::parseXml)
                val body = chapter.getElementsByTagNameNS("*", "body").item(0)
                val text = body?.textContent?.replace(Regex("[\\t\\r ]+"), " ")
                    ?.replace(Regex("\\n{3,}"), "\\n\\n")?.trim().orEmpty()
                if (text.isNotBlank()) add(text)
            }
        }
        chapters.joinToString("\n\n")
            .ifBlank { error("No readable chapter text was found in this EPUB.") }
    }

    private fun normalizeArchivePath(path: String): String {
        val segments = mutableListOf<String>()
        path.replace('\\', '/').split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                else -> segments += segment
            }
        }
        return segments.joinToString("/")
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
