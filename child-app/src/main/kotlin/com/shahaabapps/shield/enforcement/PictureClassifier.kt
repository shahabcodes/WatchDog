package com.shahaabapps.shield.enforcement

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.shahaabapps.core.common.Diag
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.exp

/**
 * Scores a picture for explicit content, on this phone only (nothing is sent
 * anywhere). The model is Marqo's nsfw-image-detection-384 (Apache 2.0), a small
 * vision transformer, run with ONNX Runtime. It is loaded on first use and takes
 * 384 x 384 pixels, so a tall screen is checked as two squares (top and bottom).
 */
internal class PictureClassifier(private val context: Context) {
    private var session: OrtSession? = null
    private var broken = false
    private val pixels = IntArray(SIDE * SIDE)
    private val input = FloatBuffer.allocate(CHANNELS * SIDE * SIDE)

    /** How likely [bitmap] shows an explicit picture, 0..1; null when the model can't run. */
    @Synchronized
    fun score(bitmap: Bitmap): Float? {
        val model = open() ?: return null
        return runCatching { squares(bitmap).maxOf { scoreSquare(model, bitmap, it) } }
            .onFailure { Diag.warn("pictures", "model run failed", it) }
            .getOrNull()
    }

    @Synchronized
    fun close() {
        runCatching { session?.close() }
        session = null
    }

    private fun open(): OrtSession? {
        session?.let { return it }
        if (broken) return null
        return runCatching {
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(THREADS) }
            OrtEnvironment.getEnvironment().createSession(modelFile().absolutePath, options)
        }.onFailure {
            broken = true
            Diag.warn("pictures", "model not loaded", it)
        }.getOrNull().also { session = it }
    }

    /** The model as a file (ONNX Runtime maps it from disk), copied out of the APK once. */
    private fun modelFile(): File {
        val file = File(context.noBackupFilesDir, MODEL)
        val length = context.assets.openFd(MODEL).use { it.length }
        if (!file.exists() || file.length() != length) {
            val part = File(file.path + ".part")
            context.assets.open(MODEL).use { from -> part.outputStream().use { to -> from.copyTo(to) } }
            check(part.renameTo(file)) { "model copy failed" }
        }
        return file
    }

    private fun scoreSquare(model: OrtSession, bitmap: Bitmap, square: Square): Float {
        val cut = Bitmap.createBitmap(bitmap, square.x, square.y, square.side, square.side)
        val scaled = Bitmap.createScaledBitmap(cut, SIDE, SIDE, true)
        scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        if (scaled !== cut) scaled.recycle()
        if (cut !== bitmap) cut.recycle()
        fillInput(pixels, input)
        OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), input, SHAPE).use { tensor ->
            model.run(mapOf(INPUT to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val logits = (result[0].value as Array<FloatArray>)[0]
                return explicitProbability(logits[EXPLICIT], logits[SAFE])
            }
        }
    }

    internal data class Square(val x: Int, val y: Int, val side: Int)

    internal companion object {
        /** In the APK without compression (see child-app/build.gradle.kts), so its size is known. */
        const val MODEL = "picture-check-v1.onnx"
        const val SIDE = 384
        private const val CHANNELS = 3
        private const val THREADS = 2
        private const val INPUT = "input"
        private val SHAPE = longArrayOf(1, CHANNELS.toLong(), SIDE.toLong(), SIDE.toLong())

        /** The model's outputs, in its own order: explicit first, then safe. */
        private const val EXPLICIT = 0
        private const val SAFE = 1
        private const val MAX_CHANNEL = 255f
        private const val MEAN = 0.5f
        private const val STD = 0.5f
        private const val RED_SHIFT = 16
        private const val GREEN_SHIFT = 8
        private const val BYTE = 0xFF

        /** The squares a [width] x [height] picture is checked as: one, or both ends of the long side. */
        fun squares(width: Int, height: Int): List<Square> {
            val side = minOf(width, height)
            if (side <= 0) return emptyList()
            return listOf(Square(0, 0, side), Square(width - side, height - side, side)).distinct()
        }

        private fun squares(bitmap: Bitmap) = squares(bitmap.width, bitmap.height)

        /** ARGB pixels to the model's input: red, green, blue planes, each value scaled to -1..1. */
        fun fillInput(argb: IntArray, out: FloatBuffer) {
            out.clear()
            for (shift in intArrayOf(RED_SHIFT, GREEN_SHIFT, 0)) {
                for (p in argb) out.put((((p shr shift) and BYTE) / MAX_CHANNEL - MEAN) / STD)
            }
            out.rewind()
        }

        /** Softmax of the two outputs: the share that is "explicit". */
        fun explicitProbability(explicit: Float, safe: Float): Float =
            1f / (1f + exp((safe - explicit).toDouble()).toFloat())
    }
}
