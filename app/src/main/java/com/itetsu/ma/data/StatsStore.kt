package com.itetsu.ma.data

import android.content.Context
import androidx.room.*
import com.itetsu.ma.core.model.BreakOutcome
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "break_events", indices = [Index("endedAt")])
data class BreakEventEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val startedAt: Long,
    val endedAt: Long,
    val plannedSec: Int,
    val outcome: String,
    val strict: Boolean,
)

@Entity(tableName = "daily_active")
data class DailyActive(@PrimaryKey val date: String, val seconds: Long)

data class DayStats(val completed: Int = 0, val skipped: Int = 0, val missed: Int = 0, val active: Long = 0)
data class StatsSummary(val today: DayStats, val week: List<Pair<LocalDate, Int>>, val streak: Int)

@Dao
abstract class StatsDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(event: BreakEventEntity)

    @Query("SELECT * FROM break_events ORDER BY endedAt DESC")
    abstract fun events(): Flow<List<BreakEventEntity>>

    @Query("SELECT * FROM daily_active")
    abstract fun active(): Flow<List<DailyActive>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun ensureDay(day: DailyActive)

    @Query("UPDATE daily_active SET seconds=seconds+:seconds WHERE date=:day")
    abstract suspend fun increment(day: String, seconds: Long)

    @Transaction
    open suspend fun addActive(day: String, seconds: Long) {
        ensureDay(DailyActive(day, 0))
        increment(day, seconds)
    }

    @Query("DELETE FROM break_events WHERE endedAt < :cutoff")
    abstract suspend fun pruneEvents(cutoff: Long)

    @Query("DELETE FROM daily_active WHERE date < :cutoff")
    abstract suspend fun pruneDays(cutoff: String)

    @Query("DELETE FROM break_events")
    abstract suspend fun clearEvents()

    @Query("DELETE FROM daily_active")
    abstract suspend fun clearDays()

    @Transaction
    open suspend fun clear() {
        clearEvents()
        clearDays()
    }
}

@Database(entities = [BreakEventEntity::class, DailyActive::class], version = 1, exportSchema = false)
abstract class MaDatabase : RoomDatabase() {
    abstract fun stats(): StatsDao
}

class StatsStore(context: Context) {
    private val dao = Room.databaseBuilder(context, MaDatabase::class.java, "ma-stats.db").build().stats()
    val events = dao.events()
    val active = dao.active()

    suspend fun record(event: BreakEventEntity) = dao.insert(event)

    suspend fun addActive(end: Long, seconds: Int) {
        val zone = ZoneId.systemDefault()
        val start = end - seconds * 1000L
        var cursor = start
        while (cursor < end) {
            val date = day(cursor, zone)
            val boundary = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val until = minOf(end, boundary)
            val span = (until - start) / 1000 - (cursor - start) / 1000
            if (span > 0) dao.addActive(date.toString(), span)
            cursor = until
        }
    }

    suspend fun prune() {
        val zone = ZoneId.systemDefault()
        val cutoff = LocalDate.now(zone).minusDays(364)
        dao.pruneEvents(cutoff.atStartOfDay(zone).toInstant().toEpochMilli())
        dao.pruneDays(cutoff.toString())
    }

    suspend fun clear() = dao.clear()

    companion object {
        private fun day(time: Long, zone: ZoneId) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

        fun summarize(events: List<BreakEventEntity>, active: List<DailyActive>, today: LocalDate = LocalDate.now()): StatsSummary {
            val zone = ZoneId.systemDefault()
            val grouped = events.groupBy { day(it.endedAt, zone) }
            fun completed(date: LocalDate) = grouped[date].orEmpty().count {
                it.outcome == BreakOutcome.COMPLETED.name || it.outcome == BreakOutcome.COMPLETED_AUTO.name
            }
            val current = grouped[today].orEmpty()
            val stats = DayStats(completed(today), current.count { it.outcome == BreakOutcome.SKIPPED.name },
                current.count { it.outcome == BreakOutcome.MISSED.name }, active.firstOrNull { it.date == today.toString() }?.seconds ?: 0)
            val week = (6 downTo 0).map { offset -> today.minusDays(offset.toLong()).let { it to completed(it) } }
            var cursor = if (stats.completed > 0) today else today.minusDays(1)
            var streak = 0
            while (completed(cursor) > 0) {
                streak++
                cursor = cursor.minusDays(1)
            }
            return StatsSummary(stats, week, streak)
        }
    }
}
