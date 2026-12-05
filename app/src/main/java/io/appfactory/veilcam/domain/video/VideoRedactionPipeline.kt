package io.appfactory.veilcam.domain.video

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import androidx.core.content.FileProvider
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.processing.PixelBlurAlgorithms
import io.appfactory.veilcam.domain.processing.PixelBounds
import io.appfactory.veilcam.domain.processing.PixelBuffer
import io.appfactory.veilcam.platform.VisionAnalyzer
import io.appfactory.veilcam.platform.VisionScanRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.roundToInt

data class VideoInspectionSummary(
    val sourceUri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasLocationMetadata: Boolean,
    val locationPreview: String,
    val timelineThumbnails: List<Bitmap>,
)

data class VideoRedactionRequest(
    val sourceUri: Uri,
    val masks: List<RedactionMask>,
    val autoTrackFacesPerFrame: Boolean,
    val autoTrackPlatesPerFrame: Boolean,
    val targetFps: Int = 12,
    val maxFrames: Int = 180,
)

data class VideoExportProgress(val currentFrame: Int, val totalFrames: Int)

data class VideoRedactionResult(
    val shareUri: Uri,
    val outputFile: File,
    val framesProcessed: Int,
    val metadataStripped: Boolean,
    val masksAppliedCount: Int,
)

private data class AudioTrackInfo(val trackIndex: Int, val format: MediaFormat)

private data class MuxerSession(
    val encoder: MediaCodec,
    val muxer: MediaMuxer,
    val audioTrackInfo: AudioTrackInfo?,
    val muxerAudioTrack: Int,
    var muxerVideoTrack: Int = -1,
    var muxerStarted: Boolean = false,
)

private data class EncodeFramePlan(val encW: Int, val encH: Int, val totalFrames: Int, val frameIntervalUs: Long)

private data class EncodeRunStats(val framesEncoded: Int, val masksApplied: Int)

/**
 * Local MP4 frame-by-frame redaction pipeline.
 * Extracts frames via MediaMetadataRetriever, applies static & optional per-frame AI masks,
 * strips all container GPS/udta metadata, re-encodes H.264 via MediaCodec, and remuxes audio.
 */
