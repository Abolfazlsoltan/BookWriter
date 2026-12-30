package com.abolfazl.bookwriter

import android.app.Activity
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abolfazl.bookwriter.data.*
import com.abolfazl.bookwriter.update.GithubUpdater
import com.abolfazl.bookwriter.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val AppBg = Color(0xFF0B1020)
private val Panel = Color(0xFF151C30)
private val Muted = Color(0xFFB7BED2)
private val Accent = Color(0xFFB8A7FF)
private val Mint = Color(0xFF68DCCB)

@Composable
fun BookWriterApp(activity: Activity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var books by remember { mutableStateOf(BookStore.load(context).ifEmpty { listOf(BookDocument()) }) }
    var selectedBookId by rememberSaveable { mutableStateOf(books.first().id) }
    var selectedChapterId by rememberSaveable { mutableStateOf(books.first().chapters.first().id) }
    var tab by rememberSaveable { mutableStateOf("home") }
    var printSettings by remember { mutableStateOf(BookStore.loadPrintSettings(context)) }
    var message by remember { mutableStateOf("") }
    var editingBlock by remember { mutableStateOf<TextBlock?>(null) }
    var addingBlock by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showChapterDialog by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pastedTitle by remember { mutableStateOf("") }
    var pastedBody by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdate by remember { mutableStateOf(false) }

    val book = books.firstOrNull { it.id == selectedBookId } ?: books.first()
    val chapter = book.chapters.firstOrNull { it.id == selectedChapterId } ?: book.chapters.firstOrNull()

    fun changeBook(transform: (BookDocument) -> BookDocument) {
        books = books.map { if (it.id == selectedBookId) transform(it).copy(updatedAt = System.currentTimeMillis()) else it }
    }

    fun addText(title: String, text: String) {
        changeBook { current ->
            current.copy(chapters = current.chapters.map { ch ->
                if (ch.id == selectedChapterId) ch.copy(blocks = ch.blocks + TextBlock(title = title, body = text)) else ch
            })
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            var imported = 0
            var failed = 0
            uris.forEach { uri ->
                try {
                    val name = fileName(context, uri)
                    val text = DocumentCodec.importText(context, uri, name)
                    if (text.isNotBlank()) {
                        addText(name.substringBeforeLast('.', name), text)
                        imported++
                    } else failed++
                } catch (_: Exception) { failed++ }
            }
            message = imported.toString() + " فایل وارد شد؛ " + failed.toString() + " فایل ناموفق بود."
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            try {
                val file = File(context.cacheDir, "bookwriter-export.pdf")
                DocumentCodec.exportPdf(context, book, printSettings, file)
                copyToUri(context, file, uri)
                message = "PDF ذخیره شد."
            } catch (e: Exception) { message = "خطای PDF: " + (e.message ?: "نامشخص") }
        }
    }

    val wordLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val file = File(context.cacheDir, "bookwriter-export.docx")
                DocumentCodec.exportDocx(book, printSettings, file)
                copyToUri(context, file, uri)
                message = "فایل Word ذخیره شد."
            } catch (e: Exception) { message = "خطای Word: " + (e.message ?: "نامشخص") }
        }
    }

    LaunchedEffect(books) { delay(300); BookStore.save(context, books) }
    LaunchedEffect(printSettings) { BookStore.savePrintSettings(context, printSettings) }
    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) { GithubUpdater.checkForUpdate(BuildConfig.VERSION_NAME) }
        showUpdate = update != null
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = AppBg,
            topBar = {
                Surface(color = AppBg) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("BOOKWRITER", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, letterSpacing = 1.4.sp)
                            Text("از متن خام تا کتاب چاپی", color = Muted, fontSize = 11.sp)
                        }
                        if (update != null) Text("به‌روزرسانی جدید", color = Mint, fontSize = 10.sp)
                        Surface(color = Panel, shape = CircleShape) {
                            Icon(Icons.Default.MenuBook, null, tint = Accent, modifier = Modifier.padding(10.dp).size(22.dp))
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    val navItems = listOf(
                        Triple("home", "خانه", Icons.Default.Home),
                        Triple("library", "کتاب‌ها", Icons.Default.LibraryBooks),
                        Triple("edit", "ویرایش", Icons.Default.Edit),
                        Triple("print", "چاپ", Icons.Default.Print),
                        Triple("preview", "پیش‌نمایش", Icons.Default.Visibility)
                    )
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item.first,
                            onClick = { tab = item.first },
                            icon = { Icon(item.third, contentDescription = item.second) },
                            label = { Text(item.second, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    "home" -> HomePage(
                        book, books.size,
                        onEdit = { tab = "edit" },
                        onImport = { importLauncher.launch(arrayOf("text/*", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
                        onPaste = { showPasteDialog = true },
                        onPrint = { tab = "print" }
                    )
                    "library" -> LibraryPage(
                        books, selectedBookId,
                        onOpen = {
                            selectedBookId = it.id
                            selectedChapterId = it.chapters.firstOrNull()?.id.orEmpty()
                            tab = "edit"
                        },
                        onAdd = {
                            val newBook = BookDocument(title = "کتاب جدید")
                            books = books + newBook
                            selectedBookId = newBook.id
                            selectedChapterId = newBook.chapters.first().id
                            tab = "edit"
                        },
                        onDelete = {
                            if (books.size > 1) {
                                books = books.filterNot { b -> b.id == it.id }
                                if (selectedBookId == it.id) {
                                    selectedBookId = books.first().id
                                    selectedChapterId = books.first().chapters.first().id
                                }
                            } else message = "حداقل یک کتاب باید باقی بماند."
                        },
                        onRename = { target, name -> books = books.map { if (it.id == target.id) it.copy(title = name) else it } }
                    )
                    "edit" -> EditorPage(
                        book = book,
                        chapterId = chapter?.id.orEmpty(),
                        message = message,
                        onChooseChapter = { selectedChapterId = it },
                        onAddChapter = { showChapterDialog = true },
                        onAddBlock = { editingBlock = TextBlock(); addingBlock = true; showBlockDialog = true },
                        onEditBlock = { editingBlock = it; addingBlock = false; showBlockDialog = true },
                        onDelete = { id ->
                            changeBook { it.copy(chapters = it.chapters.map { ch -> ch.copy(blocks = ch.blocks.filterNot { block -> block.id == id }) }) }
                        },
                        onMove = { id, delta ->
                            changeBook { current ->
                                current.copy(chapters = current.chapters.map { ch ->
                                    if (ch.id != selectedChapterId) ch
                                    else ch.copy(blocks = moveById(ch.blocks, id, delta) { it.id })
                                })
                            }
                        },
                        onImport = { importLauncher.launch(arrayOf("text/*", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
                        onPaste = { showPasteDialog = true },
                        onClean = {
                            val (clean, removed) = BookOperations.removeDuplicateLines(book)
                            books = books.map { if (it.id == book.id) clean else it }
                            message = if (removed == 0) "تکراری پیدا نشد." else removed.toString() + " خط تکراری حذف شد."
                        }
                    )
                    "print" -> PrintPage(
                        printSettings, book,
                        onChange = { printSettings = it },
                        onPreview = { tab = "preview" },
                        onPdf = { pdfLauncher.launch(fileSafe(book.title) + ".pdf") },
                        onWord = { wordLauncher.launch(fileSafe(book.title) + ".docx") }
                    )
                    "preview" -> PdfPreviewPage(book, printSettings) { tab = "print" }
                }
            }
        }
    }

    if (showBlockDialog) {
        EditBlockDialog(editingBlock ?: TextBlock(), onDismiss = { showBlockDialog = false }) { block ->
            changeBook { current ->
                current.copy(chapters = current.chapters.map { ch ->
                    if (ch.id != selectedChapterId) ch
                    else if (addingBlock) ch.copy(blocks = ch.blocks + block)
                    else ch.copy(blocks = ch.blocks.map { if (it.id == block.id) block else it })
                })
            }
            showBlockDialog = false
        }
    }
    if (showChapterDialog) {
        InputDialog("افزودن فصل", "نام فصل", "فصل " + (book.chapters.size + 1), { showChapterDialog = false }) { name ->
            val created = BookChapter(title = name)
            changeBook { it.copy(chapters = it.chapters + created) }
            selectedChapterId = created.id
            showChapterDialog = false
        }
    }
    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("چسباندن متن از هوش مصنوعی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(pastedTitle, { pastedTitle = it }, label = { Text("عنوان بخش") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(pastedBody, { pastedBody = it }, label = { Text("متن کامل") }, modifier = Modifier.fillMaxWidth().height(230.dp), minLines = 8)
                }
            },
            confirmButton = {
                TextButton(enabled = pastedBody.isNotBlank(), onClick = {
                    addText(pastedTitle.ifBlank { "متن جدید" }, pastedBody)
                    pastedTitle = ""
                    pastedBody = ""
                    message = "متن به کتاب اضافه شد."
                    showPasteDialog = false
                }) { Text("افزودن به کتاب") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("لغو") } }
        )
    }
    if (showUpdate && update != null) {
        AlertDialog(
            onDismissRequest = { showUpdate = false },
            title = { Text("نسخهٔ جدید BookWriter") },
            text = { Text("نسخهٔ " + update!!.version + " منتشر شده است. نصب نهایی با تأیید نصب‌کنندهٔ اندروید انجام می‌شود.") },
            confirmButton = {
                TextButton(onClick = { GithubUpdater.downloadAndInstall(activity, update!!); showUpdate = false }) { Text("دریافت و نصب") }
            },
            dismissButton = { TextButton(onClick = { showUpdate = false }) { Text("بعداً") } }
        )
    }
}

@Composable
private fun HomePage(book: BookDocument, totalBooks: Int, onEdit: () -> Unit, onImport: () -> Unit, onPaste: () -> Unit, onPrint: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Card(shape = RoundedCornerShape(27.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF41337E), Color(0xFF1E5260)))).padding(22.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("استودیوی ساخت کتاب", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("متن‌های هوش مصنوعی را وارد کن، فصل‌بندی کن و نسخهٔ آمادهٔ چاپ بساز.", color = Color.White.copy(alpha = .85f), fontSize = 13.sp, lineHeight = 21.sp)
                        Button(onClick = onEdit) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(6.dp)); Text("ادامهٔ ویرایش") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard("کتاب‌ها", totalBooks.toString(), Modifier.weight(1f), Accent)
                MetricCard("فصل‌ها", book.chapters.size.toString(), Modifier.weight(1f), Mint)
                MetricCard("واژه‌ها", book.wordCount.toString(), Modifier.weight(1f), Color(0xFFFFC77A))
            }
        }
        item { Text("شروع سریع", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionCard("واردکردن فایل", "Word، PDF و متن", Icons.Default.FileOpen, onImport, Modifier.weight(1f))
                ActionCard("چسباندن متن", "مستقیم از AI", Icons.Default.ContentPaste, onPaste, Modifier.weight(1f))
            }
        }
        item { ActionCard("صفحه‌آرایی و خروجی", "PDF و Word، فونت و حاشیه", Icons.Default.Print, onPrint, Modifier.fillMaxWidth()) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("جریان کاری پیشنهادی", color = Accent, fontWeight = FontWeight.Bold)
                    Text("۱. متن‌ها را مستقیماً از چت هوش مصنوعی وارد کن.", color = Color.White, fontSize = 12.sp)
                    Text("۲. فصل‌ها را مرتب و تکراری‌ها را حذف کن.", color = Color.White, fontSize = 12.sp)
                    Text("۳. پیش‌نمایش PDF واقعی را بررسی و خروجی بگیر.", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier, tint: Color) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, color = tint, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text(label, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ActionCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit, modifier: Modifier) {
    Card(modifier.clickable(onClick = action), shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Accent.copy(alpha = .14f), shape = RoundedCornerShape(13.dp)) {
                Icon(icon, null, tint = Accent, modifier = Modifier.padding(10.dp).size(22.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun LibraryPage(
    books: List<BookDocument>, selected: String,
    onOpen: (BookDocument) -> Unit, onAdd: () -> Unit, onDelete: (BookDocument) -> Unit,
    onRename: (BookDocument, String) -> Unit
) {
    var rename by remember { mutableStateOf<BookDocument?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("کتابخانهٔ من", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("پروژه‌ها روی دستگاه ذخیره می‌شوند.", color = Muted, fontSize = 11.sp)
                }
                Button(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("کتاب جدید") }
            }
        }
        items(books, key = { it.id }) { book ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.fillMaxWidth().clickable { onOpen(book) }.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MenuBook, null, tint = Accent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(book.title, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(book.chapters.size.toString() + " فصل · " + book.blockCount + " بخش · " + book.wordCount + " واژه", color = Muted, fontSize = 10.sp)
                        }
                        if (book.id == selected) Icon(Icons.Default.CheckCircle, null, tint = Mint)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { rename = book }) { Text("تغییر نام") }
                        TextButton(onClick = { onDelete(book) }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    rename?.let { target ->
        InputDialog("تغییر نام کتاب", "نام کتاب", target.title, { rename = null }) {
            onRename(target, it); rename = null
        }
    }
}

@Composable
private fun EditorPage(
    book: BookDocument, chapterId: String, message: String,
    onChooseChapter: (String) -> Unit, onAddChapter: () -> Unit, onAddBlock: () -> Unit,
    onEditBlock: (TextBlock) -> Unit, onDelete: (String) -> Unit, onMove: (String, Int) -> Unit,
    onImport: () -> Unit, onPaste: () -> Unit, onClean: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    val chapter = book.chapters.firstOrNull { it.id == chapterId } ?: book.chapters.firstOrNull()
    val blocks = chapter?.blocks.orEmpty().filter {
        search.isBlank() || it.title.contains(search, true) || it.body.contains(search, true)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(book.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("فصل‌ها و بخش‌های کتاب را مدیریت کن.", color = Muted, fontSize = 11.sp)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("فصل‌ها", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onAddChapter) { Icon(Icons.Default.Add, null); Text("فصل جدید") }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(book.chapters, key = { it.id }) { ch ->
                    FilterChip(ch.id == chapterId, { onChooseChapter(ch.id) }, label = { Text(ch.title, maxLines = 1) })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Icon(Icons.Default.FileOpen, null); Text("فایل") }
                OutlinedButton(onClick = onPaste, modifier = Modifier.weight(1f)) { Icon(Icons.Default.ContentPaste, null); Text("متن") }
                OutlinedButton(onClick = onClean, modifier = Modifier.weight(1f)) { Icon(Icons.Default.AutoFixHigh, null); Text("تکراری") }
            }
        }
        item {
            OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("جست‌وجو در این فصل") })
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(chapter?.title ?: "فصل", color = Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                FilledTonalButton(onClick = onAddBlock) { Icon(Icons.Default.Add, null); Text("بخش") }
            }
        }
        if (blocks.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PostAdd, null, tint = Accent, modifier = Modifier.size(30.dp))
                    Text("این فصل هنوز محتوایی ندارد.", color = Color.White)
                    Text("متن را بچسبان یا فایل وارد کن.", color = Muted, fontSize = 11.sp)
                }
            }
        }
        items(blocks, key = { it.id }) { block ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(block.title.ifBlank { "بخش بدون عنوان" }, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onMove(block.id, -1) }) { Icon(Icons.Default.KeyboardArrowUp, null, tint = Muted) }
                        IconButton(onClick = { onMove(block.id, 1) }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Muted) }
                        IconButton(onClick = { onEditBlock(block) }) { Icon(Icons.Default.Edit, null, tint = Accent) }
                        IconButton(onClick = { onDelete(block.id) }) { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                    }
                    Text(block.body, color = Muted, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                    Text(block.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }.toString() + " واژه", color = Accent, fontSize = 10.sp)
                }
            }
        }
        if (message.isNotBlank()) item { Text(message, color = Mint, fontSize = 11.sp) }
    }
}

