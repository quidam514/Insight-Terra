package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.AgentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AgentsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(agent: AgentEntity)

    @Query("SELECT * FROM agents ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<AgentEntity>>

    @Query("SELECT * FROM agents WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<AgentEntity?>

    @Query("SELECT * FROM agents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AgentEntity?

    @Query("SELECT COUNT(*) FROM agents")
    suspend fun count(): Int

    @Query("DELETE FROM agents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM agents WHERE packId = :packId")
    suspend fun deleteByPackId(packId: String)

    @Query("UPDATE agents SET isActive = 0")
    suspend fun clearActive()
}
