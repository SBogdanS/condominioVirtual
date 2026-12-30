package com.condominiovirtual.app.data

import android.content.Context
import android.util.Log
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class CachedChatMessage(
  val id: String,
  val sender: String,
  val text: String,
  val timestamp: String,
  val createdAtMs: Long,
)

@Serializable
private data class CachedProposedAction(
  val type: String,
  val name: String = "",
  val apartment: String = "",
  val active: Boolean = false,
  val title: String = "",
  val text: String = "",
  val url: String = "",
  val body: String = "",
)

@Serializable
private data class CachedAdminChatMessage(
  val id: String,
  val sender: String,
  val text: String,
  val timestamp: String,
  val createdAtMs: Long,
  val proposedAction: CachedProposedAction? = null,
  val functionCallId: String? = null,
  val actionCompleted: Boolean = false,
  val actionResultText: String? = null,
)

interface ChatCacheStore {
  fun loadAssistantMessages(userKey: String, nowMs: Long = System.currentTimeMillis()): List<ChatMessage>
  fun saveAssistantMessages(userKey: String, messages: List<ChatMessage>, nowMs: Long = System.currentTimeMillis())
  fun loadAdminMessages(userKey: String, nowMs: Long = System.currentTimeMillis()): List<AdminChatMessage>
  fun saveAdminMessages(userKey: String, messages: List<AdminChatMessage>, nowMs: Long = System.currentTimeMillis())

  companion object {
    const val RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L

    internal fun pruneAssistant(messages: List<ChatMessage>, nowMs: Long): List<ChatMessage> =
      messages.filter { nowMs - it.createdAtMs <= RETENTION_MS }

    internal fun pruneAdmin(messages: List<AdminChatMessage>, nowMs: Long): List<AdminChatMessage> =
      messages.filter { nowMs - it.createdAtMs <= RETENTION_MS }
  }
}

class InMemoryChatCacheStore : ChatCacheStore {
  private val assistantChats = mutableMapOf<String, List<ChatMessage>>()
  private val adminChats = mutableMapOf<String, List<AdminChatMessage>>()

  override fun loadAssistantMessages(userKey: String, nowMs: Long): List<ChatMessage> {
    val pruned = ChatCacheStore.pruneAssistant(assistantChats[userKey].orEmpty(), nowMs)
    assistantChats[userKey] = pruned
    return pruned
  }

  override fun saveAssistantMessages(userKey: String, messages: List<ChatMessage>, nowMs: Long) {
    assistantChats[userKey] = ChatCacheStore.pruneAssistant(messages, nowMs)
  }

  override fun loadAdminMessages(userKey: String, nowMs: Long): List<AdminChatMessage> {
    val pruned = ChatCacheStore.pruneAdmin(adminChats[userKey].orEmpty(), nowMs)
    adminChats[userKey] = pruned
    return pruned
  }

  override fun saveAdminMessages(userKey: String, messages: List<AdminChatMessage>, nowMs: Long) {
    adminChats[userKey] = ChatCacheStore.pruneAdmin(messages, nowMs)
  }
}

