package com.condominiovirtual.app.data

import com.condominiovirtual.app.util.InvitationCodeGenerator
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

object AdminInputValidator {
  const val MAX_NAME_LENGTH = 80
  const val MAX_APARTMENT_LENGTH = 40
  const val MAX_TITLE_LENGTH = 120
  const val MAX_BODY_LENGTH = 2000
  const val MAX_KNOWLEDGE_TEXT_LENGTH = 20000
  const val WHATSAPP_PREFIX = "https://chat.whatsapp.com/"

  fun isValidName(name: String): Boolean {
    val trimmed = name.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_NAME_LENGTH
  }

  fun isValidApartment(apartment: String): Boolean {
    val trimmed = apartment.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_APARTMENT_LENGTH
  }

  fun isValidTitle(title: String): Boolean {
    val trimmed = title.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_TITLE_LENGTH
  }

  fun isValidAvisoBody(body: String): Boolean {
    val trimmed = body.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_BODY_LENGTH
  }

  fun isValidKnowledgeText(text: String): Boolean {
    val trimmed = text.trim()
    return trimmed.isNotEmpty() && trimmed.length <= MAX_KNOWLEDGE_TEXT_LENGTH
  }

  fun isValidWhatsappUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith(WHATSAPP_PREFIX) && trimmed.length > WHATSAPP_PREFIX.length
  }
}

interface AdminRepository {
  suspend fun createResident(name: String, apartment: String): Result<String>
  suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>>
  suspend fun setResidentActive(code: String, active: Boolean): Result<Unit>
  suspend fun saveKnowledge(title: String, text: String): Result<Unit>
  suspend fun setWhatsappUrl(url: String): Result<Unit>
  suspend fun writeLog(action: String, summary: String): Result<Unit>
}

class FirestoreAdminRepository : AdminRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override suspend fun createResident(name: String, apartment: String): Result<String> {
    val trimmedName = name.trim()
    val trimmedApartment = apartment.trim()
    if (!AdminInputValidator.isValidName(trimmedName)) {
      return Result.failure(IllegalArgumentException("Nome inválido."))
    }
    if (!AdminInputValidator.isValidApartment(trimmedApartment)) {
      return Result.failure(IllegalArgumentException("Apartamento inválido."))
    }

