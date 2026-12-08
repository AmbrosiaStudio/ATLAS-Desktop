package ir.mrmabrosia.atlas.platform

import javazoom.jl.player.Player
import java.awt.BorderLayout
import java.awt.Dimension
import java.io.BufferedInputStream
import java.io.FileInputStream
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JButton
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.SwingConstants
import javax.swing.SwingUtilities

/** Minimal offline MP3 audiobook player with explicit play/stop and no background service. */
object AudiobookPlayerWindow {
    fun open(path: Path, title: String) {
        SwingUtilities.invokeLater {
            val current = AtomicReference<Player?>(null)
            val status = JLabel("Ready to play", SwingConstants.CENTER)
            val play = JButton("▶ Play")
            val stop = JButton("■ Stop")
            stop.isEnabled = false
            val frame = JFrame("ATLAS Audiobook — $title")
            play.addActionListener {
                play.isEnabled = false
                stop.isEnabled = true
                status.text = "Playing locally"
                Thread({
                    try {
                        val player = Player(BufferedInputStream(FileInputStream(path.toFile())))
                        current.set(player)
                        player.play()
                        SwingUtilities.invokeLater {
                            if (current.get() === player) {
                                current.set(null)
                                play.isEnabled = true
                                stop.isEnabled = false
                                status.text = "Playback finished"
                            }
                        }
                    } catch (error: Exception) {
                        SwingUtilities.invokeLater {
                            play.isEnabled = true
                            stop.isEnabled = false
                            status.text = "Playback error: ${error.message ?: "unsupported audio"}"
                        }
                    }
                }, "atlas-audiobook-player").apply { isDaemon = true; start() }
            }
            stop.addActionListener {
                current.getAndSet(null)?.close()
                play.isEnabled = true
                stop.isEnabled = false
                status.text = "Stopped"
            }
            val controls = JPanel()
            controls.add(play)
            controls.add(stop)
            frame.layout = BorderLayout(12, 12)
            frame.add(JLabel(title, SwingConstants.CENTER), BorderLayout.NORTH)
            frame.add(status, BorderLayout.CENTER)
            frame.add(controls, BorderLayout.SOUTH)
            frame.preferredSize = Dimension(480, 180)
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.addWindowListener(object : java.awt.event.WindowAdapter() {
                override fun windowClosed(e: java.awt.event.WindowEvent?) { current.getAndSet(null)?.close() }
            })
            frame.pack()
            frame.setLocationRelativeTo(null)
            frame.isVisible = true
        }
    }
}
