package com.vasyl.survivalai.core.vision.plant

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle
import com.vasyl.survivalai.core.common.model.PlantRecognitionResult
import com.vasyl.survivalai.core.common.model.toPlantDisplayName
import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter

@Singleton
class TflitePlantRecognitionService @Inject constructor() : PlantRecognitionService {
    private val interpreterMutex = Mutex()
    private var cachedModelPath: String? = null
    private var cachedInterpreter: Interpreter? = null
    private var cachedLabelsPath: String? = null
    private var cachedLabels: List<String> = emptyList()

    override suspend fun identify(
        imagePath: String,
        installedBundle: PlantInstalledAssetBundle,
    ): PlantRecognitionResult = withContext(Dispatchers.Default) {
        interpreterMutex.withLock {
            val interpreter = loadInterpreter(installedBundle.modelPath)
            val labels = loadLabels(installedBundle.labelsPath)
            check(labels.isNotEmpty()) {
                "Plant ID labels are missing or empty."
            }
            val inputBitmap = decodeScaledBitmap(imagePath, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE)
            val input = Array(1) { Array(MODEL_INPUT_SIZE) { Array(MODEL_INPUT_SIZE) { FloatArray(3) } } }
            fillNormalizedInput(inputBitmap, input[0])
            inputBitmap.recycle()
            val output = Array(1) { FloatArray(labels.size) }
            interpreter.run(input, output)
            val topCandidates = topCandidates(
                labels = labels,
                probabilities = output[0],
                topK = 5,
            )
            check(topCandidates.isNotEmpty()) {
                "Plant ID produced no ranked candidates."
            }
            val topCandidate = topCandidates.first()
            PlantRecognitionResult(
                classifierVersion = installedBundle.descriptor.version,
                imageHash = sha256(File(imagePath)),
                topCandidate = topCandidate,
                topCandidates = topCandidates,
                confidenceBand = confidenceBand(topCandidate.confidence),
                classifierNotes = "Flower-domain classifier derived from PlantRecog v${installedBundle.descriptor.version} using 224x224 normalization to [-1, 1].",
            )
        }
    }

    private fun loadInterpreter(modelPath: String): Interpreter {
        val cached = cachedInterpreter
        if (cachedModelPath == modelPath && cached != null) {
            return cached
        }
        cachedInterpreter?.close()
        val mapped = RandomAccessFile(modelPath, "r").use { input ->
            val channel = input.channel
            channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size())
        }
        return Interpreter(
            mapped,
            Interpreter.Options().apply {
                setNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1))
            },
        ).also {
            cachedModelPath = modelPath
            cachedInterpreter = it
        }
    }

    private fun loadLabels(labelsPath: String): List<String> {
        if (cachedLabelsPath == labelsPath && cachedLabels.isNotEmpty()) {
            return cachedLabels
        }
        return File(labelsPath).readLines()
            .map(String::trim)
            .filter(String::isNotBlank)
            .also {
                cachedLabelsPath = labelsPath
                cachedLabels = it
            }
    }

    private fun decodeScaledBitmap(
        imagePath: String,
        targetWidth: Int,
        targetHeight: Int,
    ): Bitmap {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, options)
        options.inSampleSize = calculateInSampleSize(options, targetWidth, targetHeight)
        options.inJustDecodeBounds = false
        val decoded = checkNotNull(BitmapFactory.decodeFile(imagePath, options)) {
            "Unable to decode image for Plant ID."
        }
        if (decoded.width == targetWidth && decoded.height == targetHeight) {
            return decoded
        }
        return Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true).also {
            decoded.recycle()
        }
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            var halfHeight = height / 2
            var halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun fillNormalizedInput(
        bitmap: Bitmap,
        destination: Array<Array<FloatArray>>,
    ) {
        val pixels = IntArray(MODEL_INPUT_SIZE * MODEL_INPUT_SIZE)
        bitmap.getPixels(pixels, 0, MODEL_INPUT_SIZE, 0, 0, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE)
        var pixelIndex = 0
        for (y in 0 until MODEL_INPUT_SIZE) {
            for (x in 0 until MODEL_INPUT_SIZE) {
                val pixel = pixels[pixelIndex++]
                destination[y][x][0] = (((pixel shr 16) and 0xFF) - PIXEL_OFFSET) / PIXEL_OFFSET
                destination[y][x][1] = (((pixel shr 8) and 0xFF) - PIXEL_OFFSET) / PIXEL_OFFSET
                destination[y][x][2] = ((pixel and 0xFF) - PIXEL_OFFSET) / PIXEL_OFFSET
            }
        }
    }

    private fun topCandidates(
        labels: List<String>,
        probabilities: FloatArray,
        topK: Int,
    ): List<PlantCandidate> = probabilities
        .mapIndexed { index, probability ->
            PlantCandidate(
                label = labels.getOrNull(index).orEmpty(),
                displayName = labels.getOrNull(index).orEmpty().toPlantDisplayName(),
                confidence = probability,
            )
        }
        .sortedByDescending(PlantCandidate::confidence)
        .take(topK)

    private fun confidenceBand(confidence: Float): PlantConfidenceBand = when {
        confidence >= 0.70f -> PlantConfidenceBand.High
        confidence >= 0.45f -> PlantConfidenceBand.Medium
        else -> PlantConfidenceBand.Low
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val MODEL_INPUT_SIZE = 224
        const val PIXEL_OFFSET = 127.5f
    }
}
