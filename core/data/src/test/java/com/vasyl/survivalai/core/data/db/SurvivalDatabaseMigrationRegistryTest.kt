package com.vasyl.survivalai.core.data.db

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurvivalDatabaseMigrationRegistryTest {
    @Test
    fun `registered migrations cover every checked in schema step`() {
        val schemaVersions = checkedInSchemaVersions()
        assertTrue("Expected at least two checked-in schemas.", schemaVersions.size >= 2)

        val expectedSteps = schemaVersions.zipWithNext()
        val registeredSteps = SurvivalDatabaseMigrations.ALL
            .map { migration -> migration.startVersion to migration.endVersion }
            .toSet()

        expectedSteps.forEach { step ->
            assertTrue("Missing migration ${step.first}->${step.second}", step in registeredSteps)
        }
        assertEquals(SurvivalDatabaseMigrations.ALL.size, registeredSteps.size)
        assertEquals(12, schemaVersions.last())
    }

    private fun checkedInSchemaVersions(): List<Int> {
        val schemaDirectory = File(
            "schemas/com.vasyl.survivalai.core.data.db.SurvivalDatabase",
        )
        assertTrue("Schema directory is missing: ${schemaDirectory.absolutePath}", schemaDirectory.isDirectory)
        return schemaDirectory
            .listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty()
            .mapNotNull { file -> file.nameWithoutExtension.toIntOrNull() }
            .sorted()
    }
}
