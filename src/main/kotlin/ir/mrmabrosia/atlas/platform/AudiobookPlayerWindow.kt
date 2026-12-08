package ir.mrmabrosia.atlas.platform

import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
import java.awt.BorderLayout
import java.awt.Dimension
import java.io.File
import java.nio.file.Path
import java.security.MessageDigest
import java.util.prefs.Preferences
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JSlider
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.Timer
import javax.swing.event.ChangeListener

/** Offline audiobook playback with seek, speed selection, and per-file resume position. */
object AudiobookPlayerWindow {
    private val javaFxStarted = AtomicBoolean(false)
    private val preferences = Preferences.userRoot().node("ir/mrmabrosia/atlas/audiobooks")

    fun open(path: Path, title: String) {
        SwingUtilities.invokeLater {
            val key = preferenceKey(path)
            val resumeAt = preferences.getLong(key, 0L).coerceAtLeast(0L)
            val frame = JFrame("ATLAS Audiobook — $title")
            val status = JLabel("Preparing audio…", SwingConstants.CENTER)
            val time = JLabel("00:00 / --:--", SwingConstants.CENTER)
            val playPause = JButton("▶ Play")
            val stop = JButton("■ Stop")
            val seek = JSlider(0, 1000, 0)
            val speeds = JComboBox(arrayOf("0.75×", "1.0×", "1.25×", "1.5×", "1.75×", "2.0×"))
            speeds.selectedItem = "1.0×"
            playPause.isEnabled = false
            stop.isEnabled = false
            seek.isEnabled = false
            speeds.isEnabled = false

            var player: MediaPlayer? = null
            var durationMs = 0.0
            var dragging = false
            var closed = false
            val timer = Timer(400) {
                val active = player ?: return@Timer
                Platform.runLater {
                    if (closed) return@runLater
                    val position = active.currentTime.toMillis().coerceAtLeast(0.0)
                    val duration = active.totalDuration.toMillis()
                    SwingUtilities.invokeLater {
                        if (closed) return@invokeLater
                        if (!dragging && duration.isFinite() && duration > 0) {
                            seek.value = ((position / duration) * 1000).toInt().coerceIn(0, 1000)
                        }
                        time.text = "${formatTime(position)} / ${formatTime(duration)}"
                    }
                }
            }

            fun savePosition() {
                val active = player ?: return
                Platform.runLater {
                    val position = active.currentTime.toMillis().coerceAtLeast(0.0).toLong()
                    preferences.putLong(key, position)
                }
            }

            playPause.addActionListener {
                val active = player ?: return@addActionListener
                Platform.runLater {
                    if (active.status == MediaPlayer.Status.PLAYING) {
                        active.pause()
                        SwingUtilities.invokeLater { playPause.text = "▶ Play"; status.text = "Paused" }
                    } else {
                        active.play()
                        SwingUtilities.invokeLater { playPause.text = "Ⅱ Pause"; status.text = "Playing locally" }
                    }
                }
            }
            stop.addActionListener {
                val active = player ?: return@addActionListener
                Platform.runLater {
                    active.pause()
                    active.seek(Duration.ZERO)
                    preferences.putLong(key, 0L)
                    SwingUtilities.invokeLater {
                        playPause.text = "▶ Play"
                        status.text = "Stopped"
                        seek.value = 0
                    }
                }
            }
            seek.addChangeListener(ChangeListener {
                dragging = seek.valueIsAdjusting
                if (!seek.valueIsAdjusting && durationMs > 0) {
                    val target = durationMs * seek.value / 1000.0
                    player?.let { active -> Platform.runLater { active.seek(Duration.millis(target)) } }
                }
            })
            speeds.addActionListener {
                val rate = (speeds.selectedItem as? String)?.removeSuffix("×")?.toDoubleOrNull() ?: 1.0
                player?.let { active -> Platform.runLater { active.rate = rate } }
            }

            val controls = JPanel()
            controls.add(playPause)
            controls.add(stop)
            controls.add(JLabel("Speed"))
            controls.add(speeds)
            val center = JPanel(BorderLayout(8, 8))
            center.add(status, BorderLayout.NORTH)
            center.add(seek, BorderLayout.CENTER)
            center.add(time, BorderLayout.SOUTH)
            frame.layout = BorderLayout(12, 12)
            frame.add(JLabel(title, SwingConstants.CENTER), BorderLayout.NORTH)
            frame.add(center, BorderLayout.CENTER)
            frame.add(controls, BorderLayout.SOUTH)
            frame.preferredSize = Dimension(620, 210)
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.addWindowListener(object : java.awt.event.WindowAdapter() {
                override fun windowClosed(e: java.awt.event.WindowEvent?) {
                    closed = true
                    timer.stop()
                    savePosition()
                    player?.let { active -> Platform.runLater { active.dispose() } }
                }
            })
            frame.pack()
            frame.setLocationRelativeTo(null)
            frame.isVisible = true

            val initialize = {
                try {
                    val media = Media(File(path.toUri()).toURI().toString())
                    val created = MediaPlayer(media)
                    player = created
                    created.setOnReady {
                        durationMs = created.totalDuration.toMillis().takeIf { it.isFinite() } ?: 0.0
                        if (resumeAt > 0 && durationMs > 0) created.seek(Duration.millis(resumeAt.coerceAtMost(durationMs)))
                        SwingUtilities.invokeLater {
                            if (closed) return@invokeLater
                            status.text = if (resumeAt > 0) "Ready — previous position restored" else "Ready to play"
                            playPause.isEnabled = true
                            stop.isEnabled = true
                            seek.isEnabled = durationMs > 0
                            speeds.isEnabled = true
                            time.text = "${formatTime(resumeAt.toDouble())} / ${formatTime(durationMs)}"
                            timer.start()
                        }
                    }
                    created.setOnEndOfMedia {
                        preferences.putLong(key, 0L)
                        SwingUtilities.invokeLater {
                            playPause.text = "▶ Play"
                            status.text = "Playback finished"
                            seek.value = 1000
                        }
                    }
                    created.setOnError {
                        SwingUtilities.invokeLater {
                            status.text = "Playback error: ${created.error?.message ?: "Unsupported audio"}"
                            playPause.isEnabled = false
                            stop.isEnabled = false
                        }
                    }
                } catch (error: Exception) {
                    SwingUtilities.invokeLater {
                        status.text = "Playback error: ${error.message ?: "Unsupported audio"}"
                    }
                }
            }
            if (javaFxStarted.compareAndSet(false, true)) {
                try {
                    Platform.startup(initialize)
                } catch (_: IllegalStateException) {
                    Platform.runLater(initialize)
                }
            } else {
                Platform.runLater(initialize)
            }
        }
    }

    private fun preferenceKey(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(path.toAbsolutePath().normalize().toString().toByteArray())
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    private fun formatTime(milliseconds: Double): String {
        if (!milliseconds.isFinite() || milliseconds < 0) return "--:--"
        val totalSeconds = (milliseconds / 1000).toLong()
        return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }
}
