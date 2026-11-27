package com.example.memoinator_final_build

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.semantics.*
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
fun LabIcon(name: String) {
    val id = when (name) {
        "person" -> R.drawable.lab_person
        "grid" -> R.drawable.lab_grid
        else -> R.drawable.lab_home
    }
    Icon(painterResource(id), null, Modifier.size(24.dp))
}

@Composable
fun LabHeader(route: String, title: String) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(36.dp).background(colors.primaryContainer, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_laser_placeholder), null, tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                if (route != "home") Eyebrow(if (route == "library") "Архив экспериментов" else "Личное дело")
                Text(if (route == "home") "Мем-инатор" else title, fontSize = if (route == "home") 24.sp else 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black)
            }
            val pulse by rememberInfiniteTransition(label = "Статус").animateFloat(initialValue = 1f, targetValue = .45f,
                animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "Свечение")
            Box(Modifier.size(6.dp).alpha(pulse).background(colors.secondary, CircleShape))
            Text("Лаборатория активна", Modifier.widthIn(max = 98.dp), fontSize = 10.sp, lineHeight = 13.sp, color = colors.onSurface)
        }
        HorizontalDivider(color = colors.outline.copy(alpha = .28f))
    }
}

@Composable
private fun Eyebrow(text: String) = Text(text.uppercase(), color = MaterialTheme.colorScheme.secondary,
    fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = .6.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
    }
}

@Composable
fun ProfileScreen(count: Int, favorites: Int, dark: Boolean, changeTheme: (Boolean) -> Unit, vm: Studio, user: Identity, earned:List<Unlock>, openAwards:()->Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.accountOperation("Фото профиля обновлено") { picture(uri) }
    }
    val state by vm.form.collectAsStateWithLifecycle()
    var info by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(82.dp).clip(RoundedCornerShape(26.dp)).clickable(enabled = !state.busy, role = Role.Button, onClickLabel = "Изменить фото профиля") {
                vm.clearFeedback()
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }.semantics { contentDescription = "Изменить фото профиля" }.background(Brush.verticalGradient(listOf(colors.primaryContainer, colors.surface)), RoundedCornerShape(26.dp))
                .border(1.dp, colors.primary, RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) {
                val path = user.avatar
                if (path == null) LabIcon("person") else Photo(android.net.Uri.fromFile(java.io.File(path)).toString(), 256) {
                    Image(it.asImageBitmap(), "Фото профиля", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
            }
            Column {
                Eyebrow("Изобретатель")
                Text(user.name, fontSize = 23.sp, lineHeight = 23.sp, fontWeight = FontWeight.Black)
                Text(user.email, style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f)) { LabIcon("grid"); Text(count.toString(), style = MaterialTheme.typography.headlineMedium); Text("Мемов в архиве", style = MaterialTheme.typography.titleSmall) }
            Panel(Modifier.weight(1f)) { Text("♡", color = colors.primary, fontSize = 20.sp); Text(favorites.toString(), style = MaterialTheme.typography.headlineMedium); Text("Избранное", style = MaterialTheme.typography.titleSmall) }
        }
        Panel(Modifier.fillMaxWidth().clickable(onClickLabel = "Открыть достижения", onClick = openAwards)) {
            Text("ДОСТИЖЕНИЯ", style = MaterialTheme.typography.titleSmall, color = colors.secondary)
            Text(earned.firstOrNull()?.let { Award.valueOf(it.code).title } ?: "У вас пока нет достижений в лаборатории", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Eyebrow("Параметры")
        Text("Настройки лаборатории", style = MaterialTheme.typography.titleLarge)
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Тема оформления"); Text(if (dark) "Тёмная лаборатория" else "Светлая лаборатория", fontSize = 12.sp) }
                Switch(dark, changeTheme)
            }
            HorizontalDivider()
            listOf("Качество сохранения" to "PNG · ширина 1024 пикселя", "О приложении" to "Мем-инатор · версия 1.0").forEach { (label, detail) ->
                Row(Modifier.fillMaxWidth().clickable { info = detail }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(label); Text(detail, fontSize = 12.sp) }; Text("›")
                }
            }
        }
        Security(vm,user)
    }
    info?.let { AlertDialog(onDismissRequest = { info = null }, text = { Text(it) }, confirmButton = { TextButton({ info = null }) { Text("Закрыть") } }) }
}





