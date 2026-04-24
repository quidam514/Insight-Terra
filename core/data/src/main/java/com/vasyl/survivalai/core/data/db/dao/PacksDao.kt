package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PacksDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(packs: List<PackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pack: PackEntity)

    @Query("SELECT * FROM packs ORDER BY title ASC")
    fun observeAll(): Flow<List<PackEntity>>

    @Query("SELECT * FROM packs WHERE category = :category ORDER BY title ASC")
    fun observeByCategory(category: String): Flow<List<PackEntity>>

    @Query("SELECT COUNT(*) FROM packs")
    suspend fun count(): Int

    @Query("SELECT * FROM packs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PackEntity?

    @Query("SELECT * FROM packs WHERE category = :category ORDER BY title ASC")
    suspend fun getByCategory(category: String): List<PackEntity>

    @Query("DELETE FROM packs WHERE id = :id")
    suspend fun deleteById(id: String)
}
