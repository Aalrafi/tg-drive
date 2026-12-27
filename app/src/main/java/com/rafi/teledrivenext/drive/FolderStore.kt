package com.rafi.teledrivenext.drive

import android.content.Context

/**
 * Virtual-folder metadata, persisted app-private and bound to one
 * Telegram account + storage channel (each channel has its own folders/stars). Local-only in this slice: channel
 * metadata sync/journal is a later phase, so folders do not yet sync
 * across devices.
 */
class FolderStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("teledrive_folders", Context.MODE_PRIVATE)

    private fun key(accountId: Long, chatId: Long) = keyFor(accountId, chatId)

    companion object {
        /** Folder/star state is keyed per account AND per channel (0.9.0). */
        fun keyFor(accountId: Long, chatId: Long) = "folders_${accountId}_$chatId"
    }

    fun load(accountId: Long, chatId: Long): FolderState =
        FolderStateCodec.decode(prefs.getString(key(accountId, chatId), null))

    fun save(accountId: Long, chatId: Long, state: FolderState) {
        prefs.edit().putString(key(accountId, chatId), FolderStateCodec.encode(state)).apply()
    }
}
