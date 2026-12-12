package ir.mrmabrosia.atlas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.TextFieldValue
import ir.mrmabrosia.atlas.data.AtlasInterchangePackage
import ir.mrmabrosia.atlas.domain.Book
import ir.mrmabrosia.atlas.domain.BookRepository
import ir.mrmabrosia.atlas.domain.LibraryService
import ir.mrmabrosia.atlas.domain.WritingNote
import ir.mrmabrosia.atlas.platform.BookFilePicker
import ir.mrmabrosia.atlas.platform.AtlasPackagePicker
import ir.mrmabrosia.atlas.platform.CbzReaderWindow
import ir.mrmabrosia.atlas.platform.AudiobookPlayerWindow
import ir.mrmabrosia.atlas.reader.EpubTextReader
import ir.mrmabrosia.atlas.reader.Fb2TextReader
import ir.mrmabrosia.atlas.reader.PdfTextReader
import java.awt.Desktop
import java.nio.file.Files
import java.util.UUID

@Composable
fun AtlasApp(repository: BookRepository, library: LibraryService, packages: AtlasInterchangePackage) {
    var darkMode by remember { mutableStateOf(AtlasPreferences.isDarkMode())}
    var selectedSection by remember { mutableStateOf("Home") }
    var books by remember { mutableStateOf(emptyList<Book>()) }
    var search by remember { mutableStateOf("") }
    var readerText by remember { mutableStateOf<String?>(null) }
    var readerTitle by remember { mutableStateOf("Reader") }
    var readerBook by remember { mutableStateOf<Book?>(null) }
    var readerChapterTitles by remember { mutableStateOf(emptyList<String>()) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun refresh() { books = repository.search(search) }
    LaunchedEffect(Unit) { refresh() }
    LaunchedEffect(search) { refresh() }

    MaterialTheme(colorScheme = if (darkMode) AtlasDark else AtlasLight) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(
                Modifier.width(250.dp).fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("✧  ATLAS", style = MaterialTheme.typography.headlineSmall)
                Text("YOUR WORLD OF KNOWLEDGE", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(22.dp))
                listOf("Home", "Library", "Collections", "Reading", "Writing Studio").forEach { section ->
                    val active = selectedSection == section
                    Surface(
                        onClick = { selectedSection = section },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.background else Color.Transparent
                    ) {
                        Text(section, Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp))
                    }
                }
                TextButton(onClick = {
                    AtlasPackagePicker.chooseExportDestination()?.let { destination ->
                        runCatching { packages.export(destination) }
                            .onSuccess { notice = "Library package exported successfully." }
                            .onFailure { notice = "Export failed: ${it.message ?: "Unknown error"}" }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Export library package") }
                TextButton(onClick = {
                    AtlasPackagePicker.choosePackageToImport()?.let { source ->
                        runCatching { packages.import(source) }
                            .onSuccess { summary ->
                                refresh()
                                notice = "Imported ${summary.books} books, ${summary.notes} notes, ${summary.bookmarks} bookmarks and ${summary.highlights} highlights."
                            }
                            .onFailure { notice = "Import failed: ${it.message ?: "Unknown error"}" }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Import library package") }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { darkMode = !darkMode; AtlasPreferences.setDarkMode(darkMode) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Text(if (darkMode) "Switch to light mode" else "Switch to dark mode",
                        Modifier.fillMaxWidth().padding(12.dp))
                }
                Text("AMBROSIA STUDIO", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
            }

            Column(
                Modifier.fillMaxSize().padding(horizontal = 42.dp, vertical = 34.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                when (selectedSection) {
                    "Home" -> HomeScreen(books, onImport = { importBooks(library, ::refresh) { notice = it } },
                        onOpen = { readerBook = it; openBook(it, library, { text, title, chapters -> readerText = text; readerTitle = title; readerChapterTitles = chapters }, { notice = it }) })
                    "Library" -> LibraryScreen(books, search, { search = it },
                        onImport = { importBooks(library, ::refresh) { notice = it } },
                        onOpen = { readerBook = it; openBook(it, library, { text, title, chapters -> readerText = text; readerTitle = title; readerChapterTitles = chapters }, { notice = it }) })
                    "Collections" -> CollectionsScreen(books, repository)
                    "Reading" -> ReadingScreen(books, repository,
                        onOpen = { readerBook = it; openBook(it, library, { text, title, chapters -> readerText = text; readerTitle = title; readerChapterTitles = chapters }, { notice = it }) })
                    "Writing Studio" -> WritingStudioScreen(repository)
                }
            }
        }

        readerText?.let { content ->
            ReaderDialog(content, readerTitle, readerBook, repository, readerChapterTitles, onClose = { readerText = null })
        }
        notice?.let { message ->
            AlertDialog(
                onDismissRequest = { notice = null },
                confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } },
                title = { Text("ATLAS") },
                text = { Text(message) }
            )
        }
    }
}

private fun importBooks(library: LibraryService, refresh: () -> Unit, notify: (String) -> Unit) {
    val files = BookFilePicker.chooseFiles()
    if (files.isEmpty()) return
    val result = library.importFiles(files)
    refresh()
    notify(buildString {
        append("${result.imported} file(s) added to your library.")
        if (result.rejected.isNotEmpty()) append("\nSkipped: ${result.rejected.joinToString()}")
    })
}

private fun openBook(book: Book, library: LibraryService, showText: (String, String, List<String>) -> Unit, notify: (String) -> Unit) {
    try {
        val file = library.open(book)
        if (book.format in setOf("TXT", "MD", "MARKDOWN")) {
            showText(Files.readString(file), book.title, emptyList())
        } else if (book.format == "EPUB") {
            val chapters = EpubTextReader().readChapters(file)
            showText(chapters.joinToString("\n\n") { "${it.title}\n\n${it.text}" }, book.title, chapters.map { it.title })
        } else if (book.format == "FB2") {
            showText(Fb2TextReader().read(file), book.title, emptyList())
        } else if (book.format == "PDF") {
            showText(PdfTextReader().read(file), book.title, emptyList())
        } else if (book.format == "CBZ") {
            CbzReaderWindow.open(file, book.title)
        } else if (book.format in setOf("MP3", "M4A", "M4B")) {
            AudiobookPlayerWindow.open(file, book.title)
        } else if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(file.toFile())
        } else {
            notify("This format is not yet supported by the built-in reader. The original file remains safely stored in your ATLAS library.")
        }
    } catch (error: Exception) {
        notify("Couldn't open this item: ${error.message ?: "Unknown error"}")
    }
}


@Composable
private fun ReaderDialog(
    content: String,
    title: String,
    book: Book?,
    repository: BookRepository,
    chapterTitles: List<String>,
    onClose: () -> Unit
) {
    val pages = remember(content) {
        val pageSize = 3_200
        buildList {
            var start = 0
            while (start < content.length) {
                var end = (start + pageSize).coerceAtMost(content.length)
                if (end < content.length) {
                    val boundary = content.lastIndexOf(' ', end)
                    if (boundary > start + pageSize / 2) end = boundary
                }
                add(content.substring(start, end).trim())
                start = end
            }
        }.ifEmpty { listOf("") }
    }
    var page by remember(book?.id, content) {
        mutableStateOf(
            book?.let { repository.readingProgress(it.id)?.location?.removePrefix("page:")?.toIntOrNull()?.minus(1) }
                ?.coerceIn(0, pages.lastIndex) ?: 0
        )
    }
    val chapterPages = remember(chapterTitles, pages) { chapterTitles.map { title -> pages.indexOfFirst { it.contains(title) }.coerceAtLeast(0) } }
    var bookmarkLabel by remember { mutableStateOf("") }
    var selectedReaderText by remember(page, pages) { mutableStateOf(TextFieldValue(pages[page])) }
    var highlightNote by remember { mutableStateOf("") }
    var showContents by remember { mutableStateOf(false) }
    var bookmarks by remember(book?.id) { mutableStateOf(book?.let { repository.bookmarks(it.id) }.orEmpty()) }
    var highlights by remember(book?.id) { mutableStateOf(book?.let { repository.highlights(it.id) }.orEmpty()) }
    var readingTheme by remember(book?.id) { mutableStateOf(AtlasReadingTheme.fromKey(AtlasPreferences.readingTheme())) }
    var readerFontSize by remember(book?.id) { mutableStateOf(AtlasPreferences.readerFontSize()) }
    var showThemeMenu by remember { mutableStateOf(false) }
    val readerPalette = readingTheme.palette
    val location = "page:${page + 1}"
    fun persistProgress() {
        book?.let { repository.saveReadingProgress(ir.mrmabrosia.atlas.reader.ReaderProgress(
            it.id, location, (page + 1).toDouble() / pages.size, System.currentTimeMillis()
        )) }
    }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = readerPalette.surface,
        titleContentColor = readerPalette.text,
        textContentColor = readerPalette.secondary,
        confirmButton = { TextButton(onClick = { persistProgress(); onClose() }) { Text("Close") } },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title)
                Text("Page ${page + 1} of ${pages.size}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(Modifier.width(680.dp).height(590.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { showThemeMenu = true }) { Text(readingTheme.label) }
                        DropdownMenu(expanded = showThemeMenu, onDismissRequest = { showThemeMenu = false }) {
                            AtlasReadingTheme.entries.forEach { theme ->
                                DropdownMenuItem(
                                    text = { Text(theme.label) },
                                    onClick = {
                                        readingTheme = theme
                                        AtlasPreferences.setReadingTheme(theme.name)
                                        showThemeMenu = false
                                    }
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = { readerFontSize = (readerFontSize - 1).coerceAtLeast(14); AtlasPreferences.setReaderFontSize(readerFontSize) },
                        enabled = readerFontSize > 14
                    ) { Text("A−") }
                    TextButton(
                        onClick = { readerFontSize = (readerFontSize + 1).coerceAtMost(28); AtlasPreferences.setReaderFontSize(readerFontSize) },
                        enabled = readerFontSize < 28
                    ) { Text("A+") }
                    androidx.compose.foundation.layout.Box {
                        TextButton(onClick = { showContents = true }) { Text("Contents") }
                        DropdownMenu(expanded = showContents, onDismissRequest = { showContents = false }) {
                            if (chapterTitles.isNotEmpty()) {
                                chapterTitles.forEachIndexed { index, chapter ->
                                    DropdownMenuItem(text = { Text(chapter) }, onClick = {
                                        page = chapterPages[index].coerceIn(0, pages.lastIndex)
                                        showContents = false
                                        persistProgress()
                                    })
                                }
                            } else {
                                pages.forEachIndexed { index, _ ->
                                    DropdownMenuItem(text = { Text("Page ${index + 1}") }, onClick = {
                                        page = index; showContents = false; persistProgress()
                                    })
                                }
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { if (page > 0) page--; persistProgress() }, enabled = page > 0) { Text("Previous") }
                    TextButton(onClick = { if (page < pages.lastIndex) page++; persistProgress() }, enabled = page < pages.lastIndex) { Text("Next") }
                }
                Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = readerPalette.background)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp)) {
                        BasicTextField(
                            value = selectedReaderText,
                            onValueChange = { selectedReaderText = it },
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = readerPalette.text,
                                fontSize = readerFontSize.sp,
                                lineHeight = (readerFontSize * 1.65f).sp
                            )
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(bookmarkLabel, { bookmarkLabel = it }, Modifier.weight(1f),
                        singleLine = true, label = { Text("Bookmark label") })
                    Button(onClick = {
                        if (book != null) {
                            repository.saveBookmark(ir.mrmabrosia.atlas.domain.ReadingBookmark(
                                UUID.randomUUID().toString(), book!!.id, location, bookmarkLabel.ifBlank { "Page ${page + 1}" }, System.currentTimeMillis()
                            ))
                            bookmarks = repository.bookmarks(book.id)
                            bookmarkLabel = ""
                        }
                    }, enabled = book != null) { Text("Bookmark") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(highlightNote, { highlightNote = it },
                        Modifier.weight(1f), singleLine = true, label = { Text("Highlight note") })
                    val selectionStart = minOf(selectedReaderText.selection.start, selectedReaderText.selection.end)
                    val selectionEnd = maxOf(selectedReaderText.selection.start, selectedReaderText.selection.end)
                    Button(onClick = {
                        val selected = pages[page].substring(
                            selectionStart.coerceIn(0, pages[page].length),
                            selectionEnd.coerceIn(0, pages[page].length)
                        ).trim()
                        if (book != null && selected.isNotBlank()) {
                            repository.saveHighlight(ir.mrmabrosia.atlas.domain.ReadingHighlight(
                                UUID.randomUUID().toString(), book.id, location, selected, highlightNote, System.currentTimeMillis()
                            ))
                            highlights = repository.highlights(book.id)
                            highlightNote = ""
                        }
                    }, enabled = book != null && selectionEnd > selectionStart) { Text("Highlight selection") }
                }
                if (bookmarks.isNotEmpty() || highlights.isNotEmpty()) {
                    Column(Modifier.height(90.dp).verticalScroll(rememberScrollState())) {
                        bookmarks.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { page = item.location.removePrefix("page:").toIntOrNull()?.minus(1)?.coerceIn(0, pages.lastIndex) ?: page }) {
                                    Text("🔖 ${item.label} · ${item.location}")
                                }
                                TextButton(onClick = { repository.deleteBookmark(item.id); book?.let { bookmarks = repository.bookmarks(it.id) } }) { Text("Remove") }
                            }
                        }
                        highlights.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.selectedText.take(70), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = readerPalette.text)
                                TextButton(onClick = { repository.deleteHighlight(item.id); book?.let { highlights = repository.highlights(it.id) } }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun HomeScreen(books: List<Book>, onImport: () -> Unit, onOpen: (Book) -> Unit) {
    ScreenHeader("A little more room to think.", "Your library, notes, and ideas — together in one quiet space.", onImport)
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        StatCard("IN YOUR LIBRARY", books.size.toString(), Modifier.weight(1f))
        StatCard("FORMATS", books.map { it.format }.distinct().size.toString(), Modifier.weight(1f))
        StatCard("RECENTLY ADDED", books.take(5).size.toString(), Modifier.weight(1f))
    }
    Text("Recently added", style = MaterialTheme.typography.titleLarge)
    if (books.isEmpty()) EmptyLibrary(onImport)
    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(books.take(6), key = { it.id }) { BookRow(it, onOpen) }
    }
}

