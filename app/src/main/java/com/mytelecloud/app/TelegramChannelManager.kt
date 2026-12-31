package com.mytelecloud.app

import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.Context

data class TelegramChannel(
    val chatId: Long,
    val title: String,
    val isSavedMessages: Boolean = false,
    val isGroup: Boolean = false
)

/** How a storage destination should read in any channel/group picker list. */
val TelegramChannel.displayLabel: String
    get() = when {
        isSavedMessages -> "Saved Messages • Personal"
        isGroup -> "$title • Group"
        else -> title
    }

object TelegramChannelManager {
    private val mutableChannels = MutableStateFlow<List<TelegramChannel>>(emptyList())
    val channels = mutableChannels.asStateFlow()
    private var client: Client? = null
    private var applicationContext: Context? = null
    private val mutableSelectedChannel = MutableStateFlow<TelegramChannel?>(null)
    val selectedChannel = mutableSelectedChannel.asStateFlow()
    @Volatile private var loadGeneration = 0
    @Volatile private var savedMessagesUserId: Long = 0L

    private fun readCachedChannels(context: Context): List<TelegramChannel> {
        val raw = context.getSharedPreferences("my_tele_cloud_channels", Context.MODE_PRIVATE)
            .getString("channels", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optLong("chatId")
                    val title = item.optString("title")
                    if (id != 0L && title.isNotBlank()) {
                        add(TelegramChannel(id, title, item.optBoolean("isSavedMessages", false), item.optBoolean("isGroup", false)))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCachedChannels(context: Context, items: List<TelegramChannel>) {
        val array = org.json.JSONArray()
        items.forEach { channel ->
            array.put(org.json.JSONObject().apply {
                put("chatId", channel.chatId)
                put("title", channel.title)
                put("isSavedMessages", channel.isSavedMessages)
                put("isGroup", channel.isGroup)
            })
        }
        context.getSharedPreferences("my_tele_cloud_channels", Context.MODE_PRIVATE)
            .edit().putString("channels", array.toString()).apply()
    }

    fun loadSavedSelection(context: Context) {
        applicationContext = context.applicationContext
        val prefs = context.getSharedPreferences("my_tele_cloud_storage", Context.MODE_PRIVATE)
        val id = prefs.getLong("storage_channel_id", 0L)
        val title = prefs.getString("storage_channel_title", null)
        val isSavedMessages = prefs.getBoolean("storage_is_saved_messages", false)
        mutableSelectedChannel.value = if (id != 0L && !title.isNullOrBlank()) {
            TelegramChannel(id, title, isSavedMessages)
        } else null
        val cached = readCachedChannels(context)
        if (cached.isNotEmpty()) mutableChannels.value = cached
    }

    fun clearSelection(context: Context) {
        context.getSharedPreferences("my_tele_cloud_storage", Context.MODE_PRIVATE)
            .edit().remove("storage_channel_id").remove("storage_channel_title").remove("storage_is_saved_messages").apply()
        mutableSelectedChannel.value = null
        mutableChannels.value = emptyList()
        // Do not show the previous account's channel list to the next account.
        context.getSharedPreferences("my_tele_cloud_channels", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    fun selectChannel(context: Context, channel: TelegramChannel) {
        context.getSharedPreferences("my_tele_cloud_storage", Context.MODE_PRIVATE)
            .edit()
            .putLong("storage_channel_id", channel.chatId)
            .putString("storage_channel_title", channel.title)
            .putBoolean("storage_is_saved_messages", channel.isSavedMessages)
            .apply()
        mutableSelectedChannel.value = channel
    }

    fun loadChannels(telegramClient: Client?, selfUserId: Long? = null) {
        if (telegramClient == null) return
        if (selfUserId != null && selfUserId > 0L) savedMessagesUserId = selfUserId
        client = telegramClient
        val generation = synchronized(this) { ++loadGeneration }
        val context = applicationContext
        // Keep cached channels visible while the fresh Telegram list is loaded.
        if (mutableChannels.value.isEmpty() && context != null) {
            val cached = readCachedChannels(context)
            if (cached.isNotEmpty()) mutableChannels.value = cached
        }

        fun fetchChats() {
        telegramClient.send(TdApi.GetChats(TdApi.ChatListMain(), 200)) { result ->
            if (generation != loadGeneration || telegramClient !== client) return@send
            if (result !is TdApi.Chats) return@send

            val chatIds = result.chatIds.distinct()
            if (chatIds.isEmpty() && savedMessagesUserId <= 0L) {
                mutableChannels.value = emptyList()
                context?.let { persistCachedChannels(it, emptyList()) }
                return@send
            }

            val found = mutableListOf<TelegramChannel>()
            var pending = chatIds.size + if (savedMessagesUserId > 0L) 1 else 0

            fun finishChat() {
                synchronized(found) {
                    pending -= 1
                    if (generation != loadGeneration || telegramClient !== client) return
                    val snapshot = found.sortedBy { it.title.lowercase() }
                    mutableChannels.value = snapshot
                    context?.let { persistCachedChannels(it, snapshot) }
                }
            }

            fun addChannel(chat: TdApi.Chat, isGroup: Boolean = false) {
                synchronized(found) {
                    found.removeAll { it.chatId == chat.id }
                    found.add(TelegramChannel(chat.id, chat.title, isGroup = isGroup))
                }
                val selected = mutableSelectedChannel.value
                if (selected?.chatId == chat.id && selected.title != chat.title) {
                    val refreshedChannel = TelegramChannel(chat.id, chat.title, isGroup = selected.isGroup)
                    mutableSelectedChannel.value = refreshedChannel
                    context?.getSharedPreferences("my_tele_cloud_storage", Context.MODE_PRIVATE)
                        ?.edit()?.putString("storage_channel_title", chat.title)?.apply()
                }
            }

            if (savedMessagesUserId > 0L) {
                telegramClient.send(TdApi.CreatePrivateChat(savedMessagesUserId, true)) { savedResult ->
                    if (generation != loadGeneration || telegramClient !== client) return@send
                    if (savedResult is TdApi.Chat) {
                        synchronized(found) {
                            found.removeAll { it.chatId == savedResult.id }
                            found.add(TelegramChannel(savedResult.id, "Saved Messages", true))
                        }
                        val selected = mutableSelectedChannel.value
                        if (selected?.isSavedMessages == true && selected.chatId != savedResult.id) {
                            val refreshed = TelegramChannel(savedResult.id, "Saved Messages", true)
                            mutableSelectedChannel.value = refreshed
                            context?.getSharedPreferences("my_tele_cloud_storage", Context.MODE_PRIVATE)
                                ?.edit()?.putLong("storage_channel_id", refreshed.chatId)?.apply()
                        }
                    }
                    finishChat()
                }
            }

            chatIds.forEach { chatId ->
                telegramClient.send(TdApi.GetChat(chatId)) { chatResult ->
                    if (generation != loadGeneration || telegramClient !== client) return@send
                    if (chatResult !is TdApi.Chat) {
                        finishChat()
                        return@send
                    }
                    val type = chatResult.type
                    if (type is TdApi.ChatTypeSupergroup) {
                        telegramClient.send(TdApi.GetSupergroup(type.supergroupId)) { groupResult ->
                            if (generation != loadGeneration || telegramClient !== client) return@send
                            if (groupResult is TdApi.Supergroup) {
                                // A supergroup with isChannel = true is a broadcast Channel;
                                // otherwise it's an ordinary (often large/upgraded) Group.
                                addChannel(chatResult, isGroup = !groupResult.isChannel)
                            }
                            finishChat()
                        }
                    } else if (type is TdApi.ChatTypeBasicGroup) {
                        // A small group that hasn't been upgraded to a supergroup yet.
                        addChannel(chatResult, isGroup = true)
                        finishChat()
                    } else {
                        finishChat()
                    }
                }
            }
        }
        }

        // Current TDLib only returns chats it has already loaded, so ask it to load the
        // chat list first (a 404 answer just means "everything is already loaded").
        telegramClient.send(TdApi.LoadChats(TdApi.ChatListMain(), 200)) { _ -> fetchChats() }
    }

    fun refresh() = loadChannels(client)
}
