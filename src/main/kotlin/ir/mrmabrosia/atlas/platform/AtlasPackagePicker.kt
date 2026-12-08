package ir.mrmabrosia.atlas.platform

import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

object AtlasPackagePicker {
    fun chooseExportDestination(): Path? {
        val chooser = JFileChooser().apply {
            dialogTitle = "Export ATLAS library package"
            dialogType = JFileChooser.SAVE_DIALOG
            isAcceptAllFileFilterUsed = false
            fileFilter = FileNameExtensionFilter("ATLAS library package (*.atlaspack)", "atlaspack")
            selectedFile = java.io.File("ATLAS-Library.atlaspack")
        }
        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return null
        val selected = chooser.selectedFile.toPath()
        return if (selected.fileName.toString().endsWith(".atlaspack", true)) selected
            else selected.resolveSibling(selected.fileName.toString() + ".atlaspack")
    }

    fun choosePackageToImport(): Path? {
        val chooser = JFileChooser().apply {
            dialogTitle = "Import ATLAS library package"
            dialogType = JFileChooser.OPEN_DIALOG
            isAcceptAllFileFilterUsed = false
            fileFilter = FileNameExtensionFilter("ATLAS library package (*.atlaspack)", "atlaspack")
        }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
        return chooser.selectedFile.toPath()
    }
}