class VideoRedactionPipeline(private val context: Context, private val visionAnalyzer: VisionAnalyzer) {
    suspend fun inspectVideo(uri: Uri, displayName: String, thumbnailCount: Int = 6): Result<VideoInspectionSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val durationMs = extractPositiveLong(retriever, MediaMetadataRetriever.METADATA_KEY_DURATION, 1000L)
                    val width = extractPositiveInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH, 640)
                    val height = extractPositiveInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT, 360)
                    val location =
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION).orEmpty().trim()
                    val thumbs = VideoCodecSupport.extractTimelineThumbnails(retriever, durationMs, thumbnailCount)
                    VideoInspectionSummary(
                        sourceUri = uri,
                        displayName = displayName,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        hasLocationMetadata = location.isNotEmpty(),
                        locationPreview = location,
                        timelineThumbnails = thumbs,
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
        }

    suspend fun extractPreviewFrame(uri: Uri, positionMs: Long): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val frame =
                    retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: error("Unable to decode preview frame.")
                val scaled = VideoCodecSupport.scaleDownForPreview(frame, maxDim = 960)
                if (scaled !== frame) frame.recycle()
                scaled
            } finally {
                runCatching { retriever.release() }
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    // MediaCodec/MediaExtractor/MediaMuxer throw varied RuntimeExceptions on malformed streams
    @Suppress("TooGenericExceptionCaught")
    suspend fun exportRedactedMp4(
        request: VideoRedactionRequest,
        onProgress: (VideoExportProgress) -> Unit,
    ): Result<VideoRedactionResult> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var session: MuxerSession? = null
        var outFile: File? = null
        var succeeded = false
        try {
            retriever.setDataSource(context, request.sourceUri)
            val durationMs = extractPositiveLong(retriever, MediaMetadataRetriever.METADATA_KEY_DURATION, 2000L)
            val srcW = extractPositiveInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH, 640)
            val srcH = extractPositiveInt(retriever, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT, 360)
            val (encW, encH) = VideoCodecSupport.computeAlignedEncoderSize(srcW, srcH, maxLongEdge = 720)
            val totalFrames =
                ((durationMs / 1000f) * request.targetFps).roundToInt().coerceIn(2, request.maxFrames)
            val plan = EncodeFramePlan(encW, encH, totalFrames, (durationMs * 1000L) / totalFrames)

            val outDir = File(context.cacheDir, "video_exports").apply { mkdirs() }
            val createdFile = File(outDir, "veilcam_video_${System.currentTimeMillis()}.mp4")
            outFile = createdFile
            session =
                VideoCodecSupport.createMuxerSession(
                    context = context,
                    sourceUri = request.sourceUri,
                    outFile = createdFile,
                    plan = plan,
                    targetFps = request.targetFps,
                )

            val stats = encodeFrames(retriever, session, request, plan, onProgress)
            check(stats.framesEncoded > 0) { "No video frames could be decoded from source." }
            VideoCodecSupport.finalizeVideoStream(context, session, request.sourceUri, plan)
            check(session.muxerStarted) { "Video encoder failed to initialize output container." }
            onProgress(VideoExportProgress(totalFrames, totalFrames))

            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", createdFile)
            succeeded = true
            Result.success(
                VideoRedactionResult(
                    shareUri = shareUri,
                    outputFile = createdFile,
                    framesProcessed = stats.framesEncoded,
                    metadataStripped = true,
                    masksAppliedCount = stats.masksApplied,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            Result.failure(IllegalStateException("Insufficient memory to encode video.", oom))
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: RuntimeException) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
            session?.let(VideoCodecSupport::closeMuxerSession)
            if (!succeeded) {
                runCatching { outFile?.delete() }
            }
        }
    }

    private suspend fun encodeFrames(
        retriever: MediaMetadataRetriever,
        session: MuxerSession,
        request: VideoRedactionRequest,
        plan: EncodeFramePlan,
        onProgress: (VideoExportProgress) -> Unit,
    ): EncodeRunStats {
        val bufferInfo = MediaCodec.BufferInfo()
        val staticMasks = request.masks.filter { it.isEnabled }
        val argb = IntArray(plan.encW * plan.encH)
        var totalMasks = 0
        var framesEncoded = 0

        for (frameIdx in 0 until plan.totalFrames) {
            currentCoroutineContext().ensureActive()
            onProgress(VideoExportProgress(frameIdx, plan.totalFrames))
            val ptsUs = frameIdx * plan.frameIntervalUs
            val frame = VideoCodecSupport.fetchScaledFrame(retriever, ptsUs, plan.encW, plan.encH) ?: continue
            val dynamicMasks = detectDynamicMasks(frame, request)
            val allMasks = staticMasks + dynamicMasks
            totalMasks += allMasks.size

            frame.getPixels(argb, 0, plan.encW, 0, 0, plan.encW, plan.encH)
            frame.recycle()
            VideoCodecSupport.applyMasksToPixels(argb, plan.encW, plan.encH, allMasks)
            VideoCodecSupport.queueFrameToEncoder(session.encoder, argb, plan.encW, plan.encH, ptsUs)
            VideoCodecSupport.drainEncoder(session, bufferInfo, endOfStream = false)
            framesEncoded++
        }
        return EncodeRunStats(framesEncoded = framesEncoded, masksApplied = totalMasks)
    }

    private suspend fun detectDynamicMasks(frame: Bitmap, request: VideoRedactionRequest): List<RedactionMask> {
        if (!request.autoTrackFacesPerFrame && !request.autoTrackPlatesPerFrame) return emptyList()
        return visionAnalyzer.scan(
            frame,
            VisionScanRequest(
                detectFaces = request.autoTrackFacesPerFrame,
                detectPlates = request.autoTrackPlatesPerFrame,
                detectPiiAndQr = false,
            ),
        ).masks
    }

    private fun extractPositiveLong(retriever: MediaMetadataRetriever, key: Int, fallback: Long): Long =
        retriever.extractMetadata(key)?.toLongOrNull()?.coerceAtLeast(100L) ?: fallback

    private fun extractPositiveInt(retriever: MediaMetadataRetriever, key: Int, fallback: Int): Int =
        retriever.extractMetadata(key)?.toIntOrNull()?.coerceAtLeast(64) ?: fallback
}

@Suppress("TooManyFunctions")
private object VideoCodecSupport {
    private const val CODEC_TIMEOUT_US = 10_000L

    fun extractTimelineThumbnails(retriever: MediaMetadataRetriever, durationMs: Long, count: Int): List<Bitmap> {
        val thumbs = mutableListOf<Bitmap>()
        val stepUs = (durationMs * 1000L) / count.coerceAtLeast(1)
        for (i in 0 until count) {
            val timeUs = (i * stepUs).coerceIn(0L, durationMs * 1000L)
            val frame =
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
            if (frame != null) {
                val thumb = scaleDownForPreview(frame, maxDim = 280)
                if (thumb !== frame) frame.recycle()
                thumbs += thumb
            }
        }
        return thumbs
    }

