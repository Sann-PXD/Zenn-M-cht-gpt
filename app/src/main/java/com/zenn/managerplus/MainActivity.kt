package com.zenn.managerplus

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.DateFormat
import java.util.Date
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private val Ink = Color(0xFF0A0A0F)
private val Panel = Color(0xFF1C1C1E)
private val Violet = Color(0xFF9B8CFF)
private val Muted = Color(0xFFA4A3B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink,
                surface = Panel,
                primary = Violet,
                onBackground = Color.White,
                onSurface = Color.White,
                secondary = Color(0xFF80D8C6)
            )) {
                ZennManager()
            }
        }
    }
}

private data class Entry(
    val name: String,
    val file: File? = null,
    val document: DocumentFile? = null,
    val directory: Boolean,
    val size: Long,
    val modified: Long
) {
    val key: String get() = file?.absolutePath ?: document?.uri.toString()
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ZennManager() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("zenn_manager_prefs", 0) }
    var page by rememberSaveable { mutableStateOf("Files") }
    var path by rememberSaveable { mutableStateOf(Environment.getExternalStorageDirectory().absolutePath) }
    var treeUri by rememberSaveable { mutableStateOf(prefs.getString("tree_uri", null)) }
    var treeCurrentUri by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var showHidden by rememberSaveable { mutableStateOf(prefs.getBoolean("show_hidden", false)) }
    var sort by rememberSaveable { mutableStateOf("Name") }
    var dialog by remember { mutableStateOf<String?>(null) }
    var dialogValue by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var editorEntry by remember { mutableStateOf<Entry?>(null) }
    var editorText by remember { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    val clipboard = remember { mutableStateListOf<String>() }
    val favorites = remember { mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet("favorites", emptySet()).orEmpty())
    } }
    val recent = remember { mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet("recent", emptySet()).orEmpty())
    } }
    val haptics = LocalHapticFeedback.current
    var refresh by remember { mutableStateOf(0) }
    val legacyStoragePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        if (it.values.any { granted -> !granted }) {
            Toast.makeText(context, "Storage permission was not granted", Toast.LENGTH_LONG).show()
        }
    }

    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                treeUri = uri.toString()
                treeCurrentUri = uri.toString()
                prefs.edit().putString("tree_uri", uri.toString()).apply()
                Toast.makeText(context, "Folder access saved", Toast.LENGTH_SHORT).show()
                page = "SAF"
            }.onFailure {
                Toast.makeText(context, "Could not save folder permission: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun requestStorageAccess() {
        when {
            android.os.Build.VERSION.SDK_INT >= 30 -> context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
            android.os.Build.VERSION.SDK_INT <= 28 -> legacyStoragePermission.launch(arrayOf(
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ))
            else -> treePicker.launch(null)
        }
    }

    val current = remember(path, treeUri, treeCurrentUri, page, refresh) {
        if (page == "SAF" && (treeCurrentUri != null || treeUri != null)) {
            runCatching { DocumentFile.fromTreeUri(context, Uri.parse(treeCurrentUri ?: treeUri!!)) }.getOrNull()
        } else null
    }
    val allEntries = remember(path, current, page, refresh, showHidden, sort, favorites.toList(), recent.toList()) {
        val entries = if (page == "Favorites" || page == "Recent") {
            val savedKeys = if (page == "Favorites") favorites else recent
            savedKeys.mapNotNull { key ->
                val file = File(key)
                if (file.exists()) {
                    Entry(file.name, file = file, directory = file.isDirectory, size = file.length(), modified = file.lastModified())
                } else {
                    val document = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(key)) }.getOrNull()
                    document?.let { Entry(it.name ?: "Document", document = it, directory = it.isDirectory, size = it.length(), modified = it.lastModified()) }
                }
            }
        } else if (current != null) {
            current.listFiles().map {
                Entry(it.name ?: "Unnamed", document = it, directory = it.isDirectory,
                    size = it.length(), modified = it.lastModified())
            }
        } else {
            val dir = File(path)
            dir.listFiles().orEmpty().filter { showHidden || !it.name.startsWith(".") }.map {
                Entry(it.name, file = it, directory = it.isDirectory, size = it.length(), modified = it.lastModified())
            }
        }
        when (sort) {
            "Size" -> entries.sortedWith(compareByDescending<Entry> { it.directory }.thenByDescending { it.size })
            "Date" -> entries.sortedByDescending { it.modified }
            "Type" -> entries.sortedBy { it.name.substringAfterLast('.', "").lowercase() }
            else -> entries.sortedWith(compareByDescending<Entry> { it.directory }.thenBy { it.name.lowercase() })
        }
    }
    val visibleEntries = when (page) {
        "Favorites" -> allEntries.filter { it.key in favorites }
        "Recent" -> allEntries.filter { it.key in recent }
        else -> allEntries.filter { it.name.contains(query, ignoreCase = true) }
    }

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            NavigationBar(containerColor = Color(0xE61A1A22), tonalElevation = 0.dp) {
                listOf("Files", "Favorites", "Recent", "Analyze", "Settings").forEach { label ->
                    val icon = when (label) {
                        "Files" -> Icons.Rounded.Home
                        "Favorites" -> Icons.Rounded.Star
                        "Recent" -> Icons.Rounded.Notes
                        "Analyze" -> Icons.Rounded.Analytics
                        else -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = page == label,
                        onClick = {
                            page = label
                            if (label == "Files") path = Environment.getExternalStorageDirectory().absolutePath
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF12121B), Ink)))
                .padding(padding).padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (path != Environment.getExternalStorageDirectory().absolutePath || page == "SAF") {
                    IconButton(onClick = {
                        if (page == "SAF") page = "Files" else path = File(path).parent ?: path
                        refresh++
                    }) { Icon(Icons.Rounded.ArrowBack, "Back") }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (searchOpen) "Search files" else if (page == "Files" || page == "SAF") {
                            if (page == "SAF") "Granted folder" else File(path).name.ifEmpty { "Internal storage" }
                        } else page,
                        fontSize = 25.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (page == "Files") path.replace(Environment.getExternalStorageDirectory().absolutePath, "Internal storage")
                        else                         if (page == "SAF") current?.name ?: "Folder permission"
                        else "Your files, organized",
                        color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (searchOpen) {
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                        cursorBrush = SolidColor(Violet), modifier = Modifier.width(110.dp))
                }
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    Icon(Icons.Rounded.Search, "Search", tint = Violet)
                }
                IconButton(onClick = { grid = !grid }) { Icon(Icons.Rounded.ViewList, "Toggle layout") }
                IconButton(onClick = { dialog = "menu" }) { Icon(Icons.Rounded.MoreVert, "More") }
            }
            Spacer(Modifier.height(12.dp))

            if (page == "Settings") {
                SettingsPage(
                    showHidden = showHidden,
                    onHidden = { showHidden = it; prefs.edit().putBoolean("show_hidden", it).apply() },
                    granted = treeUri != null,
                    onGrant = { treePicker.launch(null) },
                    onRevoke = {
                        treeUri?.let { uri ->
                            runCatching { context.contentResolver.releasePersistableUriPermission(
                                Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            ) }
                        }
                        treeUri = null
                        treeCurrentUri = null
                        prefs.edit().remove("tree_uri").apply()
                    },
                    onOpenAllFiles = {
                        requestStorageAccess()
                    }
                )
            } else if (page == "Analyze") {
                AnalyzerPage(File(Environment.getExternalStorageDirectory().absolutePath).listFiles().orEmpty().toList())
            } else {
                if (page == "Files" && path == Environment.getExternalStorageDirectory().absolutePath) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StorageChip("Internal", Icons.Rounded.Storage) { page = "Files"; path = Environment.getExternalStorageDirectory().absolutePath }
                        StorageChip("Android/data", Icons.Rounded.FolderOpen) { treePicker.launch(null) }
                        StorageChip("Android/obb", Icons.Rounded.FolderOpen) { treePicker.launch(null) }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if (selectionMode) {
                    ActionRow(
                        onCopy = { clipboard.clear(); clipboard.addAll(selected); selectionMode = false },
                        onCut = { clipboard.clear(); clipboard.addAll(selected.map { "CUT:$it" }); selectionMode = false },
                        onDelete = {
                            val ok = selected.mapNotNull { key -> allEntries.find { it.key == key } }.all(::deleteEntry)
                            if (ok) { selected.clear(); selectionMode = false; refresh++ }
                            else Toast.makeText(context, "Some items could not be deleted", Toast.LENGTH_LONG).show()
                        },
                        onCancel = { selected.clear(); selectionMode = false }
                    )
                } else if (clipboard.isNotEmpty()) {
                    GlassCard(Modifier.fillMaxWidth().clickable {
                        val target = File(path)
                        val result = current == null && clipboard.all { item ->
                            val isCut = item.startsWith("CUT:")
                            val source = File(item.removePrefix("CUT:"))
                            val dest = File(target, source.name)
                            runCatching {
                                check(source.exists() && source.canonicalFile != dest.canonicalFile)
                                check(!dest.canonicalPath.startsWith(source.canonicalPath + File.separator))
                                check(source.copyRecursively(dest, overwrite = false))
                                if (isCut) check(source.deleteRecursively())
                            }.isSuccess
                        }
                        if (result) { clipboard.clear(); refresh++ }
                        else Toast.makeText(context, "Paste failed. SAF-backed files must be operated in their granted folder.", Toast.LENGTH_LONG).show()
                    }) {
                        Text("Paste ${clipboard.size} item(s) here", color = Violet, modifier = Modifier.padding(14.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Folder, null, tint = Violet)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Storage access", fontWeight = FontWeight.SemiBold)
                            Text(if (hasAllFilesAccess()) "Full storage access enabled" else "Grant access for full file operations",
                                color = Muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = {
                            requestStorageAccess()
                        }) { Text("Grant", color = Violet) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (visibleEntries.isEmpty()) {
                    EmptyState(if (query.isNotBlank()) "No matching files" else "This folder is empty")
                } else if (grid && page != "Favorites" && page != "Recent") {
                    LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        gridItems(visibleEntries, key = { it.key }) { entry ->
                            EntryCard(entry, selected.contains(entry.key), favorites.contains(entry.key), true,
                                onClick = {
                                    if (selectionMode) {
                                        if (entry.key in selected) selected.remove(entry.key) else selected.add(entry.key)
                                    } else onEntryTap(entry, { path = it; page = "Files"; refresh++ },
                                        { selectedEntry -> openEditor(context, selectedEntry) { content ->
                                        editorEntry = selectedEntry
                                            editorText = content
                                        } }, recent, prefs, haptics,
                                        { treeCurrentUri = it; page = "SAF"; refresh++ })
                                },
                                onLong = { selectionMode = true; if (!selected.contains(entry.key)) selected.add(entry.key) },
                                onFavorite = { toggleFavorite(entry, favorites, prefs) },
                                onMore = { editing = entry; dialog = "entry" })
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        listItems(visibleEntries, key = { it.key }) { entry ->
                            EntryCard(entry, selected.contains(entry.key), favorites.contains(entry.key), false,
                                onClick = {
                                    if (selectionMode) {
                                        if (entry.key in selected) selected.remove(entry.key) else selected.add(entry.key)
                                    } else onEntryTap(entry, { path = it; page = "Files"; refresh++ },
                                        { selectedEntry -> openEditor(context, selectedEntry) { content ->
                                        editorEntry = selectedEntry
                                            editorText = content
                                        } }, recent, prefs, haptics,
                                        { treeCurrentUri = it; page = "SAF"; refresh++ })
                                },
                                onLong = { selectionMode = true; if (!selected.contains(entry.key)) selected.add(entry.key) },
                                onFavorite = { toggleFavorite(entry, favorites, prefs) },
                                onMore = { editing = entry; dialog = "entry" })
                        }
                    }
                }
                if (page == "Files" || page == "SAF") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { dialog = "folder"; dialogValue = "" }) { Icon(Icons.Rounded.FolderOpen, null); Text(" New folder") }
                        TextButton(onClick = { dialog = "file"; dialogValue = "" }) { Icon(Icons.Rounded.Description, null); Text(" New file") }
                        TextButton(onClick = { sort = listOf("Name", "Size", "Date", "Type")[(listOf("Name", "Size", "Date", "Type").indexOf(sort) + 1) % 4] }) {
                            Text("Sort: $sort")
                        }
                    }
                }
            }
        }
    }

    if (dialog == "folder" || dialog == "file" || dialog == "rename") {
        val title = when (dialog) { "folder" -> "Create folder"; "file" -> "Create file"; else -> "Rename" }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(title) },
            text = { OutlinedTextField(dialogValue, { dialogValue = it }, singleLine = true, label = { Text("Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    val name = dialogValue.trim()
                    if (name.isNotEmpty() && !name.contains('/')) {
                        val ok = if (current != null) {
                            when (dialog) {
                                "folder" -> current.createDirectory(name) != null
                                "file" -> current.createFile("application/octet-stream", name) != null
                                else -> editing?.document?.renameTo(name) == true
                            }
                        } else {
                            when (dialog) {
                                "folder" -> File(path, name).mkdir()
                                "file" -> runCatching { File(path, name).createNewFile() }.getOrDefault(false)
                                else -> editing?.file?.renameTo(File(path, name)) == true
                            }
                        }
                        if (!ok) Toast.makeText(context, "Operation failed", Toast.LENGTH_SHORT).show()
                        refresh++
                    }
                    dialog = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    }
    if (dialog == "entry" && editing != null) {
        val item = editing!!
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = { Text("${if (item.directory) "Folder" else formatSize(item.size)}\n${item.file?.absolutePath ?: item.document?.uri}\nModified ${formatDate(item.modified)}", color = Muted) },
            confirmButton = {
                Row {
                    if (item.file != null && item.name.endsWith(".zip", ignoreCase = true)) {
                        TextButton(onClick = {
                            val ok = extractZip(item.file)
                            Toast.makeText(context, if (ok) "Archive extracted" else "Extract failed", Toast.LENGTH_SHORT).show()
                            if (ok) refresh++
                            dialog = null
                        }) { Text("Extract") }
                    } else if (item.file != null) {
                        TextButton(onClick = {
                            val archive = compressToZip(item.file)
                            Toast.makeText(context, if (archive != null) "Created ${archive.name}" else "Compression failed", Toast.LENGTH_SHORT).show()
                            if (archive != null) refresh++
                            dialog = null
                        }) { Text("Zip") }
                    }
                    TextButton(onClick = { dialogValue = item.name; dialog = "rename" }) { Text("Rename") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { toggleFavorite(item, favorites, prefs); dialog = null }) { Text("Favorite") }
                    TextButton(onClick = { dialog = null }) { Text("Close") }
                }
            }
        )
    }
    if (dialog == "menu") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Zenn Manager +") },
            text = { Text("Version 1.0.0\nDark file manager with SAF folder access.") },
            confirmButton = { TextButton(onClick = { treePicker.launch(null); dialog = null }) { Text("Grant folder") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Close") } }
        )
    }
    editorEntry?.takeIf { !it.directory && it.name.substringAfterLast('.', "").lowercase() in setOf("txt", "md", "json", "xml", "kt", "java", "py", "js", "html", "css", "yaml", "properties", "gradle") }?.let { entry ->
        BasicAlertDialog(onDismissRequest = { editorEntry = null }) {
            Surface(shape = RoundedCornerShape(24.dp), color = Panel, modifier = Modifier.fillMaxWidth().height(560.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(entry.name, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(editorText, { editorText = it }, modifier = Modifier.weight(1f).fillMaxWidth(),
                        label = { Text("UTF-8 text") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editorEntry = null }) { Text("Close") }
                        TextButton(onClick = {
                            val saved = writeText(context, entry, editorText)
                            Toast.makeText(context, if (saved) "Saved" else "Save failed", Toast.LENGTH_SHORT).show()
                            if (saved) {
                                refresh++
                                editorEntry = null
                            }
                        }) { Text("Save") }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun EntryCard(
    entry: Entry, selected: Boolean, favorite: Boolean, grid: Boolean,
    onClick: () -> Unit, onLong: () -> Unit, onFavorite: () -> Unit, onMore: () -> Unit
) {
    GlassCard(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = if (selected) .98f else 1f; scaleY = if (selected) .98f else 1f }
            .combinedClickable(onClick = onClick, onLongClick = onLong)
    ) {
        if (grid) {
            Column(Modifier.padding(15.dp), horizontalAlignment = Alignment.Start) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Icon(if (entry.directory) Icons.Rounded.Folder else Icons.Rounded.Description, null,
                        tint = if (selected) Color.White else Violet, modifier = Modifier.size(26.dp))
                    IconButton(onClick = onFavorite, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Star, "Favorite", tint = if (favorite) Color(0xFFFFD166) else Muted, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(entry.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (entry.directory) "Folder" else formatSize(entry.size), fontSize = 11.sp, color = Muted)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(start = 13.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Color(0xFF292735), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Icon(if (entry.directory) Icons.Rounded.Folder else Icons.Rounded.Description,
                        null, tint = if (selected) Color.White else Violet)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (entry.directory) "Folder · ${formatDate(entry.modified)}" else "${formatSize(entry.size)} · ${formatDate(entry.modified)}",
                        color = Muted, fontSize = 11.sp)
                }
                IconButton(onClick = onFavorite) {
                    Icon(Icons.Rounded.Star, "Favorite", tint = if (favorite) Color(0xFFFFD166) else Muted)
                }
                IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, "More", tint = Muted) }
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color(0xD91C1C24),
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = .14f))
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color.White.copy(.055f), Color.Transparent, Color.Black.copy(.08f))))) {
            content()
        }
    }
}

