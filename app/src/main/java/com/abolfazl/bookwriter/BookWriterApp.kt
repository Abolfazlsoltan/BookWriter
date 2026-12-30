package com.abolfazl.bookwriter

import android.app.Activity
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AppBg = Color(0xFFF3F6F5)
private val Panel = Color(0xFFFFFFFF)
private val Muted = Color(0xFF687572)
private val Accent = Color(0xFF167A6F)
private val Mint = Color(0xFF268B78)
private val Ink = Color(0xFF1E2B2A)
private val SoftPanel = Color(0xFFE7F1EE)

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
    var pasteAsVocabulary by rememberSaveable { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdate by remember { mutableStateOf(false) }
    var showFormatGuide by remember { mutableStateOf(false) }
    var updateChecking by remember { mutableStateOf(false) }
    var installingUpdate by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateMessage by remember { mutableStateOf("بررسی خودکار هنگام بازشدن برنامه فعال است.") }
    val lifecycleOwner = LocalLifecycleOwner.current
    val updatePrefs = remember { context.getSharedPreferences("bookwriter-updates", Context.MODE_PRIVATE) }
    var lastUpdateCheck by remember { mutableLongStateOf(updatePrefs.getLong("last_check", 0L)) }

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

    fun addVocabularyEntries(entries: List<VocabularyEntry>, categoryTitle: String? = null) {
        if (entries.isEmpty()) return
        val currentBook = books.firstOrNull { it.id == selectedBookId } ?: return
        val normalizedCategory = categoryTitle?.trim()?.takeIf { it.isNotEmpty() }
        val matchingCategory = normalizedCategory?.let { category ->
            currentBook.chapters.firstOrNull { it.title.trim().equals(category, ignoreCase = true) }
        }
        val selectedChapter = currentBook.chapters.firstOrNull { it.id == selectedChapterId }

        val targetChapter = when {
            matchingCategory != null -> matchingCategory
            normalizedCategory != null && selectedChapter != null && selectedChapter.blocks.isEmpty() ->
                selectedChapter.copy(title = normalizedCategory)
            normalizedCategory != null -> BookChapter(title = normalizedCategory)
            selectedChapter != null -> selectedChapter
            else -> BookChapter(title = "واژگان")
        }
        val appendedChapter = BookOperations.appendVocabularyEntries(targetChapter, entries)
        val chapterAlreadyExists = currentBook.chapters.any { it.id == targetChapter.id }

        changeBook { current ->
            val updatedChapters = if (chapterAlreadyExists) {
                current.chapters.map { chapter ->
                    if (chapter.id == targetChapter.id) appendedChapter else chapter
                }
            } else {
                current.chapters + appendedChapter
            }
            BookOperations.renumberVocabularyEntries(current.copy(chapters = updatedChapters))
        }
        selectedChapterId = appendedChapter.id
    }

    suspend fun checkForUpdates(force: Boolean) {
        val now = System.currentTimeMillis()
        if (updateChecking) return
        if (!force && now - lastUpdateCheck < 15 * 60 * 1000L) return
        updateChecking = true
        val found = withContext(Dispatchers.IO) {
            GithubUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
        }
        lastUpdateCheck = now
        updatePrefs.edit().putLong("last_check", now).apply()
        update = found
        updateMessage = if (found != null) {
            "نسخهٔ ${found.version} آمادهٔ دریافت است."
        } else {
            "نسخهٔ جدیدی پیدا نشد؛ در صورت اتصال اینترنت دوباره بررسی کن."
        }
        showUpdate = found != null
        updateChecking = false
    }

    fun startUpdateDownload(target: UpdateInfo) {
        scope.launch {
            installingUpdate = true
            updateMessage = "در حال دریافت و بررسی فایل به‌روزرسانی…"
            val result = GithubUpdater.downloadAndInstall(activity, target)
            installingUpdate = false
            updateMessage = if (result.isSuccess) {
                "فایل بررسی شد؛ تأیید نهایی نصب با اندروید است."
            } else {
                "به‌روزرسانی انجام نشد: ${result.exceptionOrNull()?.message ?: "خطای نامشخص"}"
            }
        }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val waiting = pendingUpdate
        pendingUpdate = null
        if (waiting != null) {
            if (GithubUpdater.canInstallPackages(activity)) startUpdateDownload(waiting)
            else updateMessage = "اجازهٔ نصب فعال نشد؛ برای نصب نسخهٔ تازه باید این اجازه را بدهی."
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
                    val extension = name.substringAfterLast('.', "").lowercase()
                    if (text.isNotBlank() && (extension == "tsv" || extension == "vocab" || VocabularyCodec.hasHeader(text))) {
                        val entries = VocabularyCodec.parseTsv(text)
                        addVocabularyEntries(entries, VocabularyCodec.categoryTitle(text))
                        imported += entries.size
                    } else if (text.isNotBlank()) {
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
    LaunchedEffect(Unit) { checkForUpdates(force = true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { checkForUpdates(force = false) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = AppBg,
            topBar = {
                Surface(color = AppBg) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("BOOKWRITER", color = Ink, fontWeight = FontWeight.Black, fontSize = 17.sp, letterSpacing = 1.4.sp)
                            Text("از متن خام تا کتاب چاپی", color = Muted, fontSize = 11.sp)
                        }
                        if (update != null) {
                            Surface(color = SoftPanel, shape = RoundedCornerShape(50)) {
                                Row(
                                    Modifier.clickable { tab = "more" }.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.SystemUpdate, null, tint = Accent, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("نسخهٔ تازه", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Surface(color = SoftPanel, shape = RoundedCornerShape(15.dp)) {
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
                        Triple("more", "بیشتر", Icons.Default.Tune)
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
                        onImport = { importLauncher.launch(arrayOf("text/*", "text/tab-separated-values", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
                        onPaste = { showPasteDialog = true },
                        onPrint = { tab = "print" },
                        onFormatGuide = { showFormatGuide = true },
                        onMore = { tab = "more" }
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
                            changeBook { current ->
                                BookOperations.renumberVocabularyEntries(
                                    current.copy(chapters = current.chapters.map { ch ->
                                        ch.copy(blocks = ch.blocks.filterNot { block -> block.id == id })
                                    })
                                )
                            }
                        },
                        onMove = { id, delta ->
                            changeBook { current ->
                                BookOperations.renumberVocabularyEntries(
                                    current.copy(chapters = current.chapters.map { ch ->
                                        if (ch.id != selectedChapterId) ch
                                        else ch.copy(blocks = moveById(ch.blocks, id, delta) { it.id })
                                    })
                                )
                            }
                        },
                        onImport = { importLauncher.launch(arrayOf("text/*", "text/tab-separated-values", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
                        onPaste = { showPasteDialog = true },
                        onClean = {
                            val (clean, removed) = BookOperations.removeDuplicateLines(book)
                            val renumbered = BookOperations.renumberVocabularyEntries(clean)
                            books = books.map { if (it.id == book.id) renumbered else it }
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
                    "more" -> MorePage(
                        currentVersion = BuildConfig.VERSION_NAME,
                        update = update,
                        checking = updateChecking,
                        installing = installingUpdate,
                        lastChecked = lastUpdateCheck,
                        message = updateMessage,
                        onCheckUpdates = { scope.launch { checkForUpdates(force = true) } },
                        onInstallUpdate = {
                            val target = update
                            if (target != null) {
                                if (GithubUpdater.canInstallPackages(activity)) startUpdateDownload(target)
                                else {
                                    pendingUpdate = target
                                    installPermissionLauncher.launch(GithubUpdater.installPermissionIntent(activity))
                                }
                            }
                        },
                        onFormatGuide = { showFormatGuide = true }
                    )
                }
            }
        }
    }

    if (showFormatGuide) {
        VocabularyFormatDialog(
            onDismiss = { showFormatGuide = false },
            onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("BookWriter TSV prompt", VocabularyCodec.aiInstruction()))
                updateMessage = "دستور تولید واژگان کپی شد."
            }
        )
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
                    OutlinedTextField(pastedTitle, { pastedTitle = it }, label = { Text("عنوان بخش (اختیاری)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(pastedBody, { pastedBody = it }, label = { Text("متن یا دادهٔ TSV") }, modifier = Modifier.fillMaxWidth().height(230.dp), minLines = 8)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pasteAsVocabulary, onCheckedChange = { pasteAsVocabulary = it })
                        Text("ورودی، جدول واژگان هفت‌ستونهٔ نمونه با Tab است.", color = Ink, fontSize = 11.sp)
                    }
                    TextButton(onClick = { showFormatGuide = true }) { Text("نمایش قالب هفت‌ستونهٔ استاندارد") }
                }
            },
            confirmButton = {
                TextButton(enabled = pastedBody.isNotBlank(), onClick = {
                    if (pasteAsVocabulary) {
                        try {
                            val entries = VocabularyCodec.parseTsv(pastedBody)
                            addVocabularyEntries(entries, VocabularyCodec.categoryTitle(pastedBody))
                            message = "${entries.size} واژه با هفت فیلد کامل به کتاب اضافه شد."
                            pastedBody = ""
                            pastedTitle = ""
                            pasteAsVocabulary = false
                            showPasteDialog = false
                        } catch (error: Exception) {
                            message = error.message ?: "قالب واژگان معتبر نیست."
                        }
                    } else {
                        addText(pastedTitle.ifBlank { "متن جدید" }, pastedBody)
                        pastedTitle = ""
                        pastedBody = ""
                        message = "متن به کتاب اضافه شد."
                        showPasteDialog = false
                    }
                }) { Text(if (pasteAsVocabulary) "افزودن واژه‌ها" else "افزودن به کتاب") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("لغو") } }
        )
    }
    if (showUpdate && update != null) {
        AlertDialog(
            onDismissRequest = { showUpdate = false },
            title = { Text("به‌روزرسانی BookWriter") },
            text = { Text("نسخهٔ ${update!!.version} آماده است. فایل پیش از نصب از نظر SHA-256، شناسهٔ برنامه و امضای دیجیتال بررسی می‌شود. نصب نهایی را اندروید از تو تأیید می‌گیرد.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = update!!
                    showUpdate = false
                    if (GithubUpdater.canInstallPackages(activity)) startUpdateDownload(target)
                    else {
                        pendingUpdate = target
                        installPermissionLauncher.launch(GithubUpdater.installPermissionIntent(activity))
                    }
                }) { Text("دریافت و نصب") }
            },
            dismissButton = { TextButton(onClick = { showUpdate = false }) { Text("بعداً") } }
        )
    }
}

@Composable
private fun HomePage(
    book: BookDocument,
    totalBooks: Int,
    onEdit: () -> Unit,
    onImport: () -> Unit,
    onPaste: () -> Unit,
    onPrint: () -> Unit,
    onFormatGuide: () -> Unit,
    onMore: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF123D39), Color(0xFF237F70))))
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(color = Color.White.copy(alpha = .14f), shape = RoundedCornerShape(30.dp)) {
                            Text(
                                "BOOK STUDIO  /  فضای ساخت کتاب",
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            "از متن خام تا کتاب آمادهٔ چاپ",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 32.sp
                        )
                        Text(
                            "متن‌های AI را وارد کن، واژگان را ساختار بده، فصل‌بندی کن و خروجی حرفه‌ای بگیر.",
                            color = Color.White.copy(alpha = .86f),
                            fontSize = 12.sp,
                            lineHeight = 20.sp
                        )
                        Button(
                            onClick = onEdit,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF123D39))
                        ) {
                            Icon(Icons.Default.EditNote, null)
                            Spacer(Modifier.width(7.dp))
                            Text("ادامهٔ کار روی کتاب")
                        }
                    }
                }
            }
        }
        item {
            Text("نمای کلی کتابخانه", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard("کتاب‌ها", totalBooks.toString(), Modifier.weight(1f), Accent)
                MetricCard("فصل‌ها", book.chapters.size.toString(), Modifier.weight(1f), Mint)
                MetricCard("واژه‌ها", book.wordCount.toString(), Modifier.weight(1f), Color(0xFFB77A35))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("شروع سریع", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text("۳ مسیر اصلی", color = Muted, fontSize = 10.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ActionCard("واردکردن فایل", "TXT، TSV، Word و PDF", Icons.Default.FileOpen, onImport, Modifier.weight(1f))
                ActionCard("چسباندن متن", "مستقیم از گفت‌وگوی AI", Icons.Default.ContentPaste, onPaste, Modifier.weight(1f))
            }
        }
        item {
            ActionCard("قالب فشردهٔ واژگان", "دستور آماده برای تولید TSV با AI", Icons.Default.DataObject, onFormatGuide, Modifier.fillMaxWidth())
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("کتاب فعال", color = Accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(book.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${book.chapters.size} فصل  ·  ${book.blockCount} بخش  ·  ${book.wordCount} واژه",
                        color = Muted,
                        fontSize = 11.sp
                    )
                    OutlinedButton(onClick = onPrint, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Print, null)
                        Spacer(Modifier.width(6.dp))
                        Text("صفحه‌آرایی و خروجی PDF / Word")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SoftPanel), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().clickable(onClick = onMore).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, null, tint = Accent, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("به‌روزرسانی و تنظیمات", color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("بررسی خودکار نسخه‌های تازهٔ برنامه", color = Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Default.ChevronLeft, null, tint = Accent)
                }
            }
        }
    }
}


