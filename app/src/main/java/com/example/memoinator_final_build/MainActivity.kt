package com.example.memoinator_final_build

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.example.memoinator_final_build.ui.theme.LabTheme
import kotlinx.coroutines.*
import java.io.File

class MainActivity : ComponentActivity() {
    private val studio: Studio by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            LabTheme(dark) {
                val session by studio.session.collectAsStateWithLifecycle()
                val user = session.user
                Surface(Modifier.fillMaxSize()) {
                    when {
                        session.loading -> LinearProgressIndicator(Modifier.wrapContentHeight())
                        user == null -> Authentication(studio)
                        else -> key(user.id) {
                            Laboratory(studio, user, dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = MaterialTheme.colorScheme.secondary,
    fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)

@Composable
internal fun Photo(source: String, limit: Int, content: @Composable (Bitmap) -> Unit) {
    val context = LocalContext.current
    key(source, limit) {
        var attempt by remember { mutableIntStateOf(0) }
        var bitmap by remember { mutableStateOf<Bitmap?>(null) }
        var error by remember { mutableStateOf(false) }
        LaunchedEffect(attempt) {
            error = false
            try { bitmap = withContext(Dispatchers.IO) { loadImage(context, source, limit) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = true }
        }
        bitmap?.let { content(it) } ?: if (error) {
            TextButton({ attempt++ }) { Text("Ошибка изображения · Повторить") }
        } else { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Laboratory(vm: Studio, user: Identity, dark: Boolean, changeTheme: (Boolean) -> Unit) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = linkedMapOf("home" to "Главная", "library" to "Мои мемы", "profile" to "Профиль")
    val context = LocalContext.current
    val earned by remember(user.id) { vm.earned(user.id) }.collectAsStateWithLifecycle(emptyList())
    val items by vm.memes.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    fun editor(source: String) {
        vm.draft.value = if (route == "editor") draft.copy(source = source) else Draft(source)
        if (route != "editor") nav.navigate("editor") { launchSingleTop = true }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) editor(uri.toString())
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun share(file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Поделиться мемом"))
    }
    fun tab(id: String) = nav.navigate(id) { popUpTo("home"); launchSingleTop = true }
    val status by vm.saveStatus.collectAsStateWithLifecycle()
    LaunchedEffect(status) {
        if (status == SaveStatus.Saved) {
            tab("home")
            vm.notifyUser("Мем сохранён в «Моих мемах»", opensLibrary = true)
            vm.saveStatus.value = SaveStatus.Idle
        }
    }
    Box(Modifier.fillMaxSize()) {
        Scaffold(topBar = { if (route in tabs.keys) LabHeader(route!!, tabs.getValue(route)) }, bottomBar = {
            if (route in tabs.keys) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.entries.forEachIndexed { index, (id, name) ->
                    NavigationBarItem(route == id, { tab(id) }, icon = { LabIcon(listOf("home","grid","person")[index]) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.secondary, selectedTextColor = MaterialTheme.colorScheme.secondary, indicatorColor = MaterialTheme.colorScheme.surfaceVariant), label = { Text(name) })
                }
            }
        }) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background)))) {
                NavHost(nav, startDestination = "home") {
                    composable("home") {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val available = maxHeight
                            val imageWidth = maxWidth * 0.8f
                            val featureGap = 12.dp
                            val verticalPadding = 4.dp
                            val density = LocalDensity.current
                            var introPixels by remember { mutableIntStateOf(0) }
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = verticalPadding),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(Modifier.fillMaxWidth().onSizeChanged { introPixels = it.height },
                                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Привет, ${user.name}!", style = MaterialTheme.typography.titleMedium)
                                    Text("Пора изобрести мем!", fontSize = 40.sp, lineHeight = 39.sp, fontWeight = FontWeight.Black)
                                    Text("Превращай идеи в мемы, пока они не превратились в работу.")
                                    GenerateMemeButton { editor("mono") }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton({ pick() }) { Text("Своё фото") }
                                        OutlinedButton({ tab("templates") }) { Text("Каталог шаблонов") }
                                    }
                                    Label("КОЛЛЕКЦИЯ ДНЯ")
                                    Text("Свежий образец", style = MaterialTheme.typography.titleLarge)
                                }
                                Spacer(Modifier.height(featureGap))
                                val remainingHeight = available - with(density) { introPixels.toDp() } -
                                    featureGap - verticalPadding * 2
                                BoxWithConstraints(Modifier.width(imageWidth)) {
                                    val previewWidth = maxWidth
                                    Photo("mono", 1024) { image ->
                                        val sample = remember(image) { renderMeme(image, Draft(top="КОГДА ИДЕЯ", bottom="СРАБОТАЛА С ПЕРВОГО РАЗА")) }
                                        val naturalHeight = previewWidth * (sample.height.toFloat() / sample.width)
                                        val imageHeight = minOf(naturalHeight, remainingHeight.coerceAtLeast(152.dp))
                                        MemePreview(sample, Modifier.fillMaxWidth().height(imageHeight)
                                            .clickable { editor("mono") })
                                    }
                                }
                            }
                        }
                    }
                    composable("templates") {
                        val catalog by vm.catalog.collectAsStateWithLifecycle()
                        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item { TextButton({ nav.popBackStack() }) { Text("‹   Назад") }; Title("Шаблоны") }
                            item { Label("НА УСТРОЙСТВЕ") }
                            items(bundled) { TemplateRow(it, ::editor) }
                            item { Label("КАТАЛОГ IMGFLIP") }
                            if (catalog.loading) item { LinearProgressIndicator() }
                            if (catalog.failed) item { Text("Не удалось загрузить каталог"); OutlinedButton(vm::refresh) { Text("Повторить") } }
                            items(catalog.templates) { TemplateRow(it, ::editor) }
                        }
                    }
                    composable("editor") {
                        Page(Modifier.imePadding()) {
                            TextButton({ nav.popBackStack() }) { Text("‹   Назад") }
                            Title("Создание мема")
                            Label("01    ИСТОЧНИК МЕМНОЙ ЭНЕРГИИ")
                            Row {
                                OutlinedButton({ pick() }) { Text("Загрузить фото") }
                                TextButton({ nav.navigate("choose") }) { Text("Выбрать шаблон") }
                            }
                            Label("02    ПРЕДПРОСМОТР")
                            Photo(draft.source, 1536) { Editor(it, draft, vm, ::share) }
                        }
                    }
                    composable("choose") {
                        val catalog by vm.catalog.collectAsStateWithLifecycle()
                        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item { TextButton({ nav.popBackStack() }) { Text("‹   Назад") }; Title("Выбрать шаблон") }
                            items(bundled + catalog.templates) { t -> TemplateRow(t) { vm.draft.value = draft.copy(source = it); nav.popBackStack() } }
                            if (catalog.loading) item { LinearProgressIndicator() }
                            if (catalog.failed) item { TextButton(vm::refresh) { Text("Повторить загрузку каталога") } }
                        }
                    }
                    composable("profile") { ProfileScreen(items.size, items.count { it.favorite }, dark, changeTheme, vm, user, earned) { nav.navigate("awards") } }
                    composable("awards") { AwardScreen(earned) { nav.popBackStack() } }
                    composable("library") {
                        Library(items, vm, { editor("mono") }, { nav.navigate("view/"+it.id) },
                            { share(vm.file(it)) }, { vm.draft.value = it; nav.navigate("editor") })
                    }
                    composable("view/{id}") { entry ->
                        val item = items.find { it.id == entry.arguments?.getString("id") }
                        val scope = rememberCoroutineScope()
                        var confirm by remember { mutableStateOf(false) }
                        Page {
                            TextButton({ nav.popBackStack() }) { Text("‹   Назад") }
                            Title("Просмотр мема")
                            if (item != null) {
                                Photo(Uri.fromFile(vm.file(item)).toString(), 1536) { MemePreview(it) }
                                Button({ share(vm.file(item)) }) { Text("Поделиться PNG") }
                                TextButton({ confirm = true }) { Text("Удалить мем") }
                                if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Удалить мем?") },
                                    confirmButton = { TextButton({ confirm = false; scope.launch {
                                        try { vm.remove(item); nav.popBackStack() }
                                        catch (e: Exception) { Toast.makeText(context, "Ошибка удаления", Toast.LENGTH_SHORT).show() }
                                    } }) { Text("Удалить") } }, dismissButton = { TextButton({ confirm = false }) { Text("Отмена") } })
                            }
                        }
                    }
                }
            }
        }
        ActionBanner(vm) { tab("library") }
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)

