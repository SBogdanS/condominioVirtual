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
    name = "Ana", // TEST_DATA: заменить настоящими данными
    apartment = "Apartamento 3.º Direito", // TEST_DATA: заменить настоящими данными
  )

  fun initialChatMessages(): List<ChatMessage> = listOf(
    ChatMessage(
      id = "msg-1",
      sender = MessageSender.ASSISTANT,
      text = "Olá, Ana! Sou o assistente virtual do condomínio. Em que posso ajudar hoje?", // TEST_DATA: заменить настоящими данными
      timestamp = "10:15",
    ),
    ChatMessage(
      id = "msg-2",
      sender = MessageSender.RESIDENT,
      text = "Bom dia! A que horas é a recolha do lixo hoje?",
      timestamp = "10:16",
    ),
    ChatMessage(
      id = "msg-3",
      sender = MessageSender.ASSISTANT,
      text = "Bom dia! Os contentores devem ser colocados à porta a partir das 20:00. A recolha passa normalmente por volta das 21:30.", // TEST_DATA: заменить настоящими данными (график вывоза мусора)
      timestamp = "10:16",
    ),
    ChatMessage(
      id = "msg-4",
      sender = MessageSender.RESIDENT,
      text = "Obrigada! E qual é o contacto da administração para uma dúvida sobre a garagem?",
      timestamp = "10:17",
    ),
    ChatMessage(
      id = "msg-5",
      sender = MessageSender.ASSISTANT,
      text = "Pode contactar a administração pelo número 210 987 654, de segunda a sexta-feira, das 09:00 às 18:00.", // TEST_DATA: заменить настоящими данными (телефон администрации)
      timestamp = "10:17",
    ),
  )

  fun currentTimeFormatted(date: Date = Date()): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-PT")).format(date)

  fun generateAssistantReply(userQuery: String): String {
    val normalized = userQuery.lowercase(Locale.forLanguageTag("pt-PT"))
    return when {
      "lixo" in normalized || "contentor" in normalized || "recicl" in normalized ->
        "Os contentores do lixo comum devem ser colocados à porta a partir das 20:00. Os ecopontos ficam junto à entrada lateral." // TEST_DATA: заменить настоящими данными (график вывоза мусора)
      "garagem" in normalized || "portão" in normalized || "estacion" in normalized ->
        "Para questões sobre a garagem ou comandos do portão, contacte a administração pelo 210 987 654 (dias úteis, 09:00–18:00)." // TEST_DATA: заменить настоящими данными (телефон администрации)
      "administra" in normalized || "contacto" in normalized || "telefone" in normalized ->
        "O contacto da administração do condomínio é 210 987 654, disponível de segunda a sexta-feira, das 09:00 às 18:00." // TEST_DATA: заменить настоящими данными (телефон администрации)
      "elevador" in normalized || "avaria" in normalized ->
        "Se o elevador apresentar alguma avaria, por favor contacte de imediato a linha de assistência técnica indicada no átrio ou a administração (210 987 654)." // TEST_DATA: заменить настоящими данными (телефон администрации)
      "barulho" in normalized || "ruído" in normalized || "silêncio" in normalized ->
        "O horário de silêncio no prédio aplica-se todos os dias entre as 23:00 e as 07:00, conforme o regulamento interno."
      "quota" in normalized || "pagamento" in normalized || "recibo" in normalized ->
        "As informações sobre quotas e recibos do condomínio podem ser confirmadas junto da administração através do número 210 987 654." // TEST_DATA: заменить настоящими данными (телефон администрации)
      else ->
        "Obrigado pela sua mensagem. Tomei nota da sua questão e recomendo também consultar a administração pelo 210 987 654 caso precise de apoio imediato." // TEST_DATA: заменить настоящими данными (телефон администрации)
    }
  }
}
