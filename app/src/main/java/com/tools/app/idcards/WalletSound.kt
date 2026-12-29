package com.tools.app.idcards

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool

/**
 * Samsung Wallet's card-switch sound, played from the Wallet app installed on the phone (its raw resource
 * `samsungpay_card_swipe`), not copied into Good Utilities: the sound stays Samsung's. Without Wallet it stays silent.
 * Like One UI's own touch sounds, it doesn't play in silent or vibrate mode.
 */
object WalletSound {
    private const val WALLET = "com.samsung.android.spay"
    private var pool: SoundPool? = null
    private var sound = 0
    private var ready = false

    fun load(context: Context) {
        if (pool != null) return
        val res = runCatching { context.createPackageContext(WALLET, 0).resources }.getOrNull() ?: return
        val id = res.getIdentifier("samsungpay_card_swipe", "raw", WALLET).takeIf { it != 0 } ?: return
        val afd = runCatching { res.openRawResourceFd(id) }.getOrNull() ?: return
        pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build().apply {
            setOnLoadCompleteListener { _, _, status -> ready = status == 0 }
            sound = load(afd, 1)
        }
        runCatching { afd.close() }
    }

    fun play(context: Context) {
        val p = pool ?: return
        if (!ready) return
        if (context.getSystemService(AudioManager::class.java)?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        p.play(sound, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        pool?.release(); pool = null; ready = false
    }
}
