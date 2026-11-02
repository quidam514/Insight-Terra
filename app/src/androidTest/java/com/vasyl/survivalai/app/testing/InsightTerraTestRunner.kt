package com.vasyl.survivalai.app.testing

import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner

class InsightTerraTestRunner : AndroidJUnitRunner() {
    override fun onCreate(arguments: Bundle) {
        if (shouldExcludeRealDownloadTests(arguments)) {
            arguments.appendNotAnnotation(RealDownloadTest::class.java.name)
        }
        super.onCreate(arguments)
    }

    private fun shouldExcludeRealDownloadTests(arguments: Bundle): Boolean {
        if (!arguments.getString(CLASS_ARGUMENT).isNullOrBlank()) return false

        val requestedAnnotations = arguments.getString(ANNOTATION_ARGUMENT)
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            .orEmpty()
        return requestedAnnotations.none { annotationName ->
            annotationName == RealDownloadTest::class.java.name ||
                annotationName == RealDownloadTest::class.java.simpleName ||
                annotationName.endsWith(".${RealDownloadTest::class.java.simpleName}")
        }
    }

    private fun Bundle.appendNotAnnotation(annotationName: String) {
        val existing = getString(NOT_ANNOTATION_ARGUMENT)
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            .orEmpty()
        if (annotationName in existing) return
        putString(
            NOT_ANNOTATION_ARGUMENT,
            (existing + annotationName).joinToString(","),
        )
    }

    private companion object {
        const val CLASS_ARGUMENT = "class"
        const val ANNOTATION_ARGUMENT = "annotation"
        const val NOT_ANNOTATION_ARGUMENT = "notAnnotation"
    }
}
