package ir.mrmabrosia.atlas.platform

import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Image
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.Closeable
import java.nio.file.Path
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import javax.swing.JButton
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.ImageIcon

/** Lightweight, offline CBZ viewer. Only the current page is decoded into memory. */
object CbzReaderWindow {
    fun open(path: Path, title: String) {
        SwingUtilities.invokeLater {
            val archive = runCatching { ZipFile(path.toFile()) }.getOrElse { return@invokeLater }
            val entries = archive.entries().asSequence()
                .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") }
                .sortedBy { naturalKey(it.name) }
                .toList()
            if (entries.isEmpty()) {
                archive.close()
                return@invokeLater
            }
            var index = 0
            val frame = JFrame("ATLAS Reader — $title")
            val image = JLabel("", SwingConstants.CENTER)
            val counter = JLabel("", SwingConstants.CENTER)
            val previous = JButton("← Previous")
            val next = JButton("Next →")
            fun render() {
                val entry = entries[index]
                val bitmap = archive.getInputStream(entry).use(ImageIO::read)
                if (bitmap == null) {
                    image.icon = null
                    image.text = "This image could not be decoded."
                } else {
                    val maxWidth = 1100
                    val maxHeight = 760
                    val scale = minOf(1.0, maxWidth.toDouble() / bitmap.width, maxHeight.toDouble() / bitmap.height)
                    val scaled = bitmap.getScaledInstance((bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), Image.SCALE_SMOOTH)
                    image.text = null
                    image.icon = ImageIcon(scaled)
                }
                counter.text = "${index + 1} / ${entries.size}   ·   ${entry.name.substringAfterLast('/')}"
                previous.isEnabled = index > 0
                next.isEnabled = index < entries.lastIndex
            }
            previous.addActionListener { if (index > 0) { index--; render() } }
            next.addActionListener { if (index < entries.lastIndex) { index++; render() } }
            val controls = JPanel()
            controls.add(previous)
            controls.add(counter)
            controls.add(next)
            frame.layout = BorderLayout()
            frame.add(image, BorderLayout.CENTER)
            frame.add(controls, BorderLayout.SOUTH)
            frame.preferredSize = Dimension(1180, 850)
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.addWindowListener(object : WindowAdapter() {
                override fun windowClosed(e: WindowEvent?) { archive.close() }
            })
            render()
            frame.pack()
            frame.setLocationRelativeTo(null)
            frame.isVisible = true
        }
    }

    private fun naturalKey(value: String): String = value.lowercase().replace(Regex("\\d+")) {
        it.value.padStart(12, '0')
    }
}
