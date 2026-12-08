package ir.mrmabrosia.atlas.reader

import org.w3c.dom.Element
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.zip.ZipFile
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class EpubChapter(val title: String, val href: String, val text: String)

/** Offline EPUB 2/3 text extraction with publication-order chapters and parsed TOC labels. */
class EpubTextReader {
    private data class ManifestItem(val href: String, val properties: String, val mediaType: String)

    fun read(path: Path): String = readChapters(path).joinToString("\n\n") { chapter ->
        listOf(chapter.title, chapter.text).filter(String::isNotBlank).joinToString("\n")
    }

    fun readChapters(path: Path): List<EpubChapter> = ZipFile(path.toFile()).use { zip ->
        val containerEntry = zip.getEntry("META-INF/container.xml")
            ?: error("This EPUB is missing its container metadata.")
        val container = zip.getInputStream(containerEntry).use(::parseXml)
        val rootfile = container.getElementsByTagNameNS("*", "rootfile").item(0) as? Element
            ?: error("This EPUB does not declare a package document.")
        val packagePath = safeArchivePath(rootfile.getAttribute("full-path"))
        val packageEntry = zip.getEntry(packagePath) ?: error("The EPUB package document is missing.")
        val packageDocument = zip.getInputStream(packageEntry).use(::parseXml)
        val base = packagePath.substringBeforeLast('/', "")
        val manifestNodes = packageDocument.getElementsByTagNameNS("*", "item")
        val manifest = buildMap<String, ManifestItem> {
            for (index in 0 until manifestNodes.length) {
                val item = manifestNodes.item(index) as? Element ?: continue
                put(item.getAttribute("id"), ManifestItem(
                    item.getAttribute("href"),
                    item.getAttribute("properties"),
                    item.getAttribute("media-type")
                ))
            }
        }
        val labels = readNavigation(zip, base, manifest, packageDocument)
        val spine = packageDocument.getElementsByTagNameNS("*", "itemref")
        buildList {
            for (index in 0 until spine.length) {
                val item = spine.item(index) as? Element ?: continue
                val resource = manifest[item.getAttribute("idref")] ?: continue
                if (resource.mediaType.isNotBlank() &&
                    resource.mediaType !in setOf("application/xhtml+xml", "text/html")) continue
                val href = resource.href.substringBefore('#').substringBefore('?')
                val entryPath = safeArchivePath(joinPath(base, href))
                val entry = zip.getEntry(entryPath) ?: continue
                val document = zip.getInputStream(entry).use(::parseXml)
                val body = document.getElementsByTagNameNS("*", "body").item(0)
                val text = body?.textContent
                    ?.replace(Regex("[\\t\\r ]+"), " ")
                    ?.replace(Regex("\\n{3,}"), "\\n\\n")
                    ?.trim().orEmpty()
                if (text.isNotBlank()) {
                    add(EpubChapter(
                        labels[entryPath] ?: text.lineSequence().first().take(80).ifBlank { "Chapter ${size + 1}" },
                        entryPath,
                        text
                    ))
                }
            }
        }.also { require(it.isNotEmpty()) { "No readable chapter text was found in this EPUB." } }
    }

    private fun readNavigation(
        zip: ZipFile,
        base: String,
        manifest: Map<String, ManifestItem>,
        packageDocument: org.w3c.dom.Document
    ): Map<String, String> {
        val labels = linkedMapOf<String, String>()
        manifest.values.firstOrNull { "nav" in it.properties.split(Regex("\\s+")) }?.let { nav ->
            val navPath = safeArchivePath(joinPath(base, nav.href))
            zip.getEntry(navPath)?.let { entry ->
                zip.getInputStream(entry).use(::parseXml).getElementsByTagNameNS("*", "a").let { anchors ->
                    for (index in 0 until anchors.length) {
                        val anchor = anchors.item(index) as? Element ?: continue
                        val target = anchor.getAttribute("href").substringBefore('#').substringBefore('?')
                        val label = anchor.textContent.trim()
                        if (target.isNotBlank() && label.isNotBlank()) {
                            val resolved = safeArchivePath(joinPath(navPath.substringBeforeLast('/', ""), target))
                            labels.putIfAbsent(resolved, label)
                        }
                    }
                }
            }
        }

        val spine = packageDocument.getElementsByTagNameNS("*", "spine").item(0) as? Element
        val tocId = spine?.getAttribute("toc").orEmpty()
        manifest[tocId]?.let { ncx ->
            val ncxPath = safeArchivePath(joinPath(base, ncx.href))
            zip.getEntry(ncxPath)?.let { entry ->
                zip.getInputStream(entry).use(::parseXml).getElementsByTagNameNS("*", "navPoint").let { points ->
                    for (index in 0 until points.length) {
                        val point = points.item(index) as? Element ?: continue
                        val label = point.getElementsByTagNameNS("*", "text").item(0)?.textContent?.trim().orEmpty()
                        val source = (point.getElementsByTagNameNS("*", "content").item(0) as? Element)
                            ?.getAttribute("src").orEmpty().substringBefore('#')
                        if (label.isNotBlank() && source.isNotBlank()) {
                            val resolved = safeArchivePath(joinPath(ncxPath.substringBeforeLast('/', ""), source))
                            labels.putIfAbsent(resolved, label)
                        }
                    }
                }
            }
        }
        return labels
    }

    private fun joinPath(base: String, child: String): String =
        if (base.isBlank()) child else "$base/$child"

    private fun safeArchivePath(value: String): String {
        val decoded = URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8)
            .replace('\\', '/')
        require(!decoded.startsWith("/") && !Regex("^[A-Za-z]:").containsMatchIn(decoded)) {
            "The EPUB contains an unsafe archive path."
        }
        val segments = mutableListOf<String>()
        decoded.split('/').forEach { segment ->
            when (segment) {
                "", "." -> Unit
                ".." -> {
                    require(segments.isNotEmpty()) { "The EPUB contains a path outside its archive." }
                    segments.removeAt(segments.lastIndex)
                }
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
