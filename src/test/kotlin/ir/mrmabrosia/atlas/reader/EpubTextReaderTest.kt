package ir.mrmabrosia.atlas.reader

import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertTrue

class EpubTextReaderTest {
    @Test
    fun `reads spine chapters in publication order`() {
        val file = Files.createTempFile("atlas-reader", ".epub")
        try {
            ZipOutputStream(Files.newOutputStream(file)).use { zip ->
                zip.entry("META-INF/container.xml", """<?xml version="1.0"?><container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>""")
                zip.entry("OEBPS/content.opf", """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf"><manifest><item id="one" href="one.xhtml"/><item id="two" href="two.xhtml"/></manifest><spine><itemref idref="two"/><itemref idref="one"/></spine></package>""")
                zip.entry("OEBPS/one.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><body><p>First chapter.</p></body></html>""")
                zip.entry("OEBPS/two.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><body><p>Second chapter.</p></body></html>""")
            }
            val text = EpubTextReader().read(file)
            assertTrue(text.indexOf("Second chapter") < text.indexOf("First chapter"))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private fun ZipOutputStream.entry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray())
        closeEntry()
    }
}
