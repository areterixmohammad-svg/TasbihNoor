package com.noor.tasbih

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Counter(@PrimaryKey val name: String, val count: Int = 0, val target: Int)
@Entity data class Day(@PrimaryKey val date: String, val total: Int = 0)

@Dao
interface CounterDao {
    @Query("SELECT * FROM Counter") fun counters(): Flow<List<Counter>>
    @Query("SELECT * FROM Day") fun days(): Flow<List<Day>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun create(c: Counter)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun create(d: Day)
    @Query("UPDATE Counter SET count = count + :step WHERE name = :name AND count + :step >= 0")
    suspend fun add(name: String, step: Int): Int
    @Query("UPDATE Day SET total = MAX(total + :step, 0) WHERE date = :date") suspend fun addDay(date: String, step: Int)
    @Query("UPDATE Counter SET count = 0 WHERE name = :name") suspend fun reset(name: String)
    @Query("UPDATE Counter SET target = :target WHERE name = :name") suspend fun target(name: String, target: Int)

    @Transaction
    suspend fun step(name: String, defaultTarget: Int, date: String, step: Int) {
        create(Counter(name, target = defaultTarget))
        if (add(name, step) > 0) { create(Day(date)); addDay(date, step) }
    }
}

@Database(entities = [Counter::class, Day::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): CounterDao
    companion object {
        @Volatile private var db: AppDb? = null
        fun get(c: Context) = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "tasbih.db").build().also { db = it }
        }
    }
}
