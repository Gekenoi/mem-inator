package com.example.memoinator_final_build

import android.app.Application
import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.util.UUID

@Entity
data class Meme(@PrimaryKey val id: String, val title: String, val created: Long, val owner: String? = null,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false, val revision: String? = null,
    val top: String? = null, val bottom: String? = null, val textSize: Float? = null)
@Dao
interface Archive {
    @Query("SELECT * FROM Meme WHERE owner=(SELECT accountId FROM Session WHERE slot=1) ORDER BY created DESC") fun watch(): Flow<List<Meme>>
    @Insert suspend fun insert(item: Meme)
    @Query("UPDATE Meme SET favorite = NOT favorite WHERE id=:id AND owner=(SELECT accountId FROM Session WHERE slot=1)") suspend fun toggle(id: String)
    @Query("SELECT * FROM Meme WHERE id=:id AND owner=(SELECT accountId FROM Session WHERE slot=1)") suspend fun owned(id: String): Meme?
    @Update suspend fun update(item: Meme)
    @Delete suspend fun delete(item: Meme)
}
@Database(entities = [Meme::class, Account::class, Session::class, LabEvent::class, Unlock::class], version = 4, exportSchema = false)
abstract class LabDatabase : RoomDatabase() { abstract fun awards(): AwardsDao; abstract fun accounts(): AccountsDao; abstract fun archive(): Archive }

data class Template(val name: String, val source: String)
val bundled = listOf(Template("Кот в фокусе", "mono"), Template("Рыжий наблюдатель", "cat"))
data class Catalog(val templates: List<Template> = emptyList(), val loading: Boolean = true, val failed: Boolean = false)
data class Draft(val source: String = "mono", val top: String = "КОГДА ДЕДЛАЙН ЗАВТРА", val bottom: String = "А ТЫ ТОЛЬКО ОТКРЫЛ ФАЙЛ", val size: Float = 6f, val editing: String? = null)

private fun connection(url: String) = URL(url).openConnection().apply {
    connectTimeout = 7000
    readTimeout = 10000
}

data class Notice(val text: String, val opensLibrary: Boolean, val id: UUID = UUID.randomUUID())
enum class SaveStatus { Idle, Saving, Saved }

