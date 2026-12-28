package com.condominiovirtual.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MessageSender {
  ASSISTANT,
  RESIDENT,
}

data class ChatMessage(
  val id: String,
  val sender: MessageSender,
  val text: String,
  val timestamp: String,
  val createdAtMs: Long = System.currentTimeMillis(),
)

object CondominioRepository {
  var authRepository: AuthRepository = FirebaseAuthRepository()
  var avisosRepository: AvisosRepository = FirestoreAvisosRepository()
  var ocorrenciasRepository: OcorrenciasRepository = FirestoreOcorrenciasRepository()
  var configRepository: ConfigRepository = FirestoreConfigRepository()
  var assistantRepository: AssistantRepository = FirebaseAssistantRepository()
  var adminRepository: AdminRepository = FirestoreAdminRepository()
  var adminAgentRepository: AdminAgentRepository = FirebaseAdminAgentRepository()
  var chatCacheStore: ChatCacheStore = InMemoryChatCacheStore()

  val defaultResident = ResidentProfile(
    name = "Residente",
    apartment = "Condomínio",
  )

  fun initialChatMessages(residentName: String = ""): List<ChatMessage> {
    val cleanName = residentName.trim()
    val greeting = if (cleanName.isNotEmpty() && cleanName != defaultResident.name) {
      "Olá, $cleanName! Sou o assistente virtual do condomínio. Em que posso ajudar hoje?"
    } else {
      "Olá! Sou o assistente virtual do condomínio. Em que posso ajudar hoje?"
    }
    return listOf(
      ChatMessage(
        id = "msg-welcome",
        sender = MessageSender.ASSISTANT,
        text = greeting,
        timestamp = currentTimeFormatted(),
      ),
    )
  }

  fun currentTimeFormatted(date: Date = Date()): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-PT")).format(date)
}
