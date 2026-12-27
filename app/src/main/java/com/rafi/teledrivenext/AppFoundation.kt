package com.rafi.teledrivenext

/**
 * Honest Phase 3 state: Telegram sign-in plus first usable storage slice
 * (private storage channel, document upload/download/delete).
 * Encryption, biometric lock and sharing are not yet
 * implemented and must not be claimed.
 */
object AppFoundation {
    const val PHASE_LABEL = "Phase 3 \u00B7 Drive UI + folders + auto backup"
    const val TELEGRAM_AUTH_INTEGRATED = true
    const val TELEGRAM_STORAGE_CONNECTED = true
}
