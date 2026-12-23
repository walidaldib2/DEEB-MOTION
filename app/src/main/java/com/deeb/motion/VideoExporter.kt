package com.deeb.motion

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.view.Surface
import java.io.IOException
import kotlin.math.min

/**
 * Renders a still slide to an H.264 MP4 using an encoder input Surface.
 * The source is always fitted inside the output frame; it is never stretched or cropped.
 */
object VideoExporter {
    fun export(
        context: Context,
        source: Uri,
        destination: Uri,
        width: Int,
        height: Int,
        durationSeconds: Int,
        layers: List<TimelineLayer> = emptyList(),
        onProgress: (Int) -> Unit
    ) {
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0)
        require(durationSeconds in 4..30)

        val bitmap = decodeSlide(context, source)
        val imageLayerBitmaps = layers.filter { it.kind == LayerKind.IMAGE }.associate { layer ->
            layer.id to decodeSlide(context, Uri.parse(layer.assetUri))
        }

        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var glRenderer: EglVideoRenderer? = null
        var frameBitmap: Bitmap? = null
        var outputDescriptor: android.os.ParcelFileDescriptor? = null
        var muxerStarted = false
        var trackIndex = -1
        var frameIndex = 0
        val frameRate = 30
        val totalFrames = durationSeconds * frameRate
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateFor(width, height))
                setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()
            outputDescriptor = context.contentResolver.openFileDescriptor(destination, "w")
                ?: throw IOException("تعذر إنشاء ملف الفيديو")
            muxer = MediaMuxer(outputDescriptor!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            glRenderer = EglVideoRenderer(inputSurface!!, width, height)
            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val frameCanvas = Canvas(frameBitmap!!)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val target = fitRect(bitmap.width, bitmap.height, width, height)
            val canvasSurface = inputSurface
            for (i in 0 until totalFrames) {
                val canvas: Canvas = frameCanvas
                canvas.drawColor(Color.rgb(16, 43, 80))
                    // Gentle fade-in during the opening second; original slide geometry remains intact.
                    paint.alpha = (255f * min(1f, (i + 1f) / frameRate)).toInt()
                    canvas.drawBitmap(bitmap, null, target, paint)
                    val timeMs = i * 1000L / frameRate
                    val imageLayers = layers.filter { it.kind == LayerKind.IMAGE && it.isVisibleAt(timeMs) }
                    imageLayers.forEach { layer ->
                        val image = imageLayerBitmaps[layer.id] ?: return@forEach
                        val transform = TimelineMath.transformAt(layer, timeMs)
                        val maxWidth = width * 0.42f * transform.scale
                        val maxHeight = height * 0.42f * transform.scale
                        val fitted = VideoGeometry.fitRect(image.width, image.height, maxWidth.toInt().coerceAtLeast(1), maxHeight.toInt().coerceAtLeast(1))
                        val drawWidth = fitted.right - fitted.left
                        val drawHeight = fitted.bottom - fitted.top
                        val destinationRect = RectF(
                            transform.x * width - drawWidth / 2f,
                            transform.y * height - drawHeight / 2f,
                            transform.x * width + drawWidth / 2f,
                            transform.y * height + drawHeight / 2f
                        )
                        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            alpha = (255f * transform.opacity).toInt().coerceIn(0, 255)
                        }
                        canvas.save()
                        canvas.rotate(transform.rotationDegrees, transform.x * width, transform.y * height)
                        canvas.drawBitmap(image, null, destinationRect, imagePaint)
                        canvas.restore()
                    }
                    val textLayers = layers.filter { it.kind == LayerKind.TEXT && it.isVisibleAt(timeMs) }
                    textLayers.forEachIndexed { layerIndex, layer ->
                        val rawText = layer.text.orEmpty()
                        val progress = TimelineMath.easedProgress(TimelineMath.progressAt(layer, timeMs), layer.easing)
                        val visibleText = if (layer.typewriter) TimelineMath.revealedText(rawText, progress) else rawText
                        if (visibleText.isNotEmpty()) {
                            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = layer.textColor
                                textSize = (layer.textSizeSp * height / 330f).coerceIn(16f, 240f)
                                typeface = Typeface.create(
                                    when (layer.fontFamily) {
                                        LayerFontFamily.SANS -> "sans-serif"
                                        LayerFontFamily.SERIF -> "serif"
                                        LayerFontFamily.MONOSPACE -> "monospace"
                                    },
                                    if (layer.textBold) Typeface.BOLD else Typeface.NORMAL
                                )
                                setShadowLayer(height * 0.004f, 0f, height * 0.002f, Color.BLACK)
                            }
                            val transform = TimelineMath.transformAt(layer, timeMs)
                            textPaint.alpha = (255f * transform.opacity).toInt().coerceIn(0, 255)
                            val textWidth = (width * 0.90f).toInt().coerceAtLeast(1)
                            val layout = StaticLayout.Builder.obtain(visibleText, 0, visibleText.length, textPaint, textWidth)
                                .setAlignment(when (layer.textAlignment) {
                                    LayerTextAlignment.START -> if (layer.rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
                                    LayerTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                                    LayerTextAlignment.END -> if (layer.rtl) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
                                })
                                .setTextDirection(if (layer.rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                                .setIncludePad(false)
                                .build()
                            canvas.save()
                            canvas.translate(transform.x * width, transform.y * height)
                            canvas.rotate(transform.rotationDegrees)
                            canvas.scale(transform.scale, transform.scale)
                            canvas.translate(-textWidth / 2f, -layout.height / 2f)
                            layout.draw(canvas)
                            canvas.restore()
                        }
                    }
                glRenderer!!.render(frameBitmap!!, i * 1_000_000_000L / frameRate)
                drainEncoder(encoder, bufferInfo, muxer, { index ->
                    trackIndex = index
                    muxerStarted = true
                }, { muxerStarted }, { trackIndex }, false)
                frameIndex = i + 1
                if (frameIndex % frameRate == 0) onProgress(frameIndex * 100 / totalFrames)
            }

            encoder.signalEndOfInputStream()
            val reachedEndOfStream = drainEncoder(encoder, bufferInfo, muxer, { index ->
                trackIndex = index
                muxerStarted = true
            }, { muxerStarted }, { trackIndex }, true)
            if (!reachedEndOfStream) throw IOException("انتهت مهلة انتظار اكتمال ترميز الفيديو")
            if (!muxerStarted || trackIndex < 0) throw IOException("لم ينتج مشفر الفيديو مسارًا صالحًا")
            onProgress(100)
        } finally {
            try { glRenderer?.release() } catch (_: Exception) {}
            try { frameBitmap?.recycle() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { inputSurface?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { outputDescriptor?.close() } catch (_: Exception) {}
            imageLayerBitmaps.values.forEach { try { it.recycle() } catch (_: Exception) {} }
            bitmap.recycle()
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        info: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        onFormat: (Int) -> Unit,
        isMuxerStarted: () -> Boolean,
        outputTrackIndex: () -> Int,
        endOfStream: Boolean
    ): Boolean {
        var idleCount = 0
        while (true) {
            when (val index = encoder.dequeueOutputBuffer(info, if (endOfStream) 1_000 else 0)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) return false
                    if (++idleCount > 300) return false
                }
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (isMuxerStarted()) throw IOException("تغير تنسيق المشفر أكثر من مرة")
                    onFormat(muxer.addTrack(encoder.outputFormat))
                    muxer.start()
                }
                else -> if (index >= 0) {
                    val encoded = encoder.getOutputBuffer(index)
                    if (encoded != null && info.size > 0 && isMuxerStarted() &&
                        info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                    ) {
                        encoded.position(info.offset)
                        encoded.limit(info.offset + info.size)
                        val track = outputTrackIndex()
                        if (track < 0) throw IOException("مسار الفيديو غير جاهز")
                        muxer.writeSampleData(track, encoded, info)
                    }
                    val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    encoder.releaseOutputBuffer(index, false)
                    if (eos) return true
                }
            }
        }
    }

    private fun decodeSlide(context: Context, source: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IOException("تعذر قراءة صورة السلايد")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("ملف الصورة غير صالح أو غير مدعوم")
        }
        // Retain detail for 4K output while limiting memory use for very large source images.
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= 4096 ||
            bounds.outHeight / (sampleSize * 2) >= 4096
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IOException("تعذر فك ترميز صورة السلايد")
    }

    private fun fitRect(sourceWidth: Int, sourceHeight: Int, outputWidth: Int, outputHeight: Int): RectF {
        val fitted = VideoGeometry.fitRect(sourceWidth, sourceHeight, outputWidth, outputHeight)
        return RectF(fitted.left, fitted.top, fitted.right, fitted.bottom)
    }

    private fun bitrateFor(width: Int, height: Int): Int =
        (width.toLong() * height * 5L).coerceIn(2_000_000L, 24_000_000L).toInt()
}
