package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(document: VaultDocumentEntity)

    @Query("DELETE FROM vault_documents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM vault_documents ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<VaultDocumentEntity>>

    @Query(
        """
        SELECT * FROM vault_documents
        WHERE ragEnabled = 1
        ORDER BY importedAt DESC
        """,
    )
    suspend fun getAllRagDocuments(): List<VaultDocumentEntity>

    @Query(
        """
        SELECT * FROM vault_documents
        WHERE ragEnabled = 1
        ORDER BY importedAt DESC
        LIMIT :limit
        """,
    )
    suspend fun getLatestRagDocuments(limit: Int): List<VaultDocumentEntity>
}
