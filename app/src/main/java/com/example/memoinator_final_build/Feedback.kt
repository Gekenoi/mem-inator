package com.example.memoinator_final_build

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ActionBanner(vm: Studio, openLibrary: () -> Unit) {
    val notice by vm.banner.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        delay(10000)
        vm.banner.compareAndSet(current,null)
    }
    AnimatedVisibility(notice != null, enter = slideInVertically { -it }, exit = slideOutVertically { -it }) {
        Surface(Modifier.statusBarsPadding().padding(10.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.medium, tonalElevation = 8.dp, shadowElevation = 4.dp) {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(notice?.text.orEmpty(),Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                if (notice?.opensLibrary == true) TextButton({
                    vm.banner.value = null
                    openLibrary()
                }) { Text("Перейти") }
                TextButton({ vm.banner.value = null }) { Text("Закрыть") }
            }
        }
    }
}

@Composable
fun AwardScreen(earned:List<Unlock>,back:()->Unit) {
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(back) { Text("‹   Назад") }; Text("Достижения",style = MaterialTheme.typography.headlineLarge) }
        items(Award.entries.toList()) { award ->
            val unlock = earned.find { it.code == award.name }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(award.title,style = MaterialTheme.typography.titleMedium)
                    Text(award.condition)
                    Text(if (unlock == null) "Не получено" else "Получено " + SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(Date(unlock.time)),
                        color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