@Composable
private fun TemplateRow(template: Template, open: (String) -> Unit) {
    Card(onClick = { open(template.source) }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(76.dp).clip(MaterialTheme.shapes.medium)) {
                Photo(template.source, 256) { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Text(template.name, modifier = Modifier.weight(1f))
            Text("›")
        }
    }
}

@Composable
private fun Editor(image: Bitmap, draft: Draft, vm: Studio, share: (File) -> Unit) {
    val bitmap = remember(image, draft) { renderMeme(image, draft) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val status by vm.saveStatus.collectAsStateWithLifecycle()
    fun sharePng() {
        if (busy) return
        busy = true
        scope.launch(Dispatchers.Main.immediate) {
            try {
                val file = vm.export(bitmap, image, draft, false)
                share(file)
            } catch (e: Exception) { Toast.makeText(context, "Не удалось экспортировать PNG", Toast.LENGTH_LONG).show() }
            finally { busy = false }
        }
    }
    Box(Modifier.clip(MaterialTheme.shapes.medium)) { MemePreview(bitmap) }
    Label("03    ФОРМУЛА ШУТКИ")
    CaptionField("Текст сверху", draft.top) { vm.draft.value = draft.copy(top = it.take(180)) }
    CaptionField("Текст снизу", draft.bottom) { vm.draft.value = draft.copy(bottom = it.take(180)) }
    Text("Размер текста · " + (draft.size*10).toInt())
    Slider(draft.size, { vm.draft.value = draft.copy(size = it) }, valueRange = 3f..10f)
    GenerateMemeButton(enabled = !busy && status == SaveStatus.Idle) { vm.save(bitmap, image, draft) }

    TextButton({ sharePng() }, Modifier.fillMaxWidth(), enabled = !busy && status == SaveStatus.Idle) { Text("Поделиться PNG") }
}

@Composable
private fun CaptionField(label: String, value: String, onChange: (String) -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardHeight) {
        if (focused) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth().bringIntoViewRequester(requester)
        .onFocusChanged { focused = it.isFocused }, label = { Text(label) }, maxLines = 3)
}

