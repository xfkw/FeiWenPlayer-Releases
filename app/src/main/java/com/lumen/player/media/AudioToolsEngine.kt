package com.lumen.player.media

import android.content.ContentValues
import com.lumen.player.ui.i18n.t
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.media.RingtoneManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.documentfile.provider.DocumentFile
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Parse
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.PsyModel
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class SavedMp3Result(
    val uri: Uri,
    val displayPath: String,
    val fileName: String
)

/**
 * Pure-Java LAME MP3 encoder wrapper (via io.github.raphimc:jump3r) with zero javax.sound dependency.
 */
private class Jump3rMp3Encoder(
    sampleRate: Int,
    private val channels: Int,
    bitrateKbps: Int
) {
    private val lame = Lame()
    private val gfp: LameGlobalFlags
    private val mp3Buf = ByteArray(16384)

    init {
        val ga = GainAnalysis()
        val bs = BitStream()
        val p = Presets()
        val qupvt = QuantizePVT()
        val qu = Quantize()
        val vbr = VBRTag()
        val ver = Version()
        val id3 = ID3Tag()
        val rv = Reservoir()
        val tak = Takehiro()
        val parse = Parse()
        val mpg = MPGLib()
        val intf = Interface()
        val common = Common()
        val gaud = GetAudio()
        val psy = PsyModel()

        lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
        lame.enc.setModules(bs, psy, qupvt, vbr)
        bs.setModules(ga, mpg, ver, vbr)
        id3.setModules(bs, ver)
        p.setModules(lame)
        qu.setModules(bs, rv, qupvt, tak)
        qupvt.setModules(tak, rv, psy)
        rv.setModules(bs)
        tak.setModules(qupvt)
        vbr.setModules(lame, bs, ver)
        gaud.setModules(parse, mpg)
        parse.setModules(ver, id3, p)
        mpg.setModules(intf, common)
        intf.setModules(vbr, common)

        gfp = lame.lame_init().apply {
            num_channels = channels.coerceIn(1, 2)
            in_samplerate = sampleRate
            out_samplerate = sampleRate
            brate = bitrateKbps
            quality = 2
            mode = if (channels <= 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
            VBR = VbrMode.vbr_off
            bWriteVbrTag = false
        }
        id3.id3tag_init(gfp)
        val rc = lame.lame_init_params(gfp)
        require(rc >= 0) { "LAME init failed with code $rc" }
    }

    fun encodePcm16(
        left: IntArray,
        right: IntArray,
        sampleCount: Int,
        out: OutputStream
    ) {
        if (sampleCount <= 0) return
        val needed = (1.25 * sampleCount + 7200).toInt()
        val buf = if (needed <= mp3Buf.size) mp3Buf else ByteArray(needed)
        val written = lame.lame_encode_buffer_int(gfp, left, right, sampleCount, buf, 0, buf.size)
        if (written > 0) {
            out.write(buf, 0, written)
        }
    }

    fun flushAndClose(out: OutputStream) {
        val written = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
        if (written > 0) {
            out.write(mp3Buf, 0, written)
        }
        lame.lame_close(gfp)
    }
}

object AudioToolsEngine {

    /**
     * Converts a local video or audio Uri (optionally clipped to `startMs..endMs`) into a true MP3
     * and writes it either to the user-selected SAF [targetTreeUri] or MediaStore default directory.
     */
    suspend fun transcodeToMp3(
        context: Context,
        sourceUri: Uri,
        outputFileName: String,
        targetTreeUri: Uri?,
        isRingtone: Boolean,
        bitrateKbps: Int = 192,
        startMs: Long = 0L,
        endMs: Long = -1L,
        fadeInOutMs: Long = 0L,
        onProgress: (Float) -> Unit = {}
    ): SavedMp3Result = withContext(Dispatchers.IO) {
        val safeName = ensureMp3Extension(sanitizeFileName(outputFileName))
        val target = openOutputTarget(context, targetTreeUri, isRingtone, safeName)

        try {
            target.outputStream.use { out ->
                encodeUriToMp3Stream(
                    context = context,
                    sourceUri = sourceUri,
                    outputStream = out,
                    bitrateKbps = bitrateKbps,
                    startMs = startMs,
                    endMs = endMs,
                    fadeInOutMs = fadeInOutMs,
                    onProgress = onProgress
                )
            }
            target.finalizeAfterWrite()
            SavedMp3Result(
                uri = target.uri,
                displayPath = target.displayPath,
                fileName = safeName
            )
        } catch (t: Throwable) {
            target.deleteOnError()
            throw t
        }
    }

    private suspend fun encodeUriToMp3Stream(
        context: Context,
        sourceUri: Uri,
        outputStream: OutputStream,
        bitrateKbps: Int,
        startMs: Long,
        endMs: Long,
        fadeInOutMs: Long,
        onProgress: (Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var encoder: Jump3rMp3Encoder? = null

        try {
            extractor.setDataSource(context, sourceUri, null)
            var audioTrackIdx = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    trackFormat = fmt
                    break
                }
            }
            require(audioTrackIdx >= 0 && trackFormat != null) { t("未找到音频轨道，无法转换为 MP3") }

            extractor.selectTrack(audioTrackIdx)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            val totalDurationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            val startUs = (startMs.coerceAtLeast(0L)) * 1000L
            val endUs = if (endMs > startMs) endMs * 1000L else totalDurationUs
            val spanUs = (endUs - startUs).coerceAtLeast(1_000_000L)

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFormat, null, null, 0)
                start()
            }

            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else 44100
            var channelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastReportedPct = -1

            while (!outputDone) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            if (endMs > startMs && ptsUs > endUs + 250_000L) {
                                inputDone = true
                            } else {
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        if (encoder == null) {
                            encoder = Jump3rMp3Encoder(sampleRate, channelCount.coerceIn(1, 2), bitrateKbps)
                        }
                    }
                    outIdx >= 0 -> {
                        if (encoder == null) {
                            encoder = Jump3rMp3Encoder(sampleRate, channelCount.coerceIn(1, 2), bitrateKbps)
                        }
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            val ptsUs = info.presentationTimeUs
                            if (ptsUs >= startUs - 40_000L && (endMs <= startMs || ptsUs <= endUs)) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                val totalShorts = shortBuf.remaining()
                                val ch = channelCount.coerceAtLeast(1)
                                val frames = totalShorts / ch
                                if (frames > 0) {
                                    val left = IntArray(frames)
                                    val right = IntArray(frames)
                                    val fadeGain = computeFadeGain(ptsUs, startUs, endUs, fadeInOutMs * 1000L)
                                    for (f in 0 until frames) {
                                        val lRaw = shortBuf.get().toInt()
                                        val rRaw = if (ch >= 2) shortBuf.get().toInt() else lRaw
                                        for (extra in 2 until ch) shortBuf.get()
                                        val lScaled = if (fadeGain < 0.999f) (lRaw * fadeGain).toInt() else lRaw
                                        val rScaled = if (fadeGain < 0.999f) (rRaw * fadeGain).toInt() else rRaw
                                        left[f] = lScaled shl 16
                                        right[f] = rScaled shl 16
                                    }
                                    encoder.encodePcm16(left, right, frames, outputStream)
                                }
                                val progress = ((ptsUs - startUs).toFloat() / spanUs.toFloat()).coerceIn(0f, 0.99f)
                                val pct = (progress * 100).toInt()
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    onProgress(progress)
                                }
                            }
                            if (endMs > startMs && ptsUs >= endUs) {
                                outputDone = true
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            encoder?.flushAndClose(outputStream)
            encoder = null
            onProgress(1f)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeFadeGain(ptsUs: Long, startUs: Long, endUs: Long, fadeUs: Long): Float {
        if (fadeUs <= 0L) return 1f
        val fromStart = (ptsUs - startUs).coerceAtLeast(0L)
        val toEnd = (endUs - ptsUs).coerceAtLeast(0L)
        val inGain = if (fromStart < fadeUs) fromStart.toFloat() / fadeUs.toFloat() else 1f
        val outGain = if (toEnd < fadeUs) toEnd.toFloat() / fadeUs.toFloat() else 1f
        return min(inGain, outGain).coerceIn(0f, 1f)
    }

    /**
     * Extracts normalized waveform peaks for the Ringtone Clipper visual bar display.
     */
    suspend fun extractWaveform(
        context: Context,
        sourceUri: Uri,
        barCount: Int = 72
    ): List<Float> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, sourceUri, null)
            var audioIdx = -1
            var durationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
                    break
                }
            }
            if (audioIdx < 0 || durationUs <= 0L) {
                return@withContext List(barCount) { idx -> 0.25f + 0.55f * abs(kotlin.math.sin(idx * 0.45f)) }
            }
            extractor.selectTrack(audioIdx)
            val peaks = FloatArray(barCount)
            val stepUs = (durationUs / barCount).coerceAtLeast(50_000L)
            val buf = java.nio.ByteBuffer.allocate(8192)
            for (i in 0 until barCount) {
                extractor.seekTo(i * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val size = extractor.readSampleData(buf, 0)
                if (size > 0) {
                    var sum = 0L
                    val limit = min(size, 512)
                    for (b in 0 until limit) {
                        sum += abs(buf.get(b).toInt())
                    }
                    peaks[i] = (sum.toFloat() / limit / 90f).coerceIn(0.14f, 1f)
                } else {
                    peaks[i] = 0.2f
                }
                buf.clear()
            }
            val maxPeak = peaks.maxOrNull()?.coerceAtLeast(0.25f) ?: 1f
            peaks.map { (it / maxPeak).coerceIn(0.14f, 1f) }
        } catch (_: Throwable) {
            List(barCount) { idx -> 0.25f + 0.55f * abs(kotlin.math.sin(idx * 0.45f)) }
        } finally {
            runCatching { extractor.release() }
        }
    }

    fun canWriteSystemSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun setAsPhoneRingtone(context: Context, mp3Uri: Uri): Boolean {
        return runCatching {
            if (!Settings.System.canWrite(context)) return false
            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                mp3Uri
            )
            true
        }.getOrDefault(false)
    }

    private data class OutputTarget(
        val uri: Uri,
        val displayPath: String,
        val outputStream: OutputStream,
        val finalizeAfterWrite: () -> Unit,
        val deleteOnError: () -> Unit
    )

    private fun openOutputTarget(
        context: Context,
        targetTreeUri: Uri?,
        isRingtone: Boolean,
        fileName: String
    ): OutputTarget {
        if (targetTreeUri != null) {
            val dir = DocumentFile.fromTreeUri(context, targetTreeUri)
                ?: throw IllegalStateException(t("所选文件夹不可访问，请重新选择"))
            val existing = dir.findFile(fileName)
            val finalName = if (existing == null) {
                fileName
            } else {
                val base = fileName.substringBeforeLast('.')
                "${base}_${System.currentTimeMillis() % 10000}.mp3"
            }
            val doc = dir.createFile("audio/mpeg", finalName)
                ?: throw IllegalStateException(t("无法在所选文件夹创建 MP3 文件"))
            val out = context.contentResolver.openOutputStream(doc.uri)
                ?: throw IllegalStateException(t("无法写入所选文件夹"))
            val folderLabel = dir.name ?: t("自定义文件夹")
            return OutputTarget(
                uri = doc.uri,
                displayPath = "$folderLabel/$finalName",
                outputStream = out,
                finalizeAfterWrite = {
                    MediaScannerConnection.scanFile(context, arrayOf(doc.uri.toString()), arrayOf("audio/mpeg"), null)
                },
                deleteOnError = { runCatching { doc.delete() } }
            )
        }

        val relativeDir = if (isRingtone) {
            "${Environment.DIRECTORY_RINGTONES}/FeiWen"
        } else {
            "${Environment.DIRECTORY_MUSIC}/FeiWenMP3"
        }
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.RELATIVE_PATH, relativeDir)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
            if (isRingtone) {
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 0)
            } else {
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
        }
        val resolver = context.contentResolver
        val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException(t("无法在系统音乐目录创建文件"))
        val out = resolver.openOutputStream(itemUri)
            ?: throw IllegalStateException(t("无法打开输出流"))
        return OutputTarget(
            uri = itemUri,
            displayPath = "$relativeDir/$fileName",
            outputStream = out,
            finalizeAfterWrite = {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            },
            deleteOnError = { runCatching { resolver.delete(itemUri, null, null) } }
        )
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "feiw_audio" }
    }

    private fun ensureMp3Extension(name: String): String {
        return if (name.lowercase().endsWith(".mp3")) name else "$name.mp3"
    }
}
