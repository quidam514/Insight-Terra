package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRagContextFormattingTest {

    @Test
    fun `knowledge package context exposes installed zim metadata without article retrieval claims`() {
        val context = buildKnowledgePackageContext(
            PackEntity(
                id = "default-kv-wikipedia-mini",
                title = "Wikipedia Mini",
                fileName = "wikipedia_en_all_mini_2025-12.zim",
                category = PackCategory.KnowledgeVault.name,
                status = PackStatus.Installed.name,
                sizeBytes = 42_000_000L,
                source = PackSource.PackageStore.name,
                description = "Compact ZIM package for general offline knowledge retrieval.",
                formatSpec = "ZIM",
                hardwareFit = "Storage bound",
                tags = "Wikipedia,Offline,ZIM",
                localPath = "/vault/wikipedia_en_all_mini_2025-12.zim",
            ),
        )

        assertTrue(context.contains("Knowledge package: Wikipedia Mini"))
        assertTrue(context.contains("Package file: wikipedia_en_all_mini_2025-12.zim"))
        assertFalse(context.contains("/vault/wikipedia_en_all_mini_2025-12.zim"))
        assertFalse(context.contains("article contents were searched"))
        assertTrue(context.contains("Use imported document excerpts for cited retrieval"))
    }
}