    return try {
      val code = InvitationCodeGenerator.generateUniqueCode(maxAttempts = 5) { candidate ->
        firestore.collection("residents").document(candidate).get().await().exists()
      } ?: return Result.failure(Exception("Não foi possível gerar um código único após 5 tentativas."))

      val data = hashMapOf(
        "name" to trimmedName,
        "apartment" to trimmedApartment,
        "active" to true,
        "role" to "resident",
      )
      firestore.collection("residents").document(code).set(data).await()
      writeLog("addResident", "Criado morador $trimmedName, $trimmedApartment")
      Result.success(code)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>> {
    return try {
      val snapshot = firestore.collection("residents").get().await()
      val trimmedName = name.trim().lowercase()
      val normalizedApartment = normalizeApartment(apartment)

      val matches = snapshot.documents.map { doc ->
        val docName = doc.getString("name") ?: ""
        val docApartment = doc.getString("apartment") ?: ""
        val docActive = doc.getBoolean("active") ?: true
        val docRole = doc.getString("role") ?: "resident"
        ResidentProfile(docName, docApartment, docRole, doc.id, docActive)
      }.filter { res ->
        val nameMatch = trimmedName.isEmpty() || res.name.lowercase().contains(trimmedName)
        val aptMatch = normalizedApartment.isEmpty() ||
          normalizeApartment(res.apartment).contains(normalizedApartment)
        nameMatch && aptMatch
      }
      Result.success(matches)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun normalizeApartment(raw: String): String =
    raw.trim().lowercase().replace(".º", "º").replace(".ª", "ª")

  override suspend fun setResidentActive(code: String, active: Boolean): Result<Unit> {
    return try {
      val doc = firestore.collection("residents").document(code).get().await()
      if (!doc.exists()) return Result.failure(Exception("Morador não encontrado."))
      val role = doc.getString("role") ?: "resident"
      if (role == "admin" && !active) {
        return Result.failure(Exception("Não é possível desativar administradores."))
      }
      firestore.collection("residents").document(code).update("active", active).await()
      val resName = doc.getString("name") ?: ""
      val resApt = doc.getString("apartment") ?: ""
      val actionText = if (active) "Ativado" else "Desativado"
      writeLog("setResidentActive", "$actionText morador $resName, $resApt")
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun saveKnowledge(title: String, text: String): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedText = text.trim()
    if (!AdminInputValidator.isValidTitle(trimmedTitle)) {
      return Result.failure(IllegalArgumentException("Título inválido."))
    }
    if (!AdminInputValidator.isValidKnowledgeText(trimmedText)) {
      return Result.failure(IllegalArgumentException("Texto inválido."))
    }

    return try {
      val snapshot = firestore.collection("knowledge").get().await()
      val existingDoc = snapshot.documents.find {
        (it.getString("title") ?: "").trim().equals(trimmedTitle, ignoreCase = true)
      }

      if (existingDoc != null) {
        val currentOrder = existingDoc.getLong("order") ?: 1L
        val data = hashMapOf(
          "title" to trimmedTitle,
          "text" to trimmedText,
          "order" to currentOrder,
        )
        firestore.collection("knowledge").document(existingDoc.id).set(data).await()
      } else {
        val maxOrder = snapshot.documents.mapNotNull { it.getLong("order") }.maxOrNull() ?: 0L
        val data = hashMapOf(
          "title" to trimmedTitle,
          "text" to trimmedText,
          "order" to maxOrder + 1,
        )
        firestore.collection("knowledge").document().set(data).await()
      }
      writeLog("saveKnowledge", "Guardado documento na base de conhecimento: $trimmedTitle")
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun setWhatsappUrl(url: String): Result<Unit> {
    val trimmedUrl = url.trim()
    if (!AdminInputValidator.isValidWhatsappUrl(trimmedUrl)) {
      return Result.failure(IllegalArgumentException("URL inválido do WhatsApp."))
    }
    return try {
      firestore.collection("config").document("app")
        .set(mapOf("whatsappGroupUrl" to trimmedUrl), SetOptions.merge())
        .await()
      writeLog("setWhatsappUrl", "Atualizada ligação do WhatsApp")
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override suspend fun writeLog(action: String, summary: String): Result<Unit> {
    return try {
      val data = hashMapOf(
        "action" to action,
        "summary" to summary,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      firestore.collection("adminLog").document().set(data).await()
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}

class FakeAdminRepository(
  initialResidents: List<ResidentProfile> = emptyList(),
  var shouldFail: Boolean = false,
) : AdminRepository {
  private val _residents = mutableListOf<ResidentProfile>().apply { addAll(initialResidents) }
  val residents: List<ResidentProfile> get() = _residents.toList()
  val logs = mutableListOf<Pair<String, String>>()
  val knowledgeBase = mutableMapOf<String, String>()
  var whatsappUrl: String = ""

  override suspend fun createResident(name: String, apartment: String): Result<String> {
    val trimmedName = name.trim()
    val trimmedApartment = apartment.trim()
    if (!AdminInputValidator.isValidName(trimmedName)) {
      return Result.failure(IllegalArgumentException("Nome inválido."))
    }
    if (!AdminInputValidator.isValidApartment(trimmedApartment)) {
      return Result.failure(IllegalArgumentException("Apartamento inválido."))
    }
    if (shouldFail) return Result.failure(Exception("Erro ao criar morador."))
    val code = "FAKE${_residents.size + 1}"
    val profile = ResidentProfile(trimmedName, trimmedApartment, role = "resident", code = code)
    _residents.add(profile)
    writeLog("addResident", "Criado morador $trimmedName, $trimmedApartment")
    return Result.success(code)
  }

  override suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>> {
    if (shouldFail) return Result.failure(Exception("Erro ao procurar morador."))
    val trimmedName = name.trim().lowercase()
    val normalizedApartment = apartment.trim().lowercase().replace(".º", "º").replace(".ª", "ª")
    val matches = _residents.filter { res ->
      val nMatch = trimmedName.isEmpty() || res.name.lowercase().contains(trimmedName)
      val resApt = res.apartment.trim().lowercase().replace(".º", "º").replace(".ª", "ª")
      val aMatch = normalizedApartment.isEmpty() || resApt.contains(normalizedApartment)
      nMatch && aMatch
    }
    return Result.success(matches)
  }

  override suspend fun setResidentActive(code: String, active: Boolean): Result<Unit> {
    if (shouldFail) return Result.failure(Exception("Erro ao atualizar morador."))
    val index = _residents.indexOfFirst { it.code == code }
    if (index == -1) return Result.failure(Exception("Morador não encontrado."))
    val current = _residents[index]
    if (current.role == "admin" && !active) {
      return Result.failure(Exception("Não é possível desativar administradores."))
    }
    _residents[index] = current.copy(active = active)
    val actionText = if (active) "Ativado" else "Desativado"
    writeLog("setResidentActive", "$actionText morador ${current.name}, ${current.apartment}")
    return Result.success(Unit)
  }

  override suspend fun saveKnowledge(title: String, text: String): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedText = text.trim()
    if (!AdminInputValidator.isValidTitle(trimmedTitle)) {
      return Result.failure(IllegalArgumentException("Título inválido."))
    }
    if (!AdminInputValidator.isValidKnowledgeText(trimmedText)) {
      return Result.failure(IllegalArgumentException("Texto inválido."))
    }
    if (shouldFail) return Result.failure(Exception("Erro ao guardar."))
    knowledgeBase[trimmedTitle] = trimmedText
    writeLog("saveKnowledge", "Guardado documento na base de conhecimento: $trimmedTitle")
    return Result.success(Unit)
  }

  override suspend fun setWhatsappUrl(url: String): Result<Unit> {
    val trimmedUrl = url.trim()
    if (!AdminInputValidator.isValidWhatsappUrl(trimmedUrl)) {
      return Result.failure(IllegalArgumentException("URL inválido."))
    }
    if (shouldFail) return Result.failure(Exception("Erro ao atualizar ligação."))
    whatsappUrl = trimmedUrl
    writeLog("setWhatsappUrl", "Atualizada ligação do WhatsApp")
    return Result.success(Unit)
  }

  override suspend fun writeLog(action: String, summary: String): Result<Unit> {
    logs.add(action to summary)
    return Result.success(Unit)
  }
}
