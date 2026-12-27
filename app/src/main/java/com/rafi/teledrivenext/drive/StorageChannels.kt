package com.rafi.teledrivenext.drive

import android.content.Context
import java.util.Base64

/**
 * Single-channel storage (simplified in 0.9.1 at Rafi's request).
 *
 * TG Drive uses ONE private storage channel and plain uploads. The
 * registry type is kept only so 0.9.0 data migrates safely: any extra
 * channels are unbound locally (never deleted in Telegram) and the
 * remaining channel is forced to Normal mode.
 */
enum class ChannelMode { Normal, EncryptedOnly }

data class StorageChannel(
    val chatId: Long,
    /** Real Telegram channel title, e.g. "TG Drive Storage - Private". */
    val title: String,
    /** Local display label; blank means show the Telegram title. */
    val label: String = "",
    val mode: ChannelMode = ChannelMode.Normal,
    val addedAtMillis: Long = 0L,
) {
    val displayName: String get() = label.ifBlank { title }
    val isEncryptedOnly: Boolean get() = mode == ChannelMode.EncryptedOnly
}

data class ChannelRegistry(
    val accountId: Long = -1L,
    val channels: List<StorageChannel> = emptyList(),
    val activeChatId: Long? = null,
    /** Auto-backup target; null means "use the active channel". */
    val backupChatId: Long? = null,
) {
    fun channel(chatId: Long?): StorageChannel? =
        channels.firstOrNull { it.chatId == chatId }

    fun active(): StorageChannel? =
        channel(activeChatId) ?: channels.firstOrNull()

    fun isRegistered(chatId: Long): Boolean = channels.any { it.chatId == chatId }

    /**
     * 0.9.1 simplification: keep exactly one plain channel. If the active
     * channel was EncryptedOnly and a Normal channel exists, the Normal
     * one wins; otherwise the active/first channel is kept as plain.
     * Other channels are simply unbound locally.
     */
    fun simplifiedToSingle(): ChannelRegistry {
        val chosen = when {
            channels.isEmpty() -> return copy(activeChatId = null, backupChatId = null)
            active()?.mode == ChannelMode.Normal -> active()
            else -> channels.firstOrNull { it.mode == ChannelMode.Normal } ?: active()
        } ?: return copy(activeChatId = null, backupChatId = null)
        return copy(
            channels = listOf(chosen.copy(mode = ChannelMode.Normal)),
            activeChatId = chosen.chatId,
            backupChatId = null,
        )
    }

    /** Binds [channel] as the one storage channel (rediscovery choice). */
    fun add(channel: StorageChannel, makeActive: Boolean = true): ChannelRegistry =
        copy(
            channels = listOf(channel.copy(mode = ChannelMode.Normal)),
            activeChatId = channel.chatId,
            backupChatId = null,
        )

    fun switchTo(chatId: Long): ChannelRegistry =
        if (isRegistered(chatId)) copy(activeChatId = chatId) else this

    fun rename(chatId: Long, label: String): ChannelRegistry = copy(
        channels = channels.map {
            if (it.chatId == chatId) it.copy(label = label.trim()) else it
        },
    )

    /** Modes are gone (0.9.1): the one channel is always Normal/plain. */
    fun setMode(chatId: Long, mode: ChannelMode): ChannelRegistry =
        simplifiedToSingle()

    /** Backup always goes to the one storage channel (0.9.1). */
    fun setBackupTarget(chatId: Long?): ChannelRegistry =
        copy(backupChatId = null)

    /**
     * Unbinds a channel (never deletes it in Telegram). If it was active,
     * the first remaining channel becomes active. If it was the backup
     * target, backup falls back to the active channel.
     */
    fun remove(chatId: Long): ChannelRegistry {
        val remaining = channels.filterNot { it.chatId == chatId }
        val newActive = when {
            activeChatId != chatId && remaining.any { it.chatId == activeChatId } ->
                activeChatId
            else -> remaining.firstOrNull()?.chatId
        }
        return copy(
            channels = remaining,
            activeChatId = newActive,
            backupChatId = backupChatId?.takeIf { id -> remaining.any { it.chatId == id } },
        )
    }

    /** Auto backup uploads to the one storage channel. */
    fun resolveBackupTarget(): StorageChannel? = active()

    companion object {
        /** Migration: the pre-0.9.0 single bound channel becomes Normal+active. */
        fun migrated(accountId: Long, chatId: Long, title: String, nowMillis: Long) =
            ChannelRegistry(
                accountId = accountId,
                channels = listOf(
                    StorageChannel(chatId, title, mode = ChannelMode.Normal,
                        addedAtMillis = nowMillis),
                ),
                activeChatId = chatId,
            )
    }
}