class FileChatCacheStore(
  context: Context,
  private val directory: File = File(context.applicationContext.filesDir, "chat_cache"),
) : ChatCacheStore {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private companion object {
    const val TAG = "FileChatCacheStore"
  }

  private fun safeFileName(prefix: String, userKey: String): File {
    if (!directory.exists()) directory.mkdirs()
    val sanitized = userKey.trim().ifBlank { "default" }
      .replace(Regex("[^a-zA-Z0-9_-]"), "_")
      .take(48)
    return File(directory, "${prefix}_${sanitized}.json")
  }

  override fun loadAssistantMessages(userKey: String, nowMs: Long): List<ChatMessage> {
    return try {
      val file = safeFileName("assistant_chat", userKey)
      if (!file.exists()) return emptyList()
      val cached = json.decodeFromString<List<CachedChatMessage>>(file.readText())
      val restored = cached.map { item ->
        ChatMessage(
          id = item.id,
          sender = parseSender(item.sender),
          text = item.text,
          timestamp = item.timestamp,
          createdAtMs = item.createdAtMs,
        )
      }
      val pruned = ChatCacheStore.pruneAssistant(restored, nowMs)
      if (pruned.size != restored.size) {
        saveAssistantMessages(userKey, pruned, nowMs)
      }
      pruned
    } catch (e: Exception) {
      Log.w(TAG, "Failed to load assistant chat cache", e)
      emptyList()
    }
  }

  override fun saveAssistantMessages(userKey: String, messages: List<ChatMessage>, nowMs: Long) {
    try {
      val pruned = ChatCacheStore.pruneAssistant(messages, nowMs)
      val payload = pruned.map { msg ->
        CachedChatMessage(
          id = msg.id,
          sender = msg.sender.name,
          text = msg.text,
          timestamp = msg.timestamp,
          createdAtMs = msg.createdAtMs,
        )
      }
      safeFileName("assistant_chat", userKey).writeText(json.encodeToString(payload))
    } catch (e: Exception) {
      Log.w(TAG, "Failed to save assistant chat cache", e)
    }
  }

  override fun loadAdminMessages(userKey: String, nowMs: Long): List<AdminChatMessage> {
    return try {
      val file = safeFileName("admin_chat", userKey)
      if (!file.exists()) return emptyList()
      val cached = json.decodeFromString<List<CachedAdminChatMessage>>(file.readText())
      val restored = cached.map { item ->
        AdminChatMessage(
          id = item.id,
          sender = parseSender(item.sender),
          text = item.text,
          timestamp = item.timestamp,
          proposedAction = item.proposedAction?.toDomain(),
          functionCallId = item.functionCallId,
          actionCompleted = item.actionCompleted,
          actionResultText = item.actionResultText,
          createdAtMs = item.createdAtMs,
        )
      }
      val pruned = ChatCacheStore.pruneAdmin(restored, nowMs)
      if (pruned.size != restored.size) {
        saveAdminMessages(userKey, pruned, nowMs)
      }
      pruned
    } catch (e: Exception) {
      Log.w(TAG, "Failed to load admin chat cache", e)
      emptyList()
    }
  }

  override fun saveAdminMessages(userKey: String, messages: List<AdminChatMessage>, nowMs: Long) {
    try {
      val pruned = ChatCacheStore.pruneAdmin(messages, nowMs)
      val payload = pruned.map { msg ->
        CachedAdminChatMessage(
          id = msg.id,
          sender = msg.sender.name,
          text = msg.text,
          timestamp = msg.timestamp,
          createdAtMs = msg.createdAtMs,
          proposedAction = msg.proposedAction?.toCached(),
          functionCallId = msg.functionCallId,
          actionCompleted = msg.actionCompleted,
          actionResultText = msg.actionResultText,
        )
      }
      safeFileName("admin_chat", userKey).writeText(json.encodeToString(payload))
    } catch (e: Exception) {
      Log.w(TAG, "Failed to save admin chat cache", e)
    }
  }

  private fun parseSender(raw: String): MessageSender =
    if (raw == MessageSender.RESIDENT.name) MessageSender.RESIDENT else MessageSender.ASSISTANT

  private fun ProposedAction.toCached(): CachedProposedAction = when (this) {
    is ProposedAction.AddResident ->
      CachedProposedAction(type = functionName, name = name, apartment = apartment)
    is ProposedAction.SetResidentActive ->
      CachedProposedAction(type = functionName, name = name, apartment = apartment, active = active)
    is ProposedAction.ResetResidentCode ->
      CachedProposedAction(type = functionName, name = name, apartment = apartment)
    is ProposedAction.UnbindDevice ->
      CachedProposedAction(type = functionName, name = name, apartment = apartment)
    is ProposedAction.DeleteResident ->
      CachedProposedAction(type = functionName, name = name, apartment = apartment)
    is ProposedAction.SaveKnowledge ->
      CachedProposedAction(type = functionName, title = title, text = text)
    is ProposedAction.SetWhatsappUrl ->
      CachedProposedAction(type = functionName, url = url)
    is ProposedAction.PublishAviso ->
      CachedProposedAction(type = functionName, title = title, body = body)
  }

  private fun CachedProposedAction.toDomain(): ProposedAction? = when (type) {
    "addResident" -> ProposedAction.AddResident(name, apartment)
    "setResidentActive" -> ProposedAction.SetResidentActive(name, apartment, active)
    "resetResidentCode" -> ProposedAction.ResetResidentCode(name, apartment)
    "unbindDevice" -> ProposedAction.UnbindDevice(name, apartment)
    "deleteResident" -> ProposedAction.DeleteResident(name, apartment)
    "saveKnowledge" -> ProposedAction.SaveKnowledge(title, text)
    "setWhatsappUrl" -> ProposedAction.SetWhatsappUrl(url)
    "publishAviso" -> ProposedAction.PublishAviso(title, body)
    else -> null
  }
}