@Composable
private fun PrintPage(
    settings: PrintSettings, book: BookDocument, onChange: (PrintSettings) -> Unit,
    onPreview: () -> Unit, onPdf: () -> Unit, onWord: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Text("آماده‌سازی چاپ", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("تنظیمات برای هر دو خروجی PDF و Word استفاده می‌شوند.", color = Muted, fontSize = 11.sp)
        }
        item { SettingCard("اندازهٔ صفحه") {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("A4", "A5", "B5").forEach { FilterChip(settings.paper == it, { onChange(settings.copy(paper = it)) }, label = { Text(it) }) }
            }
        } }
        item { SettingCard("فونت") {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Serif", "Sans", "Monospace").forEach { family ->
                    FilterChip(settings.fontFamily == family, { onChange(settings.copy(fontFamily = family)) },
                        label = { Text(when (family) { "Serif" -> "سریف"; "Sans" -> "ساده"; else -> "تک‌فاصله" }) })
                }
            }
        } }
        item { SettingCard("اندازهٔ نوشته: " + settings.fontSize) {
            Slider(settings.fontSize.toFloat(), { onChange(settings.copy(fontSize = it.toInt())) }, valueRange = 9f..18f, steps = 8)
        } }
        item { SettingCard("حاشیه: " + settings.marginMm + " میلی‌متر") {
            Slider(settings.marginMm.toFloat(), { onChange(settings.copy(marginMm = it.toInt())) }, valueRange = 10f..30f, steps = 19)
        } }
        item { SettingCard("فاصلهٔ خطوط: " + "%.2f".format(settings.lineSpacing)) {
            Slider(settings.lineSpacing, { onChange(settings.copy(lineSpacing = it)) }, valueRange = 1f..1.8f, steps = 7)
        } }
        item { SettingCard("جهت نوشتار") {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(settings.direction == "RTL", { onChange(settings.copy(direction = "RTL")) }, label = { Text("راست‌به‌چپ") })
                FilterChip(settings.direction == "LTR", { onChange(settings.copy(direction = "LTR")) }, label = { Text("چپ‌به‌راست") })
            }
        } }
        item { SettingCard("گزینه‌های صفحه") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(settings.showPageNumbers, { onChange(settings.copy(showPageNumbers = it)) })
                Text("شمارهٔ صفحه", color = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(settings.showChapterBreaks, { onChange(settings.copy(showChapterBreaks = it)) })
                Text("شروع فصل در صفحهٔ جدید", color = Color.White)
            }
        } }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242044)), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("خروجی کتاب", color = Accent, fontWeight = FontWeight.Bold)
                    Text(book.chapters.size.toString() + " فصل · " + book.blockCount + " بخش · " + book.wordCount + " واژه", color = Color.White, fontSize = 12.sp)
                    Text("پیش‌نمایش از PDF نهایی رندر می‌شود، نه از یک طرح نمایشی جداگانه.", color = Muted, fontSize = 11.sp)
                    Button(onClick = onPreview, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Visibility, null); Text("پیش‌نمایش چاپ") }
                    OutlinedButton(onClick = onPdf, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PictureAsPdf, null); Text("ذخیرهٔ PDF") }
                    OutlinedButton(onClick = onWord, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Description, null); Text("ذخیرهٔ Word") }
                }
            }
        }
    }
}

