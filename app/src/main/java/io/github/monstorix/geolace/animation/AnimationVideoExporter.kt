package io.github.monstorix.geolace.animation

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * Encodes a reveal animation to a silent H.264 MP4 using platform MediaCodec
 * and MediaMuxer (no third-party dependencies). All rendering/encoding runs on
 * [Dispatchers.Default]; the caller owns the output file lifecycle.
 */
object AnimationVideoExporter {
    const val MIME_TYPE = "video/mp4"
    private const val MIME_VIDEO = "video/avc"
    private const val TIMEOUT_US = 10_000L

    suspend fun encode(
        plan: RevealPlan,
        durationMs: Long,
        outputFile: File,
        aspect: AnimationAspect = AnimationAspect.ORIGINAL,
        quality: AnimationVideoQuality = AnimationVideoQuality.HD_720,
        frameRate: AnimationFrameRate = AnimationFrameRate.FPS_30,
        loopMode: AnimationLoopMode = AnimationLoopMode.NONE,
        backgroundColor: Int = plan.bgColor,
        onProgress: (doneFrames: Int, totalFrames: Int) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.Default) {
        val bounds = plan.bounds ?: error("Nothing to encode")
        val size = AnimationVideoConfig.sizeFor(bounds, aspect, quality)
        val width = size.width
        val height = size.height
        val fps = frameRate.fps
        val cycle = RevealCycle(durationMs, loopMode)
        val totalFrames = AnimationVideoConfig.frameCount(cycle.totalDurationMs, fps)
        val frameRenderer = RevealFrameRenderer(
            plan = plan,
            width = width,
            height = height,
            backgroundColor = backgroundColor
        )
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var completed = false
        try {
            val format = MediaFormat.createVideoFormat(MIME_VIDEO, width, height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
                )
                setInteger(
                    MediaFormat.KEY_BIT_RATE,
                    (width.toLong() * height.toLong() * 4L).coerceIn(2_000_000L, 8_000_000L).toInt()
                )
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            val encoder = MediaCodec.createEncoderByType(MIME_VIDEO)
            codec = encoder
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            val mediaMuxer = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )
            muxer = mediaMuxer
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            var frameIndex = 0
            var inputDone = false
            var outputDone = false
            var lastReported = -1
            onProgress(0, totalFrames)

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) {
                    val inputIndex = encoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        if (frameIndex < totalFrames) {
                            val image = encoder.getInputImage(inputIndex)
                                ?: error("Encoder input image unavailable")
                            val elapsedMs = if (totalFrames <= 1) {
                                cycle.totalDurationMs
                            } else {
                                (frameIndex.toLong() * cycle.totalDurationMs /
                                    (totalFrames - 1).toLong())
                            }
                            val sample = cycle.sampleAt(elapsedMs)
                            frameRenderer.render(bitmap, sample.phaseProgress, sample.phase)
                            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                            fillYuv420(image, pixels, width, height)
                            val presentationUs = frameIndex * 1_000_000L / fps
                            encoder.queueInputBuffer(
                                inputIndex,
                                0,
                                width * height * 3 / 2,
                                presentationUs,
                                0
                            )
                            frameIndex++
                            if (frameIndex == totalFrames || frameIndex % 3 == 0) {
                                if (frameIndex != lastReported) {
                                    lastReported = frameIndex
                                    onProgress(frameIndex, totalFrames)
                                }
                            }
                        } else {
                            val presentationUs = totalFrames * 1_000_000L / fps
                            encoder.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                presentationUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        }
                    }
                }

                while (true) {
                    val outputIndex = encoder.dequeueOutputBuffer(
                        bufferInfo,
                        if (inputDone) TIMEOUT_US else 0L
                    )
                    when {
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "Encoder format changed twice" }
                            trackIndex = mediaMuxer.addTrack(encoder.outputFormat)
                            mediaMuxer.start()
                            muxerStarted = true
                        }
                        outputIndex >= 0 -> {
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                bufferInfo.size = 0
                            }
                            if (bufferInfo.size != 0) {
                                check(muxerStarted) { "Muxer not started" }
                                val outputBuffer = encoder.getOutputBuffer(outputIndex)
                                    ?: error("Encoder output buffer unavailable")
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                mediaMuxer.writeSampleData(trackIndex, outputBuffer, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outputIndex, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                outputDone = true
                                break
                            }
                        }
                        else -> break
                    }
                }
            }
            if (lastReported != totalFrames) onProgress(totalFrames, totalFrames)
            completed = true
            outputFile
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxer != null) {
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
            bitmap.recycle()
            if (!completed) runCatching { outputFile.delete() }
        }
    }

    private fun fillYuv420(image: Image, pixels: IntArray, width: Int, height: Int) {
        val planes = image.planes
        check(planes.size >= 3) { "Expected YUV_420_888 image" }
        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]
        fillY(yPlane.buffer, yPlane.rowStride, yPlane.pixelStride, pixels, width, height)
        fillChroma(
            uPlane.buffer,
            uPlane.rowStride,
            uPlane.pixelStride,
            pixels,
            width,
            height,
            isU = true
        )
        fillChroma(
            vPlane.buffer,
            vPlane.rowStride,
            vPlane.pixelStride,
            pixels,
            width,
            height,
            isU = false
        )
    }

    private fun fillY(
        buffer: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        pixels: IntArray,
        width: Int,
        height: Int
    ) {
        var source = 0
        for (row in 0 until height) {
            var target = row * rowStride
            for (col in 0 until width) {
                val color = pixels[source++]
                val r = (color shr 16) and 0xFF
                val g = (color shr 8) and 0xFF
                val b = color and 0xFF
                val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                buffer.put(target, y.toByte())
                target += pixelStride
            }
        }
    }

    private fun fillChroma(
        buffer: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        pixels: IntArray,
        width: Int,
        height: Int,
        isU: Boolean
    ) {
        val chromaWidth = (width + 1) / 2
        val chromaHeight = (height + 1) / 2
        for (row in 0 until chromaHeight) {
            var target = row * rowStride
            val y0 = row * 2
            val y1 = (row * 2 + 1).coerceAtMost(height - 1)
            for (col in 0 until chromaWidth) {
                val x0 = col * 2
                val x1 = (col * 2 + 1).coerceAtMost(width - 1)
                val c0 = pixels[y0 * width + x0]
                val c1 = pixels[y0 * width + x1]
                val c2 = pixels[y1 * width + x0]
                val c3 = pixels[y1 * width + x1]
                val rSum = ((c0 shr 16) and 0xFF) + ((c1 shr 16) and 0xFF) +
                    ((c2 shr 16) and 0xFF) + ((c3 shr 16) and 0xFF)
                val gSum = ((c0 shr 8) and 0xFF) + ((c1 shr 8) and 0xFF) +
                    ((c2 shr 8) and 0xFF) + ((c3 shr 8) and 0xFF)
                val bSum = (c0 and 0xFF) + (c1 and 0xFF) + (c2 and 0xFF) + (c3 and 0xFF)
                val r = rSum / 4
                val g = gSum / 4
                val b = bSum / 4
                val value = if (isU) {
                    (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128)
                } else {
                    (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128)
                }.coerceIn(0, 255)
                buffer.put(target, value.toByte())
                target += pixelStride
            }
        }
    }
}
