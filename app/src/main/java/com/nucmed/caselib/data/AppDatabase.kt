package com.nucmed.caselib.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CaseDao {
    @Transaction
    @Query("SELECT * FROM cases ORDER BY caseDate DESC, createdAt DESC")
    fun observeAll(): Flow<List<CaseWithImages>>

    @Transaction
    @Query("SELECT * FROM cases WHERE id = :id")
    fun observeCase(id: Long): Flow<CaseWithImages?>

    @Query("SELECT * FROM cases WHERE id = :id")
    suspend fun getCase(id: Long): CaseEntity?

    @Query("SELECT * FROM cases")
    suspend fun allCases(): List<CaseEntity>

    @Insert
    suspend fun insertCase(c: CaseEntity): Long

    @Update
    suspend fun updateCase(c: CaseEntity)

    @Delete
    suspend fun deleteCase(c: CaseEntity)

    @Query("SELECT * FROM images WHERE id = :id")
    suspend fun getImage(id: Long): ImageEntity?

    @Query("SELECT * FROM images WHERE id = :id")
    fun observeImage(id: Long): Flow<ImageEntity?>

    @Query("SELECT * FROM images WHERE caseId = :caseId")
    suspend fun imagesFor(caseId: Long): List<ImageEntity>

    @Query("SELECT * FROM images")
    suspend fun allImages(): List<ImageEntity>

    @Insert
    suspend fun insertImage(i: ImageEntity): Long

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM images WHERE caseId = :caseId")
    suspend fun maxSortOrder(caseId: Long): Int

    @Query("UPDATE images SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int)

    @Update
    suspend fun updateImage(i: ImageEntity)

    @Delete
    suspend fun deleteImage(i: ImageEntity)
}

@Database(entities = [CaseEntity::class, ImageEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CaseDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** v2: annotations kept as editable layers (existing data is preserved). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE images ADD COLUMN annotations TEXT")
            }
        }

        /** v3: user-chosen image order (existing images keep date order). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE images ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "caselib.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
