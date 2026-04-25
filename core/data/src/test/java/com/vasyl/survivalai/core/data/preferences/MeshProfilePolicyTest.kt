package com.vasyl.survivalai.core.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshProfilePolicyTest {
    @Test
    fun `default username is stable and field safe`() {
        assertEquals("TerraUser-cafe", defaultMeshUsername("mesh-1234cafe"))
    }

    @Test
    fun `username validation trims and rejects invalid values`() {
        assertEquals("Field Lead", normalizeMeshUsername("  Field Lead  ").getOrThrow())
        assertTrue(normalizeMeshUsername("\t").isFailure)
        assertTrue(normalizeMeshUsername("bad\u0001name").isFailure)
        assertFalse(normalizeMeshUsername("a".repeat(maxMeshUsernameLength + 1)).isSuccess)
    }
}
