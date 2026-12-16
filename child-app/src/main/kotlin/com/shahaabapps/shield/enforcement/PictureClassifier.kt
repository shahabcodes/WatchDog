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
 * 384 x 384 pixels, so a tall screen is checked as three squares (top, middle and
 * bottom). A picture that fills only part of a square scores low, so when one
 * looks doubtful the screen around it is checked again in smaller, closer squares.
 */
internal class PictureClassifier(private val context: Context) {
    private var session: OrtSession? = null
    private var broken = false
    private val pixels = IntArray(SIDE * SIDE)
    private val input = FloatBuffer.allocate(CHANNELS * SIDE * SIDE)

    /** A screen's score, and how many squares the model looked at for it. */
    data class Scored(val score: Float, val crops: Int)

    /**
     * How likely [bitmap] shows an explicit picture, 0..1; null when the model
     * can't run. Stops at the first square that is over [limits]' sure score, and
     * skips the closer look when a square is already over the threshold: either
     * is enough for the caller to act on.
     */
    @Synchronized
    fun score(bitmap: Bitmap, limits: PictureStreak.Limits = PictureStreak.Limits()): Scored? {
        val model = open() ?: return null
        return runCatching {
            var crops = 0
            var best = 0f
            var doubtful: Square? = null
            for (square in squares(bitmap.width, bitmap.height)) {
                val score = scoreSquare(model, bitmap, square)
                crops++
                if (score > best || doubtful == null) {
                    best = score
                    doubtful = square
                }
                if (score >= limits.sure) return Scored(score, crops)
            }
            val around = doubtful?.takeIf { best >= LOOK_CLOSER && best < limits.threshold } ?: return Scored(best, crops)
            for (square in closer(bitmap.width, bitmap.height, around)) {
                best = maxOf(best, scoreSquare(model, bitmap, square))
                crops++
                if (best >= limits.threshold) break
            }
            Scored(best, crops)
        }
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
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(threads()) }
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
        private const val FEWEST_THREADS = 2
        private const val MOST_THREADS = 4

        /** Half the phone's cores (the fast ones, on most phones), between two and four. */
        fun threads(cores: Int = Runtime.getRuntime().availableProcessors()): Int = (cores / 2).coerceIn(FEWEST_THREADS, MOST_THREADS)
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

        /** A first score from here on gets the closer look. */
        private const val LOOK_CLOSER = 0.3f

        /** The closer squares' side, as a share of the first ones': three quarters. */
        private const val CLOSER_NUM = 3
        private const val CLOSER_DEN = 4

        /** The squares a [width] x [height] picture is first checked as: the start, middle and end of the long side. */
        fun squares(width: Int, height: Int): List<Square> {
            val side = minOf(width, height)
            if (side <= 0) return emptyList()
            val spare = maxOf(width, height) - side
            return listOf(0, spare / 2, spare).distinct().map { square(width, height, it, 0, side) }
        }

        /**
         * Smaller squares (three quarters of the side) over [doubtful] and a
         * quarter of a side beyond each end of it, half overlapping: a picture
         * that was a part of the first square fills more of one of these.
         */
        fun closer(width: Int, height: Int, doubtful: Square): List<Square> {
            val side = minOf(width, height)
            val small = side * CLOSER_NUM / CLOSER_DEN
            val margin = side - small
            if (small <= 0) return emptyList()
            val along = if (height >= width) doubtful.y else doubtful.x
            val last = (along + side + margin - small).coerceAtMost(maxOf(width, height) - small)
            val first = (along - margin).coerceIn(0, last)
            val steps = (first until last step maxOf(1, small / 2)) + last
            return steps.flatMap { a -> listOf(0, side - small).map { across -> square(width, height, a, across, small) } }.distinct()
        }

        /** A square [along] the long side and [across] the short one. */
        private fun square(width: Int, height: Int, along: Int, across: Int, side: Int) =
            if (height >= width) Square(across, along, side) else Square(along, across, side)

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
