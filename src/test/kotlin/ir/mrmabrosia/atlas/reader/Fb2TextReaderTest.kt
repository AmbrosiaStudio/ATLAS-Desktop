package ir.mrmabrosia.atlas.reader

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Fb2TextReaderTest {
    @Test
    fun `extracts text from FB2 bodies`() {
        val file = Files.createTempFile("atlas-reader", ".fb2")
        try {
            Files.writeString(
                file,
                """<?xml version="1.0"?><FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0"><body><section><title><p>Chapter one</p></title><p>Hello from FB2.</p></section></body></FictionBook>"""
            )
            assertEquals("Chapter oneHello from FB2.", Fb2TextReader().read(file))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun `rejects files containing a doctype`() {
        val file = Files.createTempFile("atlas-reader", ".fb2")
        try {
            Files.writeString(file, """<!DOCTYPE x [<!ENTITY leak SYSTEM "file:///etc/passwd">]><FictionBook><body>&leak;</body></FictionBook>""")
            assertFailsWith<Exception> { Fb2TextReader().read(file) }
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
