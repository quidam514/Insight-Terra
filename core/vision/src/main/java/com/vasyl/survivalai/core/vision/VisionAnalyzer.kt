package com.vasyl.survivalai.core.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface VisionAnalyzer {
    suspend fun analyze(
        subject: String,
        imagePath: String? = null,
    ): VisionAnalysis
}

@Singleton
class OnDeviceVisionAnalyzer @Inject constructor() : VisionAnalyzer {
    override suspend fun analyze(
        subject: String,
        imagePath: String?,
    ): VisionAnalysis = withContext(Dispatchers.Default) {
        val imageFile = imagePath?.takeIf(String::isNotBlank)?.let(::File)
        if (imageFile == null || !imageFile.exists()) {
            return@withContext VisionAnalysis(
                caption = buildFallbackCaption(subject),
                objects = subjectTags(subject),
                extractedText = null,
            )
        }

        val bitmap = decodeForInspection(imageFile.absolutePath) ?: return@withContext VisionAnalysis(
            caption = buildFallbackCaption(subject),
            objects = subjectTags(subject),
            extractedText = null,
        )

        bitmap.useInspection { inspected ->
            VisionAnalysis(
                caption = inspected.caption,
                objects = inspected.tags,
                extractedText = null,
            )
        }
    }

    private fun decodeForInspection(imagePath: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds, MAX_DIMENSION, MAX_DIMENSION)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(imagePath, options)
    }

    private fun calculateInSampleSize(
        bounds: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        val (height, width) = bounds.outHeight to bounds.outWidth
        if (height > reqHeight || width > reqWidth) {
            var halfHeight = height / 2
            var halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun Bitmap.useInspection(block: (ImageInspection) -> VisionAnalysis): VisionAnalysis = try {
        block(inspectBitmap(this))
    } finally {
        recycle()
    }

    private fun inspectBitmap(bitmap: Bitmap): ImageInspection {
        val width = bitmap.width
        val height = bitmap.height
        val totalPixels = width * height
        val pixels = IntArray(totalPixels)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var luminanceTotal = 0.0
        var saturationTotal = 0.0
        var edgeSamples = 0
        var edgeDeltaTotal = 0.0
        val bucketCounts = linkedMapOf(
            "green foliage" to 0,
            "blue sky or water" to 0,
            "red or pink petals" to 0,
            "yellow or orange highlights" to 0,
            "earth or bark tones" to 0,
            "neutral stone tones" to 0,
            "dark shadows" to 0,
            "bright highlights" to 0,
        )

        for (index in pixels.indices) {
            val color = pixels[index]
            val r = ((color shr 16) and 0xFF) / 255.0
            val g = ((color shr 8) and 0xFF) / 255.0
            val b = (color and 0xFF) / 255.0
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val delta = max - min
            val luminance = (0.2126 * r) + (0.7152 * g) + (0.0722 * b)
            val saturation = if (max == 0.0) 0.0 else delta / max

            luminanceTotal += luminance
            saturationTotal += saturation
            classifyPixel(
                r = r,
                g = g,
                b = b,
                max = max,
                delta = delta,
                saturation = saturation,
                buckets = bucketCounts,
            )

            if (index % width != width - 1) {
                val neighbor = pixels[index + 1]
                val neighborLuma = rgbLuminance(neighbor)
                edgeDeltaTotal += kotlin.math.abs(luminance - neighborLuma)
                edgeSamples += 1
            }
        }

        val averageLuminance = luminanceTotal / totalPixels
        val averageSaturation = saturationTotal / totalPixels
        val averageEdgeDelta = if (edgeSamples == 0) 0.0 else edgeDeltaTotal / edgeSamples
        val topBuckets = bucketCounts.entries
            .map { it.key to (it.value.toDouble() / totalPixels.toDouble()) }
            .filter { (_, ratio) -> ratio >= 0.10 }
            .sortedByDescending { it.second }

        val orientation = when {
            height > width * 1.1 -> "portrait"
            width > height * 1.1 -> "landscape"
            else -> "near-square"
        }
        val brightnessLabel = when {
            averageLuminance < 0.28 -> "low-light"
            averageLuminance > 0.78 -> "bright"
            else -> "balanced-light"
        }
        val detailLabel = when {
            averageEdgeDelta >= 0.19 -> "high-detail"
            averageEdgeDelta >= 0.10 -> "medium-detail"
            else -> "soft-detail"
        }
        val paletteLabel = when {
            topBuckets.isEmpty() -> "mixed tones"
            topBuckets.size == 1 -> topBuckets.first().first
            else -> "${topBuckets[0].first} with ${topBuckets[1].first}"
        }
        val tags = buildList {
            add(orientation)
            add(brightnessLabel)
            add(detailLabel)
            topBuckets.take(3).mapTo(this) { it.first }
            if (averageSaturation >= 0.42) add("vivid color")
        }.distinct().take(6)

        val caption = buildString {
            append("On-device image analysis: ")
            append(orientation)
            append(' ')
            append(width)
            append('x')
            append(height)
            append(" image with ")
            append(
                when (brightnessLabel) {
                    "low-light" -> "low lighting"
                    "bright" -> "bright exposure"
                    else -> "balanced lighting"
                },
            )
            append(", ")
            append(
                when (detailLabel) {
                    "high-detail" -> "high visible detail"
                    "medium-detail" -> "moderate visible detail"
                    else -> "soft visible detail"
                },
            )
            append(", and ")
            append(paletteLabel)
            append('.')
        }

        return ImageInspection(
            caption = caption,
            tags = tags,
        )
    }

    private fun classifyPixel(
        r: Double,
        g: Double,
        b: Double,
        max: Double,
        delta: Double,
        saturation: Double,
        buckets: MutableMap<String, Int>,
    ) {
        if (max < 0.16) {
            buckets.increment("dark shadows")
            return
        }
        if (max > 0.88 && saturation < 0.18) {
            buckets.increment("bright highlights")
            return
        }
        if (saturation < 0.12) {
            buckets.increment("neutral stone tones")
            return
        }

        val hue = hueDegrees(r = r, g = g, b = b, max = max, delta = delta)
        when {
            hue in 75.0..165.0 && g >= r && g >= b -> buckets.increment("green foliage")
            hue in 180.0..255.0 -> buckets.increment("blue sky or water")
            hue >= 330.0 || hue < 20.0 -> buckets.increment("red or pink petals")
            hue in 15.0..45.0 && r > g && g > b -> buckets.increment("earth or bark tones")
            hue in 20.0..70.0 -> buckets.increment("yellow or orange highlights")
            else -> buckets.increment("neutral stone tones")
        }
    }

    private fun hueDegrees(
        r: Double,
        g: Double,
        b: Double,
        max: Double,
        delta: Double,
    ): Double {
        if (delta == 0.0) return 0.0
        val rawHue = when (max) {
            r -> ((g - b) / delta) % 6.0
            g -> ((b - r) / delta) + 2.0
            else -> ((r - g) / delta) + 4.0
        } * 60.0
        return if (rawHue < 0.0) rawHue + 360.0 else rawHue
    }

    private fun rgbLuminance(color: Int): Double {
        val r = ((color shr 16) and 0xFF) / 255.0
        val g = ((color shr 8) and 0xFF) / 255.0
        val b = (color and 0xFF) / 255.0
        return (0.2126 * r) + (0.7152 * g) + (0.0722 * b)
    }

    private fun buildFallbackCaption(subject: String): String {
        val hint = subject.trim().replace('_', ' ').replace(Regex("\\s+"), " ")
        return if (hint.isBlank()) {
            "On-device image analysis could not inspect image pixels."
        } else {
            "On-device image analysis could not inspect image pixels; upload hint was \"$hint\"."
        }
    }

    private fun subjectTags(subject: String): List<String> = subject.trim()
        .replace('_', ' ')
        .split(Regex("[^A-Za-z0-9]+"))
        .map(String::trim)
        .filter { it.length >= 3 }
        .take(3)

    private data class ImageInspection(
        val caption: String,
        val tags: List<String>,
    )

    private companion object {
        const val MAX_DIMENSION = 512
    }
}

private fun MutableMap<String, Int>.increment(key: String) {
    this[key] = (this[key] ?: 0) + 1
}

@Module
@InstallIn(SingletonComponent::class)
abstract class VisionModule {
    @Binds
    @Singleton
    abstract fun bindVisionAnalyzer(implementation: OnDeviceVisionAnalyzer): VisionAnalyzer
}