@Composable
private fun SettingCard(title: String, body: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            body()
        }
    }
}

@Composable
private fun PdfPreviewPage(book: BookDocument, settings: PrintSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageNumber by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(book, settings, pageNumber) {
        loading = true
        error = ""
        try {
            val file = File(context.cacheDir, "bookwriter-preview.pdf")
            DocumentCodec.exportPdf(context, book, settings, file)
            val result = withContext(Dispatchers.IO) {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(descriptor)
                try {
                    val total = renderer.pageCount
                    if (total == 0) Triple(null, 0, 0)
                    else {
                        val index = pageNumber.coerceIn(0, total - 1)
                        val page = renderer.openPage(index)
                        try {
                            val width = 1000
                            val height = (page.height * width.toFloat() / page.width).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Triple(bitmap, total, index)
                        } finally { page.close() }
                    }
                } finally { renderer.close(); descriptor.close() }
            }
            image = result.first
            pageCount = result.second
            pageNumber = result.third
        } catch (e: Exception) { error = e.message ?: "پیش‌نمایش ایجاد نشد." }
        finally { loading = false }
    }

    Column(Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("پیش‌نمایش واقعی چاپ", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("صفحه " + (pageNumber + 1) + " از " + pageCount, color = Muted, fontSize = 11.sp)
            }
            TextButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null); Text("بازگشت") }
        }
        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("در حال صفحه‌آرایی PDF…", color = Accent) }
            error.isNotBlank() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text(error, color = MaterialTheme.colorScheme.error) }
            image != null -> {
                Surface(Modifier.fillMaxWidth().weight(1f), color = Color(0xFFE7E6E2), shape = RoundedCornerShape(13.dp), shadowElevation = 4.dp) {
                    Image(image!!.asImageBitmap(), "صفحهٔ PDF", Modifier.fillMaxSize().padding(7.dp), contentScale = ContentScale.Fit)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(enabled = pageNumber > 0, onClick = { pageNumber-- }) { Text("صفحهٔ قبل") }
                    OutlinedButton(enabled = pageNumber < pageCount - 1, onClick = { pageNumber++ }) { Text("صفحهٔ بعد") }
                }
            }
        }
    }
}

