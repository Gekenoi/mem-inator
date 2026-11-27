package com.example.memoinator_final_build

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class Award(val title: String, val condition: String, val event: String, val threshold: Int = 1) {
    First("Первый эксперимент","Сохранить первый мем","save"),
    Series("Серия опытов","Сохранить 5 мемов","save",5),
    Senior("Старший лаборант","Сохранить 10 мемов","save",10),
    Chief("Главный мемолог","Сохранить 25 мемов","save",25),
    Favorite("Любимый образец","Добавить мем в избранное","favorite"),
    Collector("Коллекционер","Добавить 5 разных мемов в избранное","favorite",5),
    Photo("Свой материал","Сохранить мем из своего фото","photo"),
    Template("По протоколу","Сохранить мем по шаблону каталога","template"),
    Portrait("Портрет исследователя","Установить фото профиля","avatar"),
    Edit("Работа над ошибками","Сохранить изменения в существующем меме","edit")
}
@Entity(primaryKeys = ["owner","kind","subject"])
data class LabEvent(val owner:String,val kind:String,val subject:String,val time:Long)
@Entity(primaryKeys = ["owner","code"])
data class Unlock(val owner:String,val code:String,val time:Long)
@Dao
interface AwardsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(event: LabEvent):Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun earn(unlock: Unlock)
    @Query("SELECT COUNT(*) FROM LabEvent WHERE owner=:owner AND kind=:kind") suspend fun count(owner:String,kind:String):Int
    @Query("SELECT * FROM Unlock WHERE owner=:owner ORDER BY time DESC, rowid DESC") fun earned(owner:String):Flow<List<Unlock>>
    @Query("SELECT * FROM Meme WHERE owner=:owner ORDER BY created") suspend fun existing(owner:String):List<Meme>
    @Transaction suspend fun record(owner:String,kind:String,subject:String,time:Long = System.currentTimeMillis()) {
        if (add(LabEvent(owner,kind,subject,time)) == -1L) return
        val total = count(owner,kind)
        Award.entries.filter { it.event == kind && it.threshold <= total }.forEach { earn(Unlock(owner,it.name,time)) }
    }
}

val awardMigration = object: Migration(3,4) {
    override fun migrate(db:SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE LabEvent(owner TEXT NOT NULL,kind TEXT NOT NULL,subject TEXT NOT NULL,time INTEGER NOT NULL,PRIMARY KEY(owner,kind,subject))")
        db.execSQL("CREATE TABLE Unlock(owner TEXT NOT NULL,code TEXT NOT NULL,time INTEGER NOT NULL,PRIMARY KEY(owner,code))")
        val now = System.currentTimeMillis()
        db.execSQL("INSERT INTO LabEvent SELECT owner,'save',id,created FROM Meme WHERE owner IS NOT NULL")
        db.execSQL("INSERT INTO LabEvent SELECT owner,'favorite',id,$now FROM Meme WHERE owner IS NOT NULL AND favorite=1")
        db.execSQL("INSERT INTO LabEvent SELECT owner,'edit',id,$now FROM Meme WHERE owner IS NOT NULL AND revision<>id")
        db.execSQL("INSERT INTO LabEvent SELECT id,'avatar',id,$now FROM Account WHERE avatar IS NOT NULL")
        for (award in Award.entries) {
            db.execSQL("""INSERT INTO Unlock SELECT id,?,
                (SELECT time FROM LabEvent WHERE owner=Account.id AND kind=? ORDER BY time,subject LIMIT 1 OFFSET ?)
                FROM Account WHERE (SELECT COUNT(*) FROM LabEvent WHERE owner=Account.id AND kind=?) >= ?""",
                arrayOf<Any>(award.name,award.event,award.threshold-1,award.event,award.threshold))
        }
    }
}

