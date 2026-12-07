package com.floatneko.mobile.service

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import com.floatneko.mobile.R

class SoundEffects(context: Context) {
    private val pool: SoundPool
    private var sendId = 0
    private var receiveId = 0
    private var completeId = 0

    @Volatile
    private var sendReady = false

    @Volatile
    private var receiveReady = false

    @Volatile
    private var lastReceiveMs = 0L

    @Volatile
    private var completeReady = false

    private var lastCompleteMs = -350L

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                if (sampleId == sendId) sendReady = true
                if (sampleId == receiveId) receiveReady = true
                if (sampleId == completeId) completeReady = true
            }
        }
        runCatching {
            sendId = pool.load(context, R.raw.sfx_send, 1)
            receiveId = pool.load(context, R.raw.sfx_receive, 1)
            completeId = pool.load(context, R.raw.sfx_complete, 1)
        }
    }

    fun playSend() {
        if (sendReady && sendId != 0) {
            runCatching { pool.play(sendId, 0.52f, 0.52f, 1, 0, 1.0f) }
        }
    }

    fun playReceive() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastReceiveMs < 180L) return
        lastReceiveMs = now
        if (receiveReady && receiveId != 0) {
            runCatching { pool.play(receiveId, 0.58f, 0.58f, 1, 0, 1.0f) }
        }
    }

    fun playCompletionChime() {
        val now = SystemClock.elapsedRealtime()
        if (!completeReady || completeId == 0 || now - lastCompleteMs < 350L) return
        lastCompleteMs = now
        runCatching { pool.play(completeId, 0.68f, 0.68f, 1, 0, 1.0f) }
    }

    fun release() {
        runCatching { pool.release() }
    }
}
