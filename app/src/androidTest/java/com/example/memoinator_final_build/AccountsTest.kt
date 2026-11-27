package com.example.memoinator_final_build

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class AccountsTest {
    @Test fun migratedArchiveAndAccountLifecycle() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val filename = UUID.randomUUID().toString()
        context.openOrCreateDatabase(filename,Context.MODE_PRIVATE,null).use {
            it.execSQL("CREATE TABLE Meme (id TEXT PRIMARY KEY NOT NULL,title TEXT NOT NULL,created INTEGER NOT NULL)")
            it.execSQL("INSERT INTO Meme VALUES ('legacy','До обновления',1)")
            it.version = 1
        }
        fun database() = Room.databaseBuilder(context,LabDatabase::class.java,filename).addMigrations(accountsMigration, archiveMigration, awardMigration).build()
        var db = database()
        val picture = File(context.cacheDir,filename+".png")
        val legacy = File(File(context.filesDir,"memes").apply { mkdirs() },"legacy.png")
        try {
            Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888).let { bitmap ->
                for (file in listOf(picture,legacy)) file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            }
            var accounts = Accounts(db,context)
            val password = "Пароль123"
            val registration = Input("  Rosa  ","  a@example.ru ",password = password,confirmation = password)
            accounts.submit(AccountAction.Register,registration)
            assertEquals("Rosa",accounts.active.first()?.name)
            val meme = db.archive().watch().first().single()
            assertEquals("legacy",meme.id)
            assertFalse(meme.favorite)
            assertNull(meme.revision)
            db.archive().toggle(meme.id)
            assertEquals(32,loadImage(context,Uri.fromFile(legacy).toString(),1024).width)
            accounts.picture(Uri.fromFile(picture))
            val original = db.accounts().current()!!
            val awards = db.awards()
            for (n in 1..24) awards.record(original.id,"save","новый-$n")
            for (n in 1..5) awards.record(original.id,"favorite","новый-$n")
            for (kind in listOf("edit","template","photo")) awards.record(original.id,kind,"новый-1")
            val unlocked = awards.earned(original.id).first()
            assertEquals(Award.entries.size,unlocked.size)
            awards.record(original.id,"save","новый-1")
            assertEquals(25,awards.count(original.id,"save"))
            db.close()
            db = database()
            assertEquals(unlocked,db.awards().earned(original.id).first())
            accounts = Accounts(db,context)
            assertEquals(original.id,accounts.active.first()?.id)
            assertTrue(db.awards().earned(original.id).first().any { it.code == Award.Portrait.name })
            assertTrue(db.archive().watch().first().single().favorite)
            assertEquals(32,loadImage(context,Uri.fromFile(File(accounts.active.first()!!.avatar!!)).toString(),1024).width)
            suspend fun rejected(action: AccountAction,input: Input, field: String) {
                try { accounts.submit(action,input); fail("Ожидалась ошибка") } catch(e: Invalid) { assertTrue(field in e.errors) }
            }
            accounts.logout()
            assertNull(accounts.active.first())
            rejected(AccountAction.Login,Input(name="rosa",current="Ошибка"),"current")
            for (id in listOf("ROSA","A@EXAMPLE.RU")) {
                accounts.submit(AccountAction.Login,Input(name=id,current=password))
                accounts.logout()
            }
            rejected(AccountAction.Register,registration.copy(name="ROSA"),"name")
            rejected(AccountAction.Register,registration.copy(name="Другой",email="A@EXAMPLE.RU"),"email")
            accounts.submit(AccountAction.Login,Input(name="rosa",current=password))
            accounts.submit(AccountAction.Name,Input(name=" Луна "))
            rejected(AccountAction.Email,Input(email="new@example.ru"),"current")
            accounts.submit(AccountAction.Email,Input(email="new@example.ru",current=password))
            val fresh="Новый12345"
            accounts.submit(AccountAction.Password,Input(current=password,password=fresh,confirmation=fresh))
            assertFalse(original.salt.contentEquals(db.accounts().current()!!.salt))
            accounts.logout()
            rejected(AccountAction.Login,Input(name="new@example.ru",current=password),"current")
            rejected(AccountAction.Login,Input(name="a@example.ru",current=fresh),"current")
            accounts.submit(AccountAction.Login,Input(name="NEW@example.ru",current=fresh))
            assertEquals("Луна",accounts.active.first()?.name)
            File(original.avatar!!).delete()
            accounts.logout()
            accounts.submit(AccountAction.Register,registration.copy(name="Другой"))
            assertTrue(db.archive().watch().first().isEmpty())
        } finally { db.close(); context.deleteDatabase(filename); picture.delete(); legacy.delete() }
        Unit
    }
}