@Composable
private fun StorageChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    GlassCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Violet, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ActionRow(onCopy: () -> Unit, onCut: () -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, null); Text(" Copy") }
            TextButton(onClick = onCut) { Text("Cut") }
            TextButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF7373)); Text(" Delete") }
            TextButton(onClick = onCancel) { Icon(Icons.Rounded.Check, null) }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingsPage(
    showHidden: Boolean, onHidden: (Boolean) -> Unit, granted: Boolean,
    onGrant: () -> Unit, onRevoke: () -> Unit, onOpenAllFiles: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp)) {
                Text("Appearance", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text("Dark mode · Liquid Glass", color = Muted)
                Text("Show hidden files", color = Color.White, modifier = Modifier.padding(top = 14.dp).clickable { onHidden(!showHidden) })
                Text(if (showHidden) "Enabled" else "Disabled", color = Violet, fontSize = 12.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp)) {
                Text("Storage access", fontWeight = FontWeight.Bold)
                Text("Manage all files opens Android system settings.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                TextButton(onClick = onOpenAllFiles) { Text("Manage all files permission") }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp)) {
                Text("SAF folders", fontWeight = FontWeight.Bold)
                Text(if (granted) "A folder permission is stored on this device." else "No folder permission saved.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Row {
                    TextButton(onClick = onGrant) { Text("Grant folder access") }
                    if (granted) TextButton(onClick = onRevoke) { Text("Revoke") }
                }
                Text("Android may block Android/data and Android/obb in its system picker on newer versions.",
                    color = Muted, fontSize = 11.sp)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp)) {
                Text("About", fontWeight = FontWeight.Bold)
                Text("Zenn Manager + · 1.0.0", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun AnalyzerPage(files: List<File>) {
    val categories = listOf(
        "Images" to files.filter { it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif") },
        "Video" to files.filter { it.extension.lowercase() in setOf("mp4", "mkv", "webm", "mov") },
        "Audio" to files.filter { it.extension.lowercase() in setOf("mp3", "wav", "flac", "m4a") },
        "Documents" to files.filter { it.extension.lowercase() in setOf("pdf", "txt", "doc", "docx") },
        "Other" to files.filter { !it.isDirectory && it.extension.lowercase() !in setOf("jpg", "jpeg", "png", "webp", "gif", "mp4", "mkv", "webm", "mov", "mp3", "wav", "flac", "m4a", "pdf", "txt", "doc", "docx") }
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Storage overview", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Top-level internal storage estimate", color = Muted, fontSize = 12.sp)
        categories.forEach { (label, items) ->
            val bytes = items.sumOf { it.length() }
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Folder, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text("${items.size} · ${formatSize(bytes)}", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.FolderOpen, null, tint = Violet.copy(.7f), modifier = Modifier.size(50.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, color = Muted)
    }
}

private fun hasAllFilesAccess(): Boolean =
    android.os.Build.VERSION.SDK_INT < 29 ||
        (android.os.Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager())

private fun onEntryTap(
    entry: Entry, setPath: (String) -> Unit, openEditor: (Entry) -> Unit,
    recent: MutableList<String>, prefs: android.content.SharedPreferences,
    haptics: androidx.compose.ui.hapticfeedback.HapticFeedback,
    openDocumentFolder: (String) -> Unit
) {
    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    if (entry.directory) {
        if (entry.file != null) setPath(entry.file.absolutePath)
        else entry.document?.let { openDocumentFolder(it.uri.toString()) }
    } else {
        if (entry.name.substringAfterLast('.', "").lowercase() in setOf("txt", "md", "json", "xml", "kt", "java", "py", "js", "html", "css", "yaml", "properties", "gradle")) {
            openEditor(entry)
        }
        recent.remove(entry.key)
        recent.add(0, entry.key)
        while (recent.size > 30) recent.removeAt(recent.lastIndex)
        prefs.edit().putStringSet("recent", recent.toSet()).apply()
    }
}

private fun toggleFavorite(entry: Entry, favorites: MutableList<String>, prefs: android.content.SharedPreferences) {
    if (entry.key in favorites) favorites.remove(entry.key) else favorites.add(entry.key)
    prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
}

private fun deleteEntry(entry: Entry): Boolean = entry.file?.let { it.deleteRecursively() }
    ?: entry.document?.delete()
    ?: false

private fun compressToZip(source: File): File? = runCatching {
    val target = File(source.parentFile, "${source.name}.zip")
    ZipOutputStream(FileOutputStream(target)).use { zip ->
        val basePath = source.parentFile?.absolutePath?.let { "$it${File.separator}" }
        val inputs = if (source.isDirectory) source.walkTopDown().filter { it.isFile }.toList() else listOf(source)
        inputs.forEach { file ->
            val name = if (basePath != null) file.absolutePath.removePrefix(basePath) else file.name
            zip.putNextEntry(ZipEntry(name.replace(File.separatorChar, '/')))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }
    target
}.getOrNull()

private fun extractZip(archive: File): Boolean = runCatching {
    val destination = File(archive.parentFile, archive.nameWithoutExtension).canonicalFile
    destination.mkdirs()
    ZipInputStream(archive.inputStream().buffered()).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val output = File(destination, entry.name).canonicalFile
            require(output.path.startsWith(destination.path + File.separator) || output == destination) {
                "Archive contains an invalid path"
            }
            if (entry.isDirectory) output.mkdirs()
            else {
                output.parentFile?.mkdirs()
                FileOutputStream(output).use { zip.copyTo(it) }
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    true
}.getOrDefault(false)

private fun readText(context: android.content.Context, entry: Entry): String? = runCatching {
    val bytes = entry.file?.takeIf { it.length() <= 1_000_000 }?.readBytes()
        ?: entry.document?.uri?.let { uri ->
            if (entry.document.length() > 1_000_000) null
            else context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }
    bytes?.toString(Charsets.UTF_8)
}.getOrNull()

private fun openEditor(
    context: android.content.Context,
    entry: Entry,
    onReady: (String) -> Unit
) {
    val contents = readText(context, entry)
    if (contents == null) {
        Toast.makeText(context, "Could not read the file (missing permission or file too large).", Toast.LENGTH_LONG).show()
    } else {
        onReady(contents)
    }
}

private fun writeText(context: android.content.Context, entry: Entry, content: String): Boolean = runCatching {
    when {
        entry.file != null -> entry.file.writeText(content, Charsets.UTF_8)
        entry.document != null -> context.contentResolver.openOutputStream(entry.document.uri, "wt")?.use {
            it.write(content.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Could not open document for writing")
        else -> throw IllegalStateException("No writable file")
    }
    true
}.getOrDefault(false)

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    do { value /= 1024; index++ } while (value >= 1024 && index < units.lastIndex)
    return "%.1f %s".format(value, units[index])
}

private fun formatDate(time: Long): String = if (time <= 0) "—" else
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