class Studio(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, LabDatabase::class.java, "lab.db").addMigrations(accountsMigration, archiveMigration, awardMigration).build()
    private val archive = db.archive()
    val banner = MutableStateFlow<Notice?>(null)
    fun notifyUser(message: String, opensLibrary: Boolean = false) { banner.value = Notice(message, opensLibrary) }
    val saveStatus = MutableStateFlow(SaveStatus.Idle)
    fun save(bitmap: Bitmap, original: Bitmap, draft: Draft) {
        if (!saveStatus.compareAndSet(SaveStatus.Idle, SaveStatus.Saving)) return
        viewModelScope.launch {
            try {
                export(bitmap, original, draft, true)
                saveStatus.value = SaveStatus.Saved
            } catch (e: Exception) {
                saveStatus.value = SaveStatus.Idle
                notifyUser("Не удалось сохранить мем. Попробуйте ещё раз.")
            }
        }
    }
    fun earned(owner:String) = db.awards().earned(owner)
    val accounts = Accounts(db, app)
    val session = accounts.active.map { SessionState(false, it) }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionState())
    val form = MutableStateFlow(FormState())
    fun clearFeedback() { if (!form.value.busy) form.value = FormState() }
    fun accountOperation(message: String = "", work: suspend Accounts.() -> Unit) {
        if (form.value.busy) return
        form.value = FormState(busy = true)
        viewModelScope.launch {
            form.value = try {
                withContext(Dispatchers.IO) { accounts.work() }
                if (message.isNotEmpty()) notifyUser(message)
                FormState(message = message)
            } catch (e: Invalid) { FormState(errors = e.errors) }
            catch (e: Exception) { FormState(errors = mapOf("form" to "Не удалось выполнить действие. Попробуйте ещё раз.")) }
        }
    }
    val memes = archive.watch().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val catalog = MutableStateFlow(Catalog())
    val draft = MutableStateFlow(Draft())
    private val writes = Mutex()
    private val directory = File(app.filesDir, "memes").apply { mkdirs() }
    fun file(item: Meme) = File(directory, (item.revision ?: item.id) + ".png")
    private val sources = File(app.filesDir, "sources").apply { mkdirs() }
    fun editableDraft(item: Meme): Draft? {
        val revision = item.revision ?: return null
        return Draft(Uri.fromFile(File(sources,"$revision.png")).toString(), item.top.orEmpty(), item.bottom.orEmpty(), item.textSize ?: 6f, item.id)
    }
    suspend fun favorite(id: String) = writes.withLock { db.withTransaction {
        archive.toggle(id)
        val meme = requireNotNull(archive.owned(id))
        if (meme.favorite) db.awards().record(requireNotNull(meme.owner),"favorite",id)
    } }
    init { refresh() }

    fun refresh() {
        catalog.value = Catalog()
        viewModelScope.launch(Dispatchers.IO) {
            catalog.value = try {
                val response = connection("https://api.imgflip.com/get_memes").getInputStream().bufferedReader().use { JSONObject(it.readText()) }
                check(response.getBoolean("success"))
                val rows = response.getJSONObject("data").getJSONArray("memes")
                Catalog(List(rows.length()) { rows.getJSONObject(it) }.filter { it.optString("url").startsWith("https://i.imgflip.com/") }
                    .map { Template(it.getString("name"), it.getString("url")) }, loading = false)
            } catch (e: Exception) { Catalog(loading = false, failed = true) }
        }
    }

    suspend fun export(bitmap: Bitmap, original: Bitmap, draft: Draft, save: Boolean): File = withContext(Dispatchers.IO) {
        writes.withLock {
            val id = UUID.randomUUID().toString()
            val source = File(sources, "$id.png")
            val out = if (save) File(directory, "$id.png") else File(File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }, "$id.png")
            try {
                out.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                if (save) {
                    source.outputStream().use { check(original.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    val old = draft.editing?.let { requireNotNull(archive.owned(it)) }
                    val row = (old ?: Meme(id, "", System.currentTimeMillis(), requireNotNull(session.value.user).id)).copy(
                        title = draft.top.ifBlank { draft.bottom }, revision = id, top = draft.top, bottom = draft.bottom, textSize = draft.size)
                    db.withTransaction {
                        if (old == null) archive.insert(row) else archive.update(row)
                        val owner = requireNotNull(row.owner)
                        db.awards().record(owner, if (old == null) "save" else "edit", row.id)
                        when {
                            draft.source.startsWith("content:") -> db.awards().record(owner,"photo",row.id)
                            draft.source.startsWith("https:") || bundled.any { it.source == draft.source } -> db.awards().record(owner,"template",row.id)
                        }
                    }
                    if (old != null) {
                        this@Studio.draft.update { current ->
                            if (current.editing == old.id && current.source == draft.source)
                                current.copy(source = Uri.fromFile(source).toString()) else current
                        }
                        file(old).delete()
                        old.revision?.let { File(sources, "$it.png").delete() }
                    }

                }
                out
            } catch (e: Exception) { out.delete(); source.delete(); throw e }
        }
    }

    suspend fun remove(meme: Meme) = withContext(Dispatchers.IO) {
        writes.withLock {
            val image = file(meme)
            val trash = File(directory, meme.id + ".tmp")
            if (image.exists()) check(image.renameTo(trash))
            try { archive.delete(meme) } catch (e: Exception) { trash.renameTo(image); throw e }
            meme.revision?.let {
                val original = File(sources,"$it.png")
                check(!original.exists() || original.delete())
            }
            check(!trash.exists() || trash.delete())
            notifyUser("Мем удалён")
        }
    }
}

fun loadImage(context: Context, source: String, limit: Int): Bitmap {
    fun stream() = when {
        source == "cat" || source == "mono" -> context.resources.openRawResource(R.raw.cat)
        source.startsWith("https://i.imgflip.com/") -> connection(source).getInputStream()
        else -> requireNotNull(context.contentResolver.openInputStream(Uri.parse(source)))
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    stream().use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth > 0 && options.outHeight > 0)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > limit) options.inSampleSize *= 2
    val bitmap = stream().use { requireNotNull(BitmapFactory.decodeStream(it, null, options)) }
    if (source != "mono") return bitmap
    return Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
        Canvas(it).drawBitmap(bitmap, 0f, 0f, paint)
    }
}








