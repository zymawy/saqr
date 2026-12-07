package app.mycar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface TripDao {
    @Insert
    suspend fun insert(trip: TripEntity): Long

    @Query("SELECT * FROM trips ORDER BY startedAtMs, id")
    suspend fun all(): List<TripEntity>
}

@Dao
interface FuelFillDao {
    @Insert
    suspend fun insert(fill: FuelFillEntity): Long

    @Query("SELECT * FROM fuel_fills ORDER BY timestampMs, id")
    suspend fun all(): List<FuelFillEntity>
}

@Dao
interface IdleSessionDao {
    @Insert
    suspend fun insert(session: IdleSessionEntity): Long

    @Query("SELECT * FROM idle_sessions ORDER BY startedAtMs, id")
    suspend fun all(): List<IdleSessionEntity>
}

@Dao
interface ServiceItemDao {
    @Insert
    suspend fun insert(item: ServiceItemEntity): Long

    @Update
    suspend fun update(item: ServiceItemEntity): Int

    @Query("SELECT * FROM service_items ORDER BY id")
    suspend fun all(): List<ServiceItemEntity>
}
