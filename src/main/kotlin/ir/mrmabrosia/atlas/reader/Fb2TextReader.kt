package ir.mrmabrosia.atlas.reader

import org.w3c.dom.Element
import java.nio.file.Files
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Secure, offline FB2 body text extraction without writing archive or XML content to disk. */
class Fb2TextReader {
    fun read(path: Path): String {
        require(Files.isRegularFile(path)) { "The FB2 file is missing." }
        require(Files.size(path) <= 100L * 1024 * 1024) { "This FB2 file is too large for the built-in reader." }

        val document = Files.newInputStream(path).use { input ->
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

        val bodies = document.getElementsByTagNameNS("*", "body")
        val text = buildList {
            for (index in 0 until bodies.length) {
                val body = bodies.item(index) as? Element ?: continue
                val value = body.textContent
                    .replace(Regex("[\\t\\r ]+"), " ")
                    .replace(Regex("\\n{3,}"), "\\n\\n")
                    .trim()
                if (value.isNotBlank()) add(value)
            }
        }.joinToString("\\n\\n").take(1_500_000)

        return text.ifBlank { error("No readable body text was found in this FB2.") }
    }
}