@Composable
private fun LibraryScreen(
    books: List<Book>, search: String, onSearch: (String) -> Unit,
    onImport: () -> Unit, onOpen: (Book) -> Unit
) {
    ScreenHeader("Your library", "A home for the things you want to read and keep.", onImport)
    OutlinedTextField(value = search, onValueChange = onSearch, modifier = Modifier.fillMaxWidth(),
        singleLine = true, label = { Text("Search title, author, or format") })
    if (books.isEmpty()) EmptyLibrary(onImport)
    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(books, key = { it.id }) { BookRow(it, onOpen) }
    }
}

@Composable
private fun CollectionsScreen(books: List<Book>, repository: BookRepository) {
    var collections by remember { mutableStateOf(repository.collections()) }
    var name by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    fun refresh() { collections = repository.collections() }

    ScreenHeader("Collections", "Create your own shelves and curate what belongs in each one.", null)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${collections.size} collections", color = MaterialTheme.colorScheme.secondary)
        Button(onClick = { showCreate = true }) { Text("＋  New collection") }
    }
    if (collections.isEmpty()) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text("No collections yet. Create one for a topic, project, or reading list.", Modifier.padding(22.dp))
        }
    }
    collections.forEach { collection ->
        var menuExpanded by remember(collection.id) { mutableStateOf(false) }
        val members = repository.booksInCollection(collection.id)
        val memberIds = members.map { it.id }.toSet()
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(collection.name, style = MaterialTheme.typography.titleMedium)
                        Text("${members.size} books", color = MaterialTheme.colorScheme.secondary)
                    }
                    TextButton(onClick = { menuExpanded = true }) { Text("Add a book") }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        books.filter { it.id !in memberIds }.forEach { book ->
                            DropdownMenuItem(text = { Text(book.title) }, onClick = {
                                repository.addBookToCollection(collection.id, book.id)
                                menuExpanded = false
                                refresh()
                            })
                        }
                    }
                    TextButton(onClick = { repository.deleteCollection(collection.id); refresh() }) { Text("Delete") }
                }
                members.forEach { book ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(book.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { repository.removeBookFromCollection(collection.id, book.id); refresh() }) { Text("Remove") }
                    }
                }
            }
        }
    }
    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New collection") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Collection name") }) },
            confirmButton = { TextButton(onClick = { runCatching { repository.createCollection(name) }.onSuccess { name = ""; showCreate = false; refresh() } }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
@Composable
private fun ReadingScreen(books: List<Book>, repository: BookRepository, onOpen: (Book) -> Unit) {
    ScreenHeader("Reading activity", "Progress, bookmarks, and highlights stored on this device.", null)
    if (books.isEmpty()) {
        Text("Your reading activity will appear here after you add a book.")
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(books, key = { it.id }) { book ->
                val progress = repository.readingProgress(book.id)
                val bookmarks = repository.bookmarks(book.id)
                val highlights = repository.highlights(book.id)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(book.title, style = MaterialTheme.typography.titleMedium)
                                Text("${(progress?.progress ?: 0.0).times(100).toInt()}% complete · ${progress?.location ?: "Not started"}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            TextButton(onClick = { onOpen(book) }) { Text("Open") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("🔖 ${bookmarks.size} bookmarks", style = MaterialTheme.typography.bodySmall)
                            Text("✦ ${highlights.size} highlights", style = MaterialTheme.typography.bodySmall)
                        }
                        bookmarks.forEach { mark ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${mark.label} · ${mark.location}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { repository.deleteBookmark(mark.id) }) { Text("Remove") }
                            }
                        }
                        highlights.forEach { highlight ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(highlight.selectedText.take(100), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { repository.deleteHighlight(highlight.id) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WritingStudioScreen(repository: BookRepository) {
    var notes by remember { mutableStateOf(repository.notes()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var saved by remember { mutableStateOf(false) }

    fun refresh() { notes = repository.notes() }
    fun newNote() {
        selectedId = UUID.randomUUID().toString()
        title = ""
        body = ""
        createdAt = System.currentTimeMillis()
        saved = false
    }
    fun select(note: WritingNote) {
        selectedId = note.id
        title = note.title
        body = note.body
        createdAt = note.createdAt
        saved = true
    }

    ScreenHeader("Writing Studio", "A quiet, local space for drafts, ideas, and notes.", null)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.width(250.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = ::newNote, modifier = Modifier.fillMaxWidth()) { Text("＋  New note") }
            if (notes.isEmpty()) {
                Text("Your notes stay on this device. Start with a thought, a quote, or a draft.",
                    color = MaterialTheme.colorScheme.secondary)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(notes, key = { it.id }) { note ->
                    Surface(
                        onClick = { select(note) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedId == note.id) MaterialTheme.colorScheme.surfaceVariant
                            else MaterialTheme.colorScheme.surface
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(note.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(note.body.lineSequence().firstOrNull().orEmpty(),
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (selectedId == null) {
                Text("Choose a note or create a new one.", color = MaterialTheme.colorScheme.secondary)
            } else {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; saved = false },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Title") }
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it; saved = false },
                    modifier = Modifier.fillMaxSize().weight(1f),
                    label = { Text("Start writing…") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            repository.saveNote(
                                WritingNote(
                                    id = selectedId!!,
                                    title = title,
                                    body = body,
                                    createdAt = createdAt,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                            refresh()
                            saved = true
                        },
                        enabled = title.isNotBlank()
                    ) { Text("Save note") }
                    if (saved) Text("Saved locally", color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        repository.deleteNote(selectedId!!)
                        selectedId = null
                        title = ""
                        body = ""
                        refresh()
                    }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    ScreenHeader(title, description, null)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Text("Coming in a future milestone", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, onImport: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Text(subtitle, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyLarge)
        }
        if (onImport != null) Button(onClick = onImport) { Text("＋  Add files") }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Text(value, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Your library starts here.", style = MaterialTheme.typography.titleLarge)
            Text("Import EPUB, PDF, TXT, Markdown, FB2, CBZ, and audio files. ATLAS keeps a copy in your local library and never changes the originals.",
                color = MaterialTheme.colorScheme.secondary)
            Button(onClick = onImport) { Text("Add your first files") }
        }
    }
}

@Composable
private fun BookRow(book: Book, onOpen: (Book) -> Unit) {
    Surface(onClick = { onOpen(book) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium)
                Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text(book.format, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
