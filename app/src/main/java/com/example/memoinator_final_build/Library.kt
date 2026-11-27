package com.example.memoinator_final_build

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val archiveMigration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Meme ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        for (field in listOf("revision","top","bottom")) db.execSQL("ALTER TABLE Meme ADD COLUMN $field TEXT")
        db.execSQL("ALTER TABLE Meme ADD COLUMN textSize REAL")
    }
}

internal fun Meme.displayTitle() = title.takeUnless { it.isBlank() || (revision == null && it == "Мем без подписи") }
    ?: "Мем №" + id.take(8).uppercase(Locale.ROOT)

internal enum class ArchiveFilter(val label: String) { All("Все"), Recent("Недавние"), Favorites("Избранное") }

internal fun filteredArchive(memes: List<Meme>, filter: ArchiveFilter, query: String, now: Long, format: SimpleDateFormat): List<Meme> {
    return memes.filter { item ->
        val eligible = when (filter) {
            ArchiveFilter.All -> true
            ArchiveFilter.Favorites -> item.favorite
            ArchiveFilter.Recent -> item.created in (now - 7 * 86400000L)..now
        }
        eligible && (item.displayTitle().contains(query.trim(), true) || format.format(Date(item.created)).contains(query.trim()))
    }
}

@Composable
fun Library(memes: List<Meme>, vm: Studio, create: () -> Unit, view: (Meme) -> Unit, share: (Meme) -> Unit, edit: (Draft) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ArchiveFilter.All) }
    val format = remember { SimpleDateFormat("dd.MM.yyyy", Locale.ROOT) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(filter) {
        while (filter == ArchiveFilter.Recent) { now = System.currentTimeMillis(); delay(1000) }
    }
    val result = remember(memes, filter, query, now, format) { filteredArchive(memes, filter, query, now, format) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val titleStyle = MaterialTheme.typography.titleSmall
    val dateStyle = MaterialTheme.typography.labelMedium
    val footerHeight = with(LocalDensity.current) {
        (titleStyle.lineHeight.toDp() + dateStyle.lineHeight.toDp() + 12.dp).coerceAtLeast(48.dp)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            placeholder = { Text("Поиск по названию или дате") }, singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArchiveFilter.entries.forEach { option ->
                FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option.label) })
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (result.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(if (memes.isEmpty()) "Здесь появятся сохранённые мемы." else "По вашему запросу мемов нет")
                    if (memes.isEmpty()) TextButton(create) { Text("Создать первый мем") }
                }
            }
            items(result, key = { it.id }) { item ->
                var confirm by remember { mutableStateOf(false) }
                if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Удалить мем?") },
                    dismissButton = { TextButton({ confirm = false }) { Text("Отмена") } },
                    confirmButton = { TextButton({ confirm = false; scope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        try { vm.remove(item) } catch (e: Exception) { vm.notifyUser("Не удалось удалить мем") }
                    } }) { Text("Удалить") } })
                var menu by remember { mutableStateOf(false) }
                Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.matchParentSize().clickable(onClickLabel = "Открыть мем") { view(item) },
                            contentAlignment = Alignment.Center) {
                            Photo(Uri.fromFile(vm.file(item)).toString(), 768) {
                                MemePreview(it, Modifier.fillMaxSize().padding(8.dp))
                            }
                        }
                        val label = if (item.favorite) "Убрать из избранного" else "Добавить в избранное"
                        IconToggleButton(checked = item.favorite, onCheckedChange = {
                            scope.launch {
                                try { vm.favorite(item.id) } catch (e: Exception) { Toast.makeText(context,"Не удалось изменить избранное",Toast.LENGTH_SHORT).show() }
                            }
                        }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(48.dp)
                            .semantics { contentDescription = label },
                            colors = IconButtonDefaults.iconToggleButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                checkedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            )) { Text(if (item.favorite) "♥" else "♡", fontSize = 26.sp) }
                    }
                    Row(Modifier.fillMaxWidth().height(footerHeight).padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.displayTitle(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle)
                            Text(format.format(Date(item.created)), maxLines = 1, style = dateStyle)
                        }
                        Box {
                            IconButton({ menu = true }, Modifier.size(48.dp).semantics { contentDescription = "Действия с мемом" }) { Text("⋮", fontSize = 24.sp) }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Поделиться") }, onClick = { menu = false; share(item) })
                                val draft = vm.editableDraft(item)
                                DropdownMenuItem(text = { Text("Редактировать") }, enabled = draft != null, onClick = { menu = false; draft?.let(edit) })
                                DropdownMenuItem(text = { Text("Удалить") }, onClick = { menu = false; confirm = true })
                                if (draft == null) Text("Сохранён только готовый PNG", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