@Composable
private fun EditBlockDialog(initial: TextBlock, onDismiss: () -> Unit, onSave: (TextBlock) -> Unit) {
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var body by remember(initial.id) { mutableStateOf(initial.body) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.title.isBlank() && initial.body.isBlank()) "افزودن بخش" else "ویرایش بخش") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("عنوان بخش") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text("متن بخش") }, modifier = Modifier.fillMaxWidth().height(230.dp), minLines = 7)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(initial.copy(title = title.trim(), body = body)) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

@Composable
private fun InputDialog(title: String, label: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember(title, initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (value.isNotBlank()) onSave(value.trim()) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

private fun fileName(context: Context, uri: Uri): String {
    var result = uri.lastPathSegment?.substringAfterLast('/') ?: "فایل"
    val cursor: Cursor? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use { if (it.moveToFirst()) result = it.getString(0) ?: result }
    return result
}

private fun copyToUri(context: Context, file: File, uri: Uri) {
    val output = context.contentResolver.openOutputStream(uri) ?: error("مقصد ذخیره‌سازی در دسترس نیست.")
    output.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
}

private fun fileSafe(name: String): String =
    name.replace("/", "_").replace("\\", "_").replace(":", "_").take(60).ifBlank { "BookWriter" }

private fun <T> moveById(items: List<T>, id: String, offset: Int, key: (T) -> String): List<T> {
    val list = items.toMutableList()
    val index = list.indexOfFirst { key(it) == id }
    val destination = index + offset
    if (index >= 0 && destination in list.indices) {
        val moved = list.removeAt(index)
        list.add(destination, moved)
    }
    return list
}