    fun createMuxerSession(
        context: Context,
        sourceUri: Uri,
        outFile: File,
        plan: EncodeFramePlan,
        targetFps: Int,
    ): MuxerSession {
        val format =
            MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, plan.encW, plan.encH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, plan.encW * plan.encH * 4)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var created = false
        try {
            encoder =
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                    configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val audioInfo = probeAudioTrack(context, sourceUri)
            val audioTrack =
                if (audioInfo != null) {
                    runCatching { muxer.addTrack(audioInfo.format) }.getOrDefault(-1)
                } else {
                    -1
                }
            created = true
            return MuxerSession(
                encoder = encoder,
                muxer = muxer,
                audioTrackInfo = if (audioTrack >= 0) audioInfo else null,
                muxerAudioTrack = audioTrack,
            )
        } finally {
            if (!created) releasePartialSession(encoder, muxer)
        }
    }

    private fun releasePartialSession(encoder: MediaCodec?, muxer: MediaMuxer?) {
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        runCatching { muxer?.release() }
    }

    fun fetchScaledFrame(retriever: MediaMetadataRetriever, ptsUs: Long, encW: Int, encH: Int): Bitmap? {
        val raw =
            retriever.getFrameAtTime(ptsUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(ptsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
        val scaled: Bitmap? =
            if (raw.width == encW && raw.height == encH) {
                raw.copy(Bitmap.Config.ARGB_8888, true)
            } else {
                Bitmap.createScaledBitmap(raw, encW, encH, true)
            }
        raw.recycle()
        return scaled
    }

    fun queueFrameToEncoder(encoder: MediaCodec, argb: IntArray, encW: Int, encH: Int, ptsUs: Long) {
        val inputIdx = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
        if (inputIdx < 0) return
        val inputImage = encoder.getInputImage(inputIdx)
        if (inputImage != null) {
            writeArgbToYuv420Image(argb, encW, encH, inputImage)
            encoder.queueInputBuffer(inputIdx, 0, encW * encH * 3 / 2, ptsUs, 0)
        } else {
            encoder.queueInputBuffer(inputIdx, 0, 0, ptsUs, 0)
        }
    }

    fun finalizeVideoStream(context: Context, session: MuxerSession, sourceUri: Uri, plan: EncodeFramePlan) {
        val eosIdx = session.encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
        if (eosIdx >= 0) {
            session.encoder.queueInputBuffer(
                eosIdx,
                0,
                0,
                plan.totalFrames * plan.frameIntervalUs,
                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
            )
        }
        drainEncoder(session, MediaCodec.BufferInfo(), endOfStream = true)
        if (session.muxerStarted && session.muxerAudioTrack >= 0 && session.audioTrackInfo != null) {
            copyAudioSamples(
                context = context,
                uri = sourceUri,
                sourceTrackIndex = session.audioTrackInfo.trackIndex,
                muxer = session.muxer,
                muxerAudioTrack = session.muxerAudioTrack,
            )
        }
    }

    fun closeMuxerSession(session: MuxerSession) {
        runCatching { session.encoder.stop() }
        runCatching { session.encoder.release() }
        if (session.muxerStarted) runCatching { session.muxer.stop() }
        runCatching { session.muxer.release() }
    }

    fun applyMasksToPixels(argb: IntArray, w: Int, h: Int, masks: List<RedactionMask>) {
        val buffer = PixelBuffer(argb, w, h)
        for (mask in masks) {
            val r = mask.rect.clamped()
            PixelBlurAlgorithms.applyStyleToRegion(
                buffer = buffer,
                bounds =
                PixelBounds(
                    left = (r.left * w).roundToInt(),
                    top = (r.top * h).roundToInt(),
                    right = (r.right * w).roundToInt(),
                    bottom = (r.bottom * h).roundToInt(),
                ),
                style = mask.style,
                intensity = mask.intensity,
            )
        }
    }

    private const val MAX_EOS_DRAIN_ATTEMPTS = 200
    private val mp4AudioMimes = setOf("audio/mp4a-latm", "audio/3gpp", "audio/amr-wb")

    fun drainEncoder(session: MuxerSession, bufferInfo: MediaCodec.BufferInfo, endOfStream: Boolean) {
        var keepDraining = true
        var emptyAttempts = 0
        while (keepDraining) {
            val outIdx = session.encoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                emptyAttempts++
                keepDraining = endOfStream && emptyAttempts < MAX_EOS_DRAIN_ATTEMPTS
            } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!session.muxerStarted) {
                    session.muxerVideoTrack = session.muxer.addTrack(session.encoder.outputFormat)
                    session.muxer.start()
                    session.muxerStarted = true
                }
            } else if (outIdx >= 0) {
                emptyAttempts = 0
                writeEncodedFrame(session, outIdx, bufferInfo)
                session.encoder.releaseOutputBuffer(outIdx, false)
                keepDraining = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) == 0
            }
        }
    }

    private fun writeEncodedFrame(session: MuxerSession, outIdx: Int, bufferInfo: MediaCodec.BufferInfo) {
        val data = session.encoder.getOutputBuffer(outIdx) ?: return
        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
        if (bufferInfo.size > 0 && session.muxerStarted && !isConfig) {
            data.position(bufferInfo.offset)
            data.limit(bufferInfo.offset + bufferInfo.size)
            session.muxer.writeSampleData(session.muxerVideoTrack, data, bufferInfo)
        }
    }

    private fun probeAudioTrack(context: Context, uri: Uri): AudioTrackInfo? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            (0 until extractor.trackCount).firstNotNullOfOrNull { i ->
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime in mp4AudioMimes) AudioTrackInfo(i, format) else null
            }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun copyAudioSamples(
        context: Context,
        uri: Uri,
        sourceTrackIndex: Int,
        muxer: MediaMuxer,
        muxerAudioTrack: Int,
    ) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            extractor.selectTrack(sourceTrackIndex)
            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = MediaCodec.BufferInfo()
            var sampleSize = extractor.readSampleData(buffer, 0)
            while (sampleSize >= 0) {
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = mapExtractorFlagsToCodecFlags(extractor.sampleFlags)
                muxer.writeSampleData(muxerAudioTrack, buffer, info)
                extractor.advance()
                sampleSize = extractor.readSampleData(buffer, 0)
            }
        } catch (_: IOException) {
            // Audio passthrough is best-effort
        } catch (_: IllegalStateException) {
            // Audio passthrough is best-effort
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun mapExtractorFlagsToCodecFlags(sampleFlags: Int): Int {
        var codecFlags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
            codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
        }
        return codecFlags
    }

    private fun writeArgbToYuv420Image(argb: IntArray, w: Int, h: Int, image: Image) {
        if (w <= 0 || h <= 0) return
        require(argb.size >= w * h) { "Pixel buffer too small for ${w}x$h." }
        val planes = image.planes
        check(planes.size >= 3) { "Expected YUV420 image with at least 3 planes, found ${planes.size}." }
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer
        val yStride = planes[0].rowStride
        val uStride = planes[1].rowStride
        val uPixStride = planes[1].pixelStride
        val vStride = planes[2].rowStride
        val vPixStride = planes[2].pixelStride
        val maxYOffset = (h - 1) * yStride + (w - 1)
        val maxUvY = (h - 1) shr 1
        val maxUvX = (w - 1) shr 1
        val maxUOffset = maxUvY * uStride + maxUvX * uPixStride
        val maxVOffset = maxUvY * vStride + maxUvX * vPixStride
        check(
            yStride >= w &&
                uPixStride >= 1 &&
                vPixStride >= 1 &&
                maxYOffset < yBuf.capacity() &&
                maxUOffset < uBuf.capacity() &&
                maxVOffset < vBuf.capacity(),
        ) {
            "Encoder YUV420 plane strides or buffer capacities are out of bounds."
        }

        for (y in 0 until h) {
            val yLineOffset = y * yStride
            for (x in 0 until w) {
                val p = argb[y * w + x]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val luma = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yBuf.put(yLineOffset + x, luma.coerceIn(0, 255).toByte())
                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uvY = y shr 1
                    val uvX = x shr 1
                    val uVal = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val vVal = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    uBuf.put(uvY * uStride + uvX * uPixStride, uVal.coerceIn(0, 255).toByte())
                    vBuf.put(uvY * vStride + uvX * vPixStride, vVal.coerceIn(0, 255).toByte())
                }
            }
        }
    }

    fun computeAlignedEncoderSize(srcW: Int, srcH: Int, maxLongEdge: Int): Pair<Int, Int> {
        val scale = (maxLongEdge.toFloat() / maxOf(srcW, srcH)).coerceAtMost(1f)
        val w = (((srcW * scale).toInt() + 8) / 16 * 16).coerceAtLeast(160)
        val h = (((srcH * scale).toInt() + 8) / 16 * 16).coerceAtLeast(160)
        return w to h
    }

    fun scaleDownForPreview(bitmap: Bitmap, maxDim: Int): Bitmap {
        val scale = (maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
        if (scale >= 1f) return bitmap
        val w = (bitmap.width * scale).toInt().coerceAtLeast(16)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