enum class UploadEncryptionDecision { Encrypt, Plain, BlockedNeedsVault }

/** Uploads are always plain (0.9.1: encryption removed at Rafi's request). */
fun uploadEncryptionDecision(
    mode: ChannelMode,
    globalEncryptionEnabled: Boolean,
    vaultConfigured: Boolean,
): UploadEncryptionDecision = UploadEncryptionDecision.Plain

/** Telegram title for a newly created channel, discoverable by search. */
fun channelTitleFor(name: String): String {
    val clean = name.trim().replace(Regex("\\s+"), " ")
    require(clean.isNotEmpty()) { "Channel name must not be blank" }
    return "TG Drive Storage - ${clean.take(80)}"
}

/** Line encoding for app-private prefs; strings are Base64 so any label is safe. */
object ChannelRegistryCodec {
    fun encode(registry: ChannelRegistry): String {
        val sb = StringBuilder()
        sb.append("R\t").append(registry.accountId).append('\t')
            .append(registry.activeChatId ?: 0L).append('\t')
            .append(registry.backupChatId ?: 0L).append('\n')
        registry.channels.forEach { ch ->
            sb.append("C\t").append(ch.chatId).append('\t')
                .append(ch.mode.name).append('\t').append(ch.addedAtMillis).append('\t')
                .append(b64(ch.title)).append('\t').append(b64(ch.label)).append('\n')
        }
        return sb.toString()
    }

    fun decode(text: String?): ChannelRegistry {
        if (text.isNullOrBlank()) return ChannelRegistry()
        var accountId = -1L
        var active: Long? = null
        var backup: Long? = null
        val channels = mutableListOf<StorageChannel>()
        text.lineSequence().forEach { line ->
            val p = line.split('\t')
            when {
                p.size == 4 && p[0] == "R" -> {
                    accountId = p[1].toLongOrNull() ?: -1L
                    active = p[2].toLongOrNull()?.takeIf { it != 0L }
                    backup = p[3].toLongOrNull()?.takeIf { it != 0L }
                }
                p.size == 6 && p[0] == "C" -> runCatching {
                    channels += StorageChannel(
                        chatId = p[1].toLong(),
                        title = unb64(p[4]),
                        label = unb64(p[5]),
                        mode = ChannelMode.entries.firstOrNull { it.name == p[2] }
                            ?: ChannelMode.Normal,
                        addedAtMillis = p[3].toLongOrNull() ?: 0L,
                    )
                }
            }
        }
        val distinct = channels.distinctBy { it.chatId }
        val validActive = active?.takeIf { id -> distinct.any { it.chatId == id } }
            ?: distinct.firstOrNull()?.chatId
        val validBackup = backup?.takeIf { id -> distinct.any { it.chatId == id } }
        return ChannelRegistry(accountId, distinct, validActive, validBackup)
            .simplifiedToSingle()
    }

    private fun b64(s: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))

    private fun unb64(s: String): String =
        if (s.isBlank()) "" else String(Base64.getUrlDecoder().decode(s), Charsets.UTF_8)
}

class ChannelStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("teledrive_channels", Context.MODE_PRIVATE)

    /** Registry for [accountId]; a registry bound to another account is ignored. */
    fun load(accountId: Long): ChannelRegistry {
        val registry = ChannelRegistryCodec.decode(prefs.getString(KEY, null))
        return if (registry.accountId == accountId) registry
        else ChannelRegistry(accountId = accountId)
    }

    fun save(registry: ChannelRegistry) {
        prefs.edit().putString(KEY, ChannelRegistryCodec.encode(registry)).apply()
    }

    private companion object { const val KEY = "channel_registry_v1" }
}
