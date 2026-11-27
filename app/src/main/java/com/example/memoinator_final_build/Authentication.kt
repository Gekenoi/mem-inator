package com.example.memoinator_final_build

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

data class FormState(val busy: Boolean = false, val errors: Map<String,String> = emptyMap(), val message: String = "")
data class SessionState(val loading: Boolean = true, val user: Identity? = null)

@Composable
fun Authentication(vm: Studio) {
    var register by remember { mutableStateOf(false) }
    val state by vm.form.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Мем-инатор", style = MaterialTheme.typography.headlineLarge)
        Text("Аккаунт на этом устройстве", color = MaterialTheme.colorScheme.secondary)
        TabRow(if (register) 1 else 0) {
            listOf("Вход","Регистрация").forEachIndexed { i,label ->
                Tab(selected = register == (i == 1), enabled = !state.busy, onClick = { register = i == 1; vm.clearFeedback() }, text = { Text(label) })
            }
        }
        key(register) { AccountForm(vm, if (register) AccountAction.Register else AccountAction.Login, null) }
    }
}

@Composable
private fun AccountForm(vm: Studio, action: AccountAction, user: Identity?) {
    val state by vm.form.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf(Input(name = user?.name.orEmpty(), email = user?.email.orEmpty())) }
    val register = action == AccountAction.Register
    val login = action == AccountAction.Login
    val fields = buildList {
        if (register || login || action == AccountAction.Name) add("name" to if (login) "Email или имя пользователя" else "Имя пользователя")
        if (register || action == AccountAction.Email) add("email" to "Email")
        if (login || action == AccountAction.Password || action == AccountAction.Email) add("current" to if (login) "Пароль" else "Текущий пароль")
        if (register || action == AccountAction.Password) {
            add("password" to if (register) "Пароль" else "Новый пароль")
            add("confirmation" to "Повторите пароль")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((id,label) in fields) key(id) {
            var visible by remember { mutableStateOf(false) }
            val secret = id in listOf("current","password","confirmation")
            val error = state.errors[id]
            val hint = error ?: if (id == "password") "Минимум 8 символов, буквы и цифры" else null
            OutlinedTextField(value = when(id) {
                "name" -> input.name
                "email" -> input.email
                "current" -> input.current
                "password" -> input.password
                else -> input.confirmation
            }, onValueChange = {
                vm.clearFeedback()
                input = when(id) {
                    "name" -> input.copy(name = it)
                    "email" -> input.copy(email = it)
                    "current" -> input.copy(current = it)
                    "password" -> input.copy(password = it)
                    else -> input.copy(confirmation = it)
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !state.busy, singleLine = true, label = { Text(label) },
                isError = error != null, supportingText = hint?.let { { Text(it) } },
                visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = when {
                    secret -> KeyboardType.Password
                    id == "email" -> KeyboardType.Email
                    else -> KeyboardType.Text
                }), trailingIcon = if (secret) { { TextButton({ visible = !visible }) { Text(if (visible) "Скрыть" else "Показать") } } } else null)
        }
        Button(onClick = {
            val submitted = input
            vm.accountOperation(if (login || register) "" else "Изменения сохранены") { submit(action,submitted) }
        }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
            Text(when { register -> "Зарегистрироваться"; login -> "Войти"; else -> "Сохранить" })
        }
        state.errors["form"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
fun Security(vm: Studio, user: Identity) {
    var editing by remember { mutableStateOf<AccountAction?>(null) }
    val state by vm.form.collectAsStateWithLifecycle()
    LaunchedEffect(state.message) { if (state.message.isNotEmpty()) editing = null }
    Text("Настройки безопасности", style = MaterialTheme.typography.titleLarge)
    for ((action,label) in listOf(AccountAction.Name to "Изменить имя",AccountAction.Email to "Изменить email",AccountAction.Password to "Изменить пароль")) {
        OutlinedButton({ vm.clearFeedback(); editing = action }, Modifier.fillMaxWidth(), enabled = !state.busy) { Text(label) }
        if (editing == action) key(action) {
            AccountForm(vm,action,user)
            TextButton({ editing = null; vm.clearFeedback() }, enabled = !state.busy) { Text("Отмена") }
        }
    }

    if (editing == null) state.errors["form"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    var confirm by remember { mutableStateOf(false) }
    TextButton({ confirm = true }, enabled = !state.busy) { Text("Выйти") }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Вы точно хотите выйти из аккаунта?") },
        dismissButton = { TextButton({ confirm = false }) { Text("Отмена") } },
        confirmButton = { TextButton({ confirm = false; vm.accountOperation { logout(); vm.banner.value = null; vm.draft.value = Draft() } }) { Text("Выйти") } })
}


