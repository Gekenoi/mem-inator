package com.example.memoinator_final_build

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Patterns
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@Entity(indices = [Index("nameKey", unique = true), Index("emailKey", unique = true)])
data class Account(@PrimaryKey val id: String, val name: String, val nameKey: String, val email: String,
    val emailKey: String, val hash: ByteArray, val salt: ByteArray, val algorithm: String, val rounds: Int, val avatar: String?)
data class Identity(val id: String, val name: String, val email: String, val avatar: String?)
@Entity
data class Session(@PrimaryKey val slot: Int = 1, val accountId: String)
@Dao
interface AccountsDao {
    @Query("SELECT id,name,email,avatar FROM Account JOIN Session ON Account.id=Session.accountId WHERE slot=1")
    fun active(): Flow<Identity?>
    @Query("SELECT * FROM Account WHERE nameKey=:key OR emailKey=:key LIMIT 1") suspend fun find(key: String): Account?
    @Query("SELECT * FROM Account WHERE id=(SELECT accountId FROM Session WHERE slot=1)") suspend fun current(): Account?
    @Insert suspend fun insert(account: Account)
    @Update suspend fun update(account: Account)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun login(session: Session)
    @Query("DELETE FROM Session") suspend fun logout()
    @Query("UPDATE Meme SET owner=:id WHERE owner IS NULL") suspend fun claimArchive(id: String)
}

val accountsMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Meme ADD COLUMN owner TEXT")
        db.execSQL("CREATE TABLE Account (id TEXT NOT NULL PRIMARY KEY,name TEXT NOT NULL,nameKey TEXT NOT NULL,email TEXT NOT NULL,emailKey TEXT NOT NULL,hash BLOB NOT NULL,salt BLOB NOT NULL,algorithm TEXT NOT NULL,rounds INTEGER NOT NULL,avatar TEXT)")
        db.execSQL("CREATE UNIQUE INDEX index_Account_nameKey ON Account(nameKey)")
        db.execSQL("CREATE UNIQUE INDEX index_Account_emailKey ON Account(emailKey)")
        db.execSQL("CREATE TABLE Session (slot INTEGER NOT NULL PRIMARY KEY,accountId TEXT NOT NULL)")
    }
}

enum class AccountAction { Login, Register, Name, Email, Password }
data class Input(val name: String = "", val email: String = "", val current: String = "", val password: String = "", val confirmation: String = "")
class Invalid(val errors: Map<String,String>) : Exception()

class Accounts(private val db: LabDatabase, private val context: Context) {
    private val dao = db.accounts()
    val active = dao.active()
    private fun derive(password: String, salt: ByteArray, algorithm: String, rounds: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, rounds, 256)
        return try { SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded } finally { spec.clearPassword() }
    }
    private fun Account.matches(password: String) = password.isNotEmpty() && MessageDigest.isEqual(hash, derive(password, salt, algorithm, rounds))
    private fun Account.password(value: String): Account {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val modern = Build.VERSION.SDK_INT >= 26
        val algorithm = if (modern) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val rounds = if (modern) 600000 else 1300000
        return copy(hash = derive(value, salt, algorithm, rounds), salt = salt, algorithm = algorithm, rounds = rounds)
    }
    suspend fun submit(action: AccountAction, input: Input) = db.withTransaction {
        val name = input.name.trim()
        val email = input.email.trim()
        val nameKey = name.lowercase(Locale.ROOT)
        val emailKey = email.lowercase(Locale.ROOT)
        if (action == AccountAction.Login) {
            val account = dao.find(nameKey)
            if (account == null || !account.matches(input.current)) throw Invalid(mapOf("current" to "Неверный логин или пароль"))
            dao.login(Session(accountId = account.id))
            return@withTransaction
        }
        val register = action == AccountAction.Register
        val account = if (register) null else requireNotNull(dao.current())
        val errors = mutableMapOf<String,String>()
        suspend fun occupied(key: String) = dao.find(key)?.let { it.id != account?.id } == true
        if (register || action == AccountAction.Name) {
            if (name.isEmpty()) errors["name"] = "Введите имя пользователя"
            else if (occupied(nameKey) || nameKey == (account?.emailKey ?: emailKey)) errors["name"] = "Этот идентификатор уже используется"
        }
        if (register || action == AccountAction.Email) {
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) errors["email"] = "Введите корректный email"
            else if (occupied(emailKey) || emailKey == (account?.nameKey ?: nameKey)) errors["email"] = "Этот идентификатор уже используется"
        }
        if (register || action == AccountAction.Password) {
            if (input.password.length < 8 || !input.password.any(Char::isLetter) || !input.password.any(Char::isDigit))
                errors["password"] = "Минимум 8 символов, буквы и цифры"
            if (input.password != input.confirmation) errors["confirmation"] = "Пароли не совпадают"
        }
        if (account != null && action != AccountAction.Name && !account.matches(input.current)) errors["current"] = "Неверный текущий пароль"
        if (errors.isNotEmpty()) throw Invalid(errors)
        if (register) {
            val id = UUID.randomUUID().toString()
            dao.insert(Account(id,name,nameKey,email,emailKey,byteArrayOf(),byteArrayOf(),"",0,null).password(input.password))
            dao.claimArchive(id)
            db.awards().existing(id).forEach { db.awards().record(id,"save",it.id,it.created) }
            dao.login(Session(accountId = id))
        } else {
            val old = requireNotNull(account)
            dao.update(when(action) {
                AccountAction.Name -> old.copy(name = name,nameKey = nameKey)
                AccountAction.Email -> old.copy(email = email,emailKey = emailKey)
                AccountAction.Password -> old.password(input.password)
                else -> error("Недопустимое действие")
            })
        }
    }

    suspend fun picture(uri: Uri) {
        val account = requireNotNull(dao.current())
        val image = loadImage(context, uri.toString(), 1024)
        val dir = File(context.filesDir,"avatars").apply { mkdirs() }
        val out = File(dir, UUID.randomUUID().toString()+".png")
        try {
            out.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
            db.withTransaction {
                dao.update(account.copy(avatar = out.absolutePath))
                db.awards().record(account.id,"avatar",account.id)
            }
        } catch (e: Exception) { out.delete(); throw e }
        account.avatar?.let { File(it).delete() }
    }
    suspend fun logout() = dao.logout()
}


