package com.noor.tasbih

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity data class Tasbih(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val arabic: String, val meaning: String,
    val target: Int, val category: String, val count: Int = 0
)
@Entity(primaryKeys = ["day", "tasbihId"]) data class DayLog(val day: Long, val tasbihId: Long, val n: Int)

@Dao interface TasbihDao {
    @Query("SELECT * FROM Tasbih") fun all(): Flow<List<Tasbih>>
    @Query("SELECT * FROM DayLog") fun logs(): Flow<List<DayLog>>
    @Query("SELECT COUNT(*) FROM Tasbih") suspend fun size(): Int
    @Insert suspend fun insert(items: List<Tasbih>)
    @Query("UPDATE Tasbih SET count = MAX(count + :d, 0) WHERE id = :id") suspend fun add(id: Long, d: Int)
    @Query("UPDATE Tasbih SET count = 0 WHERE id = :id") suspend fun reset(id: Long)
    @Query("UPDATE Tasbih SET target = :t WHERE id = :id") suspend fun target(id: Long, t: Int)
    @Query("INSERT OR IGNORE INTO DayLog VALUES(:day, :id, 0)") suspend fun ensure(day: Long, id: Long)
    @Query("UPDATE DayLog SET n = MAX(n + :d, 0) WHERE day = :day AND tasbihId = :id") suspend fun log(day: Long, id: Long, d: Int)
    @Query("DELETE FROM DayLog") suspend fun clearHistory()
    @Transaction suspend fun tap(id: Long, d: Int) {
        val day = LocalDate.now().toEpochDay()
        add(id, d); ensure(day, id); log(day, id, d)
    }
}
@Database(entities = [Tasbih::class, DayLog::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun dao(): TasbihDao
    companion object {
        @Volatile private var db: Db? = null
        fun get(c: Context) = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "noor.db").build().also { db = it }
        }
    }
}
private fun t(title: String, ar: String, meaning: String, n: Int, cat: String) =
    Tasbih(title = title, arabic = ar, meaning = meaning, target = n, category = cat)
val seed = listOf(
    t("SubhanAllah", "سُبْحَانَ اللّٰهِ", "Glory be to Allah", 33, "Daily"),
    t("Alhamdulillah", "الْحَمْدُ لِلّٰهِ", "All praise is for Allah", 33, "Daily"),
    t("Allahu Akbar", "اللّٰهُ أَكْبَرُ", "Allah is the Greatest", 34, "Daily"),
    t("La ilaha illallah", "لَا إِلٰهَ إِلَّا اللّٰهُ", "There is no god but Allah", 100, "Daily"),
    t("Astaghfirullah", "أَسْتَغْفِرُ اللّٰهَ", "I seek Allah's forgiveness", 100, "Daily"),
    t("SubhanAllahi wa bihamdihi", "سُبْحَانَ اللّٰهِ وَبِحَمْدِهِ", "Glory and praise be to Allah", 100, "Morning/Evening"),
    t("Hasbunallahu wa ni'mal wakeel", "حَسْبُنَا اللّٰهُ وَنِعْمَ الْوَكِيلُ", "Allah is sufficient for us, the best guardian", 100, "Morning/Evening"),
    t("Allahumma salli ala Muhammad", "اللّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", "O Allah, send blessings upon Muhammad", 100, "Durood"),
    t("Sallallahu alayhi wa sallam", "صَلَّى اللّٰهُ عَلَيْهِ وَسَلَّمَ", "Allah's blessings and peace be upon him", 100, "Durood"),
    t("Astaghfirullah al-Azim", "أَسْتَغْفِرُ اللّٰهَ الْعَظِيمَ", "I seek forgiveness from Allah the Mighty", 100, "Istighfar"),
    t("Rabbi ighfir li", "رَبِّ اغْفِرْ لِي", "My Lord, forgive me", 100, "Istighfar")
)
