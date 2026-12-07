package app.mycar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TripEntity::class, FuelFillEntity::class, IdleSessionEntity::class, ServiceItemEntity::class],
    version = 1,
)
abstract class MyCarDatabase : RoomDatabase() {
    abstract fun trips(): TripDao
    abstract fun fuelFills(): FuelFillDao
    abstract fun idleSessions(): IdleSessionDao
    abstract fun serviceItems(): ServiceItemDao

    companion object {
        @Volatile
        private var instance: MyCarDatabase? = null

        fun open(context: Context): MyCarDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, MyCarDatabase::class.java, "mycar.db")
                .build()
                .also { instance = it }
        }
    }
}
