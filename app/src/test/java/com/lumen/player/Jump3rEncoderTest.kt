package com.lumen.player

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.sin

class Jump3rEncoderTest {
    @Test
    fun encodesSineWaveToValidMp3Frames() {
        val lame = Lame()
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

        val gfp = lame.lame_init().apply {
            num_channels = 2
            in_samplerate = 44100
            out_samplerate = 44100
            brate = 192
            quality = 2
            mode = MPEGMode.JOINT_STEREO
            VBR = VbrMode.vbr_off
            bWriteVbrTag = false
        }
        id3.id3tag_init(gfp)
        val rc = lame.lame_init_params(gfp)
        assertTrue("lame_init_params rc=$rc", rc >= 0)

        val frames = 44100 / 2 // 0.5s sine wave
        val left = IntArray(frames) { i -> ((sin(i * 0.06) * 16000).toInt()) shl 16 }
        val right = IntArray(frames) { i -> ((sin(i * 0.06) * 16000).toInt()) shl 16 }
        val mp3Buf = ByteArray((1.25 * frames + 7200).toInt())
        val out = ByteArrayOutputStream()

        val encoded = lame.lame_encode_buffer_int(gfp, left, right, frames, mp3Buf, 0, mp3Buf.size)
        assertTrue("encoded=$encoded", encoded > 0)
        out.write(mp3Buf, 0, encoded)

        val flushed = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
        if (flushed > 0) out.write(mp3Buf, 0, flushed)
        lame.lame_close(gfp)

        val bytes = out.toByteArray()
        assertTrue("mp3 bytes=${bytes.size}", bytes.size > 4000)
        // Check MP3 frame sync (0xFF 0xE0+)
        assertTrue("first byte=${bytes[0].toInt() and 0xFF}", (bytes[0].toInt() and 0xFF) == 0xFF)
    }
}