@Composable
private fun MorePage(
    currentVersion: String,
    update: UpdateInfo?,
    checking: Boolean,
    installing: Boolean,
    lastChecked: Long,
    message: String,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onFormatGuide: () -> Unit
) {
    val checkedText = if (lastChecked > 0L) {
        SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(lastChecked))
    } else "هنوز بررسی نشده است"

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Text("مرکز کنترل", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text("به‌روزرسانی، قالب ورودی AI و اطلاعات برنامه", color = Muted, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = SoftPanel, shape = RoundedCornerShape(13.dp)) {
                            Icon(Icons.Default.SystemUpdate, null, tint = Accent, modifier = Modifier.padding(10.dp).size(23.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("به‌روزرسانی خودکار", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("نسخهٔ نصب‌شده: $currentVersion", color = Muted, fontSize = 11.sp)
                        }
                        if (update != null) {
                            Surface(color = Color(0xFFFFF0D8), shape = RoundedCornerShape(30.dp)) {
                                Text("نسخه تازه", color = Color(0xFF8A5A1D), modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 10.sp)
                            }
                        } else {
                            Icon(Icons.Default.Verified, null, tint = Mint)
                        }
                    }
                    Text("برنامه هنگام بازشدن و بازگشت از پس‌زمینه، نسخهٔ GitHub را بررسی می‌کند. بررسی دستی هم همیشه در دسترس است.", color = Muted, fontSize = 11.sp, lineHeight = 18.sp)
                    Text("آخرین بررسی: $checkedText", color = Muted, fontSize = 10.sp)
                    Text(message, color = if (update != null) Accent else Muted, fontSize = 11.sp, lineHeight = 18.sp)
                    if (update != null) {
                        Button(onClick = onInstallUpdate, enabled = !installing, modifier = Modifier.fillMaxWidth()) {
                            if (installing) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Download, null)
                            Spacer(Modifier.width(7.dp))
                            Text("دریافت و نصب نسخهٔ ${update.version}")
                        }
                    }
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        enabled = !checking && !installing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (checking) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Refresh, null)
                        Spacer(Modifier.width(7.dp))
                        Text(if (checking) "در حال بررسی…" else "بررسی مجدد نسخه")
                    }
                    Text(
                        "امنیت نصب: کنترل SHA-256 فایل، شناسهٔ بسته و تطبیق امضای نسخه با برنامهٔ نصب‌شده.",
                        color = Muted,
                        fontSize = 10.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DataObject, null, tint = Accent)
                        Spacer(Modifier.width(8.dp))
                        Text("ورودی کم‌حجم واژگان", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Text("برای فهرست لغات از TSV استفاده کن: یک خط برای هر واژه و Tab بین ستون‌ها. سربرگ و نشانه‌گذاری JSON لازم نیست.", color = Muted, fontSize = 11.sp, lineHeight = 18.sp)
                    Surface(color = SoftPanel, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            "word  →  meaning  →  IPA  →  example  →  example_fa",
                            color = Ink,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(onClick = onFormatGuide, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.MenuBook, null)
                        Spacer(Modifier.width(7.dp))
                        Text("دیدن نمونه و دستور مخصوص AI")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("دربارهٔ BookWriter", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("ساخت کتاب از متن‌های هوش مصنوعی، ویرایش فصل‌ها و آماده‌سازی خروجی چاپی.", color = Muted, fontSize = 11.sp)
                    Text("اطلاعات و نسخه‌ها: github.com/Abolfazlsoltan/BookWriter", color = Accent, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun VocabularyFormatDialog(onDismiss: () -> Unit, onCopy: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("قالب دقیق واژگان نمونه (۷ ستون)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    "هر مدخل باید دقیقاً هفت فیلد داشته باشد و هیچ‌کدام اختیاری نیست. ترتیب ستون‌ها دقیقاً مانند فایل‌های Word نمونه است.",
                    color = Muted, fontSize = 12.sp, lineHeight = 19.sp
                )
                Surface(color = SoftPanel, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "شماره | English | IPA | تلفظ فارسی | معنی فارسی | Example | معنی مثال\n" +
                            "1 | mango | /ˈmæŋɡoʊ/ | مَنگو | انبه | She peels the mango. | او انبه را پوست می‌گیرد.",
                        color = Ink,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        fontSize = 10.sp,
                        lineHeight = 18.sp
                    )
                }
                Text(
                    "شماره‌گذاری از ۱ شروع می‌شود. تلفظ IPA، تلفظ فارسی، معنی، مثال انگلیسی و ترجمهٔ همان مثال همگی الزامی‌اند. ورودی ناقص پذیرفته نمی‌شود.",
                    color = Muted, fontSize = 11.sp, lineHeight = 18.sp
                )
                Text(
                    "فایل TSV یا DOCX نمونه را وارد کن، یا متن خام TSV را بچسبان و گزینهٔ ورودی واژگان را فعال کن. دستور تولید دقیق برای AI با دکمهٔ زیر کپی می‌شود.",
                    color = Muted, fontSize = 11.sp, lineHeight = 18.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(5.dp)); Text("کپی دستور کامل برای AI") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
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
                    Text((if (block.tableCells.size == 7) 1 else block.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }).toString() + " واژه", color = Accent, fontSize = 10.sp)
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
            Card(colors = CardDefaults.cardColors(containerColor = SoftPanel), shape = RoundedCornerShape(20.dp)) {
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
    val isVocabulary = initial.tableCells.size == 7
    var cells by remember(initial.id) { mutableStateOf(initial.tableCells.toList()) }
    var validationError by remember(initial.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isVocabulary) "ویرایش مدخل واژگان" else if (initial.title.isBlank() && initial.body.isBlank()) "افزودن بخش" else "ویرایش بخش") },
        text = {
            if (isVocabulary) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("هفت فیلد اجباری‌اند؛ شماره را برنامه به‌صورت خودکار تنظیم می‌کند.", color = Muted, fontSize = 11.sp)
                    cells.forEachIndexed { index, value ->
                        OutlinedTextField(
                            value = value,
                            onValueChange = { next ->
                                cells = cells.toMutableList().also { it[index] = next }
                                validationError = ""
                            },
                            label = { Text(VocabularyCodec.headers[index]) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = index != 0,
                            singleLine = index != 5 && index != 6
                        )
                    }
                    if (validationError.isNotBlank()) Text(validationError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("عنوان بخش") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(body, { body = it }, label = { Text("متن بخش") }, modifier = Modifier.fillMaxWidth().height(230.dp), minLines = 7)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (isVocabulary) {
                    if (cells.size != 7 || cells.any { it.isBlank() }) {
                        validationError = "هیچ‌یک از هفت فیلد نباید خالی باشد."
                    } else {
                        val number = cells[0].toIntOrNull()
                        if (number == null || number <= 0) {
                            validationError = "شماره باید عدد صحیح مثبت باشد."
                        } else {
                            val entry = VocabularyEntry(
                                number = number,
                                english = cells[1],
                                ipa = cells[2],
                                persianPronunciation = cells[3],
                                persianMeaning = cells[4],
                                example = cells[5],
                                exampleTranslation = cells[6]
                            )
                            onSave(entry.toTextBlock().copy(id = initial.id))
                        }
                    }
                } else {
                    onSave(initial.copy(title = title.trim(), body = body))
                }
            }) { Text("ذخیره") }
        },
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
