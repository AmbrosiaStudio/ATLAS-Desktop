package ir.mrmabrosia.atlas.reader

import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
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

    @Test
    fun `reads EPUB3 navigation labels and chapter hrefs`() {
        val file = Files.createTempFile("atlas-nav-reader", ".epub")
        try {
            ZipOutputStream(Files.newOutputStream(file)).use { zip ->
                zip.entry("META-INF/container.xml", """<?xml version="1.0"?><container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OPS/package.opf"/></rootfiles></container>""")
                zip.entry("OPS/package.opf", """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf"><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="one" href="one.xhtml" media-type="application/xhtml+xml"/><item id="two" href="two.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="one"/><itemref idref="two"/></spine></package>""")
                zip.entry("OPS/nav.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol><li><a href="one.xhtml">Opening chapter</a></li><li><a href="two.xhtml">The next chapter</a></li></ol></nav></body></html>""")
                zip.entry("OPS/one.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><body><p>First text.</p></body></html>""")
                zip.entry("OPS/two.xhtml", """<html xmlns="http://www.w3.org/1999/xhtml"><body><p>Second text.</p></body></html>""")
            }
            val chapters = EpubTextReader().readChapters(file)
            assertEquals(listOf("Opening chapter", "The next chapter"), chapters.map { it.title })
            assertEquals(listOf("OPS/one.xhtml", "OPS/two.xhtml"), chapters.map { it.href })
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
