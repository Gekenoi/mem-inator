package com.example.memoinator_final_build

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class AuthenticationUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun registerRestoreEditAndLogin() {
        val name = "Тест" + System.currentTimeMillis()
        val email = "u" + System.currentTimeMillis() + "@example.ru"
        val password = "Пример123"
        fun button(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()
        fun field(index: Int, text: String) = ui.onAllNodes(hasSetTextAction())[index].performScrollTo().performTextReplacement(text)
        fun waitFor(label: String) = ui.waitUntil(45000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        waitFor("Регистрация")
        button("Регистрация")
        field(0,name); field(1,email); field(2,password); field(3,password)
        button("Зарегистрироваться")
        waitFor("Привет, $name!")

        button("ϟ    Сгенерировать мем")
        waitFor("Поделиться PNG")
        ui.onNodeWithText("Сохранить в Мои мемы").assertDoesNotExist()
        field(0,"Архивная шутка"); field(1,"Вторая строка")
        val sources = java.io.File(ui.activity.filesDir,"sources")
        val backup = java.io.File(ui.activity.filesDir,"sources-"+System.nanoTime())
        check(sources.renameTo(backup))
        try {
            check(sources.createNewFile())
            button("ϟ    Сгенерировать мем")
            waitFor("Не удалось сохранить мем. Попробуйте ещё раз.")
            ui.onNodeWithText("Архивная шутка").assertExists()
            ui.onNodeWithText("Вторая строка").assertExists()
            ui.onNodeWithText("Закрыть").performClick()
        } finally { check(sources.delete()); check(backup.renameTo(sources)) }
        button("ϟ    Сгенерировать мем")
        waitFor("Мем сохранён в «Моих мемах»")
        ui.mainClock.advanceTimeBy(10200)
        ui.waitUntil(15000) { ui.onAllNodesWithText("Мем сохранён в «Моих мемах»").fetchSemanticsNodes().isEmpty() }
        waitFor("Привет, $name!")
        ui.onNodeWithText("Текст сверху").assertDoesNotExist()
        ui.onNodeWithText("Мои мемы").performClick()
        waitFor("Архивная шутка")
        ui.onNodeWithText("Недавние").performClick()
        waitFor("Архивная шутка")
        ui.onNodeWithText("Избранное").performClick()
        waitFor("По вашему запросу мемов нет")
        ui.onNodeWithText("Все").performClick()
        ui.onNodeWithContentDescription("Добавить в избранное").performClick()
        ui.onNodeWithText("Избранное").performClick()
        waitFor("Архивная шутка")
        val search = ui.onNode(hasSetTextAction())
        search.performTextReplacement("аРхИв")
        waitFor("Архивная шутка")
        search.performTextReplacement("несовпадение")
        waitFor("По вашему запросу мемов нет")
        val date = java.text.SimpleDateFormat("dd.MM.yyyy",java.util.Locale.ROOT).format(java.util.Date())
        search.performTextReplacement(date.substring(0,5))
        waitFor("Архивная шутка")
        search.performTextReplacement("Архивная")
        ui.onNodeWithContentDescription("Действия с мемом").performClick()
        ui.onNodeWithText("Поделиться").performClick()
        val device = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        ui.waitUntil(15000) { device.rootInActiveWindow?.packageName?.toString()?.contains("intentresolver") == true }
        device.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        ui.onNodeWithContentDescription("Действия с мемом").performClick()
        ui.onNodeWithText("Редактировать").performClick()
        waitFor("Вторая строка")
        field(0,"Изменённая шутка")
        button("ϟ    Сгенерировать мем")
        waitFor("Мем сохранён в «Моих мемах»")
        waitFor("Привет, $name!")
        ui.onNodeWithText("Перейти").performClick()
        ui.onNodeWithText("Все").assertIsSelected()
        ui.onNodeWithText("Перейти").assertDoesNotExist()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("Привет, $name!")
        ui.onNodeWithText("Мои мемы").performClick()
        waitFor("Изменённая шутка")
        ui.onNodeWithContentDescription("Убрать из избранного").assertExists()
        ui.onNodeWithContentDescription("Действия с мемом").performClick()
        ui.onNodeWithText("Удалить").performClick()
        ui.onNodeWithText("Удалить").performClick()
        waitFor("Мем удалён")
        ui.onNodeWithText("Закрыть").performClick()
        waitFor("Здесь появятся сохранённые мемы.")
        ui.onNodeWithText("Главная").performClick()
        ui.activityRule.scenario.recreate()
        waitFor("Привет, $name!")
        ui.onNodeWithText("Профиль").performClick()
        button("ДОСТИЖЕНИЯ")
        waitFor("Первый эксперимент")
        ui.onNodeWithText("‹   Назад").performClick()
        ui.waitUntil(15000) { ui.onAllNodesWithContentDescription("Изменить фото профиля").fetchSemanticsNodes().isNotEmpty() }
        val sample = addTestPhoto()
        ui.onNodeWithContentDescription("Изменить фото профиля").performScrollTo().performClick()
        try { pickTestPhoto(); waitFor("Фото профиля обновлено") } finally { ui.activity.contentResolver.delete(sample,null,null) }
        ui.activityRule.scenario.recreate()
        ui.waitUntil(15000) { ui.onAllNodesWithContentDescription("Фото профиля").fetchSemanticsNodes().isNotEmpty() }
        button("Изменить имя")
        field(0,name+"Я"); button("Сохранить")
        waitFor("Изменения сохранены")
        ui.onNodeWithText("Закрыть").performClick()
        button("Изменить email")
        field(0,"new"+email); field(1,password); button("Сохранить")
        waitFor("Изменения сохранены")
        ui.onNodeWithText("Закрыть").performClick()
        button("Изменить пароль")
        field(0,password); field(1,password+"1"); field(2,password+"1"); button("Сохранить")
        waitFor("Изменения сохранены")
        ui.onNodeWithText("Закрыть").performClick()
        button("Выйти")
        ui.onNodeWithText("Отмена").performClick()
        button("Выйти")
        ui.onAllNodesWithText("Выйти").onLast().performClick()
        waitFor("Войти")
        field(0,"new"+email); field(1,"Ошибка123")
        button("Показать")
        ui.onNodeWithText("Скрыть").assertExists()
        ui.onNodeWithText("Ошибка123").assertExists()
        button("Скрыть"); button("Войти")
        waitFor("Неверный логин или пароль")
        field(1,password+"1"); button("Войти")
        waitFor("Привет, ${name}Я!")
        ui.onNodeWithText("Профиль").performClick()
        button("Выйти")
        ui.onNodeWithText("Отмена").performClick()
        button("Выйти")
        ui.onAllNodesWithText("Выйти").onLast().performClick()
        waitFor("Войти")
        field(0,name+"Я"); field(1,password+"1"); button("Войти")
        waitFor("Привет, ${name}Я!")
        ui.onNodeWithText("Профиль").performClick()
        button("Выйти")
        ui.onNodeWithText("Отмена").performClick()
        button("Выйти")
        ui.onAllNodesWithText("Выйти").onLast().performClick()
        waitFor("Войти")
    }

    private fun addTestPhoto(): android.net.Uri {
        val resolver = ui.activity.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "Мем-инатор-тест.jpg")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        val uri = requireNotNull(resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
        resolver.openOutputStream(uri)!!.use { out -> ui.activity.resources.openRawResource(R.raw.cat).use { it.copyTo(out) } }
        return uri
    }
    private fun pickTestPhoto() {
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        fun walk(root: android.view.accessibility.AccessibilityNodeInfo): Sequence<android.view.accessibility.AccessibilityNodeInfo> = sequence {
            yield(root)
            for (i in 0 until root.childCount) root.getChild(i)?.let { yieldAll(walk(it)) }
        }
        fun click(match: (android.view.accessibility.AccessibilityNodeInfo) -> Boolean) {
            ui.waitUntil(20000) {
                var node = automation.rootInActiveWindow?.let { walk(it).firstOrNull(match) }
                while (node != null && !node.isClickable) node = node.parent
                node?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true
            }
        }
        click { it.contentDescription?.toString()?.contains("Photo taken",ignoreCase = true) == true }
        click { it.text?.toString() == "Done" }
    }
}









