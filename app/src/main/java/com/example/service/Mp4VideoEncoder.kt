package com.example.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Base64
import android.view.Surface
import com.example.data.CommandProtocol
import com.example.engine.SceneCommandBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

enum class VideoResolution(
    val wireName: String,
    val width: Int,
    val height: Int,
    val bitrateBps: Int
) {
    HD_720P("720p", 1280, 720, 6_000_000),
    FHD_1080P("1080p", 1920, 1080, 10_000_000);

    companion object {
        fun fromWire(raw: String?): VideoResolution = when (raw?.trim()?.lowercase()) {
            "1080p", "fhd", "1920x1080" -> FHD_1080P
            else -> HD_720P
        }
    }
}

data class VideoExportProgress(
    val active: Boolean = false,
    val currentFrame: Int = 0,
    val totalFrames: Int = 0,
    val label: String = ""
)

/**
 * Deterministic frame-by-frame offline H.264 MP4 video encoder backed by Android MediaCodec & MediaMuxer.
 * Captures frames via SceneCommandBus so Post-Processing (Bloom/Vignette/CA), VFX, Camera Shake,
 * and Impact Frames are baked identically into the final video.
 */
class Mp4VideoEncoder(
    private val commandBus: SceneCommandBus
) {
    suspend fun encodeAnimationToMp4(
        outputFile: File,
        resolution: VideoResolution = VideoResolution.HD_720P,
        fpsOverride: Int? = null,
        startFrameOverride: Int? = null,
        endFrameOverride: Int? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.Default) {
        var prevFrame = 0
        var prevPlaying = false
        var codec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var encodedFrameIndex = 0L

        runCatching {
            val stateRes = commandBus.dispatch(CommandProtocol.SCENE_GET_STATE, timeoutMs = 10_000L)
            if (!stateRes.ok) {
                error(stateRes.error ?: "Failed to read scene animation state")
            }
            val animJson = stateRes.result.optJSONObject("state")?.optJSONObject("animation")
            val fps = (fpsOverride ?: animJson?.optInt("fps", 30) ?: 30).coerceIn(12, 60)
            val startFrame = (startFrameOverride ?: animJson?.optInt("startFrame", 0) ?: 0).coerceAtLeast(0)
            val endFrame = (endFrameOverride ?: animJson?.optInt("endFrame", 120) ?: 120).coerceAtLeast(startFrame + 1)
            prevFrame = animJson?.optInt("currentFrame", startFrame) ?: startFrame
            prevPlaying = animJson?.optBoolean("playing", false) ?: false

            // Pause live playback cleanly during deterministic render
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("action", "pause")
            )

            outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }

            val width = resolution.width
            val height = resolution.height
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, resolution.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec!!.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec!!.createInputSurface()
            codec!!.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val bufferInfo = MediaCodec.BufferInfo()
            val correctedInfo = MediaCodec.BufferInfo()
            val frameDurationUs = 1_000_000L / fps.toLong()
            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val destRect = Rect(0, 0, width, height)

            fun drainEncoder(endOfStream: Boolean) {
                val activeCodec = codec ?: return
                val activeMuxer = muxer ?: return
                if (endOfStream) {
                    activeCodec.signalEndOfInputStream()
                }
                while (true) {
                    val outIndex = activeCodec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) {
                                error("MediaCodec output format changed unexpectedly")
                            }
                            trackIndex = activeMuxer.addTrack(activeCodec.outputFormat)
                            activeMuxer.start()
                            muxerStarted = true
                        }
                        outIndex >= 0 -> {
                            val encodedData = activeCodec.getOutputBuffer(outIndex)
                                ?: error("Encoder returned null output buffer $outIndex")
                            val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (!isConfig && bufferInfo.size > 0 && muxerStarted) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                correctedInfo.set(
                                    bufferInfo.offset,
                                    bufferInfo.size,
                                    encodedFrameIndex * frameDurationUs,
                                    bufferInfo.flags
                                )
                                activeMuxer.writeSampleData(trackIndex, encodedData, correctedInfo)
                                encodedFrameIndex += 1L
                            }
                            activeCodec.releaseOutputBuffer(outIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            val totalFrames = (endFrame - startFrame + 1).coerceAtLeast(1)
            for (i in 0 until totalFrames) {
                val targetFrame = startFrame + i
                onProgress(i + 1, totalFrames)

                val framePayload = JSONObject().apply {
                    put("frame", targetFrame)
                    put("width", width)
                    put("height", height)
                    put("format", "jpeg")
                    put("quality", 0.92)
                    put("clean_render", true)
                    put("hide_gizmo", true)
                }
                val shotRes = commandBus.dispatch(
                    CommandProtocol.VIEWPORT_CAPTURE_SCREENSHOT,
                    framePayload,
                    timeoutMs = 15_000L
                )
                if (!shotRes.ok) {
                    error(shotRes.error ?: "Failed to render frame $targetFrame")
                }
                val b64 = shotRes.result.optString("base64")
                if (b64.isBlank()) {
                    error("Empty image payload on frame $targetFrame")
                }

                val jpegBytes = Base64.decode(b64, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(
                    jpegBytes,
                    0,
                    jpegBytes.size,
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                ) ?: error("Failed to decode rendered frame $targetFrame")

                try {
                    val surfaceCanvas: Canvas = inputSurface!!.lockCanvas(null)
                    try {
                        surfaceCanvas.drawColor(Color.rgb(24, 27, 33))
                        surfaceCanvas.drawBitmap(bitmap, null, destRect, drawPaint)
                    } finally {
                        inputSurface!!.unlockCanvasAndPost(surfaceCanvas)
                    }
                } finally {
                    bitmap.recycle()
                }

                drainEncoder(endOfStream = false)
            }

            drainEncoder(endOfStream = true)
            outputFile
        }.also {
            runCatching {
                if (muxerStarted) {
                    muxer?.stop()
                }
            }
            runCatching { muxer?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { inputSurface?.release() }

            // Restore timeline position cleanly
            runCatching {
                commandBus.dispatch(
                    CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                    JSONObject().apply {
                        put("currentFrame", prevFrame)
                        put("playing", prevPlaying)
                    }
                )
            }
        }
    }
}
