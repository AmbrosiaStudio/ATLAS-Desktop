package ir.mrmabrosia.atlas.platform

import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Image
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.file.Path
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import javax.swing.ImageIcon
import javax.swing.JButton
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSlider
import javax.swing.SwingConstants
import javax.swing.SwingUtilities

/** Offline CBZ reader with page navigation, fit-to-window, and user-controlled zoom. */
object CbzReaderWindow {
    fun open(path: Path, title: String) {
        SwingUtilities.invokeLater {
            val archive = runCatching { ZipFile(path.toFile()) }.getOrElse { return@invokeLater }
            val entries = archive.entries().asSequence()
                .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp") }
                .sortedBy { naturalKey(it.name) }
                .toList()
            if (entries.isEmpty()) {
                archive.close()
                return@invokeLater
            }

            var index = 0
            var zoom = 1.0
            var fitToWindow = true
            var sourceImage: java.awt.image.BufferedImage? = null
            val frame = JFrame("ATLAS Reader — $title")
            val image = JLabel("", SwingConstants.CENTER)
            val counter = JLabel("", SwingConstants.CENTER)
            val previous = JButton("← Previous")
            val next = JButton("Next →")
            val zoomOut = JButton("−")
            val zoomIn = JButton("+")
            val fit = JButton("Fit")
            val zoomLabel = JLabel("Fit to window")
            val pageSlider = JSlider(1, entries.size, 1)
            val scroll = JScrollPane(image)

            fun render() {
                val entry = entries[index]
                sourceImage = runCatching {
                    archive.getInputStream(entry).use { ImageIO.read(it) }
                }.getOrNull()
                val bitmap = sourceImage
                if (bitmap == null) {
                    image.icon = null
                    image.text = "This image could not be decoded."
                } else {
                    val viewport = scroll.viewport.extentSize
                    val fitScale = if (viewport.width > 0 && viewport.height > 0) {
                        minOf(1.0, viewport.width.toDouble() / bitmap.width, viewport.height.toDouble() / bitmap.height)
                    } else 1.0
                    val scale = if (fitToWindow) fitScale else zoom
                    val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
                    val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
                    image.text = null
                    image.icon = ImageIcon(bitmap.getScaledInstance(width, height, Image.SCALE_SMOOTH))
                    zoomLabel.text = if (fitToWindow) "Fit to window" else "${(zoom * 100).toInt()}%"
                }
                counter.text = "${index + 1} / ${entries.size}   ·   ${entry.name.substringAfterLast('/')}"
                previous.isEnabled = index > 0
                next.isEnabled = index < entries.lastIndex
                pageSlider.value = index + 1
            }

            fun changeZoom(factor: Double) {
                val current = sourceImage ?: return
                fitToWindow = false
                zoom = (zoom * factor).coerceIn(0.2, 5.0)
                val width = (current.width * zoom).toInt().coerceAtLeast(1)
                val height = (current.height * zoom).toInt().coerceAtLeast(1)
                image.icon = ImageIcon(current.getScaledInstance(width, height, Image.SCALE_SMOOTH))
                zoomLabel.text = "${(zoom * 100).toInt()}%"
            }

            previous.addActionListener { if (index > 0) { index--; render() } }
            next.addActionListener { if (index < entries.lastIndex) { index++; render() } }
            zoomOut.addActionListener { changeZoom(0.8) }
            zoomIn.addActionListener { changeZoom(1.25) }
            fit.addActionListener { fitToWindow = true; render() }
            pageSlider.addChangeListener {
                if (!pageSlider.valueIsAdjusting) {
                    index = pageSlider.value - 1
                    render()
                }
            }

            val controls = JPanel()
            controls.add(previous)
            controls.add(next)
            controls.add(pageSlider)
            controls.add(counter)
            controls.add(zoomOut)
            controls.add(zoomIn)
            controls.add(fit)
            controls.add(zoomLabel)
            frame.layout = BorderLayout()
            frame.add(scroll, BorderLayout.CENTER)
            frame.add(controls, BorderLayout.SOUTH)
            frame.minimumSize = Dimension(720, 520)
            frame.preferredSize = Dimension(1180, 850)
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.addWindowListener(object : WindowAdapter() {
                override fun windowClosed(e: WindowEvent?) { archive.close() }
            })
            frame.addKeyListener(object : KeyAdapter() {
                override fun keyPressed(e: KeyEvent) {
                    when (e.keyCode) {
                        KeyEvent.VK_LEFT -> if (index > 0) { index--; render() }
                        KeyEvent.VK_RIGHT -> if (index < entries.lastIndex) { index++; render() }
                        KeyEvent.VK_PLUS, KeyEvent.VK_EQUALS -> changeZoom(1.25)
                        KeyEvent.VK_MINUS -> changeZoom(0.8)
                    }
                }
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
