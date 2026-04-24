package com.vasyl.survivalai.core.data.plant

import org.junit.Assert.assertEquals
import org.junit.Test

class PlantFeatureAssetDescriptorParsingTest {

    @Test
    fun `plant asset manifest parses on the JVM`() {
        val descriptor = """
            {
              "assetId": "plant-id-classifier",
              "assetType": "plant_id",
              "displayName": "Plant ID Classifier",
              "summary": "Offline classifier assets",
              "version": "2026.04",
              "revision": "1",
              "sizeBytes": 123456,
              "checksum": "bundle-checksum",
              "requiredAppVersion": "1.0.0",
              "storageFootprintBytes": 223344,
              "sourceChannel": "bundled",
              "modelFileName": "model.tflite",
              "labelsFileName": "labels.txt",
              "files": [
                {
                  "fileName": "model.tflite",
                  "sizeBytes": 120000,
                  "checksum": "model-checksum"
                },
                {
                  "fileName": "labels.txt",
                  "sizeBytes": 3456,
                  "checksum": "labels-checksum"
                }
              ]
            }
        """.trimIndent().toPlantFeatureAssetDescriptor()

        assertEquals("plant-id-classifier", descriptor.assetId)
        assertEquals("Plant ID Classifier", descriptor.displayName)
        assertEquals("2026.04", descriptor.version)
        assertEquals("model.tflite", descriptor.modelFileName)
        assertEquals(2, descriptor.files.size)
        assertEquals("labels.txt", descriptor.files.last().fileName)
    }

    @Test
    fun `missing files array falls back to empty list`() {
        val descriptor = """{"assetId":"plant-id-classifier"}""".toPlantFeatureAssetDescriptor()

        assertEquals("plant-id-classifier", descriptor.assetId)
        assertEquals(0, descriptor.files.size)
    }
}
