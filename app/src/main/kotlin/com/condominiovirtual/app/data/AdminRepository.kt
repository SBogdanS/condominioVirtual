package com.condominiovirtual.app.data

import com.condominiovirtual.app.util.InvitationCodeGenerator
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

interface AdminRepository {
  suspend fun createResident(name: String, apartment: String): Result<String>
  suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>>
  suspend fun setResidentActive(code: String, active: Boolean): Result<Unit>
  suspend fun resetResidentCode(oldCode: String, name: String, apartment: String): Result<String>
  suspend fun unbindDevice(code: String): Result<Unit>
  suspend fun deleteResident(code: String, name: String, apartment: String): Result<Unit>
  suspend fun saveKnowledge(title: String, text: String): Result<Unit>
  suspend fun setWhatsappUrl(url: String): Result<Unit>
  suspend fun writeLog(action: String, summary: String): Result<Unit>
}

class FirestoreAdminRepository(
  private val onAccessDenied: suspend () -> Unit = {},
) : AdminRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override suspend fun createResident(name: String, apartment: String): Result<String> {
    val trimmedName = name.trim()
    val trimmedApartment = apartment.trim()
    if (trimmedName.isEmpty() || trimmedName.length > 80) {
      return Result.failure(IllegalArgumentException("Nome inválido."))
    }
    if (trimmedApartment.isEmpty() || trimmedApartment.length > 40) {
      return Result.failure(IllegalArgumentException("Apartamento inválido."))
    }

    return try {
      for (attempt in 1..5) {
        val code = InvitationCodeGenerator.generateCode(8)
        val doc = firestore.collection("residents").document(code).get().await()
        if (!doc.exists()) {
          val data = hashMapOf(
            "name" to trimmedName,
            "apartment" to trimmedApartment,
            "active" to true,
            "role" to "resident",
          )
          firestore.collection("residents").document(code).set(data).await()
          writeLog("addResident", "Criado morador $trimmedName, $trimmedApartment")
          return Result.success(code)
        }
      }
      Result.failure(Exception("Não foi possível gerar um código único após 5 tentativas."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>> {
    return try {
      val snapshot = firestore.collection("residents").get().await()
      val trimmedName = name.trim().lowercase()
      val trimmedApartment = apartment.trim().lowercase().replace(".", "")

      val matches = snapshot.documents.mapNotNull { doc ->
        val docName = doc.getString("name") ?: ""
        val docApartment = doc.getString("apartment") ?: ""
        val docRole = doc.getString("role") ?: "resident"
        val docActive = doc.getBoolean("active") == true
        ResidentProfile(docName, docApartment, docRole, doc.id, active = docActive)
      }.filter { res ->
        val resAptClean = res.apartment.lowercase().replace(".", "")
        val nameMatch = trimmedName.isEmpty() || res.name.lowercase().contains(trimmedName)
        val aptMatch = trimmedApartment.isEmpty() || resAptClean.contains(trimmedApartment)
        nameMatch && aptMatch
      }
      Result.success(matches)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun resetResidentCode(oldCode: String, name: String, apartment: String): Result<String> {
    val trimmedName = name.trim()
    val trimmedApartment = apartment.trim()

    return try {
      val oldDoc = firestore.collection("residents").document(oldCode).get().await()
      if (!oldDoc.exists()) return Result.failure(Exception("Morador não encontrado."))
      val role = oldDoc.getString("role") ?: "resident"
      if (role == "admin") {
        return Result.failure(Exception("Não é possível alterar códigos de administradores."))
      }

      for (attempt in 1..5) {
        val newCode = InvitationCodeGenerator.generateCode(8)
        val newDoc = firestore.collection("residents").document(newCode).get().await()
        if (!newDoc.exists()) {
          val batch = firestore.batch()
          val newResRef = firestore.collection("residents").document(newCode)
          val oldResRef = firestore.collection("residents").document(oldCode)
          val oldBindingRef = firestore.collection("bindings").document(oldCode)
          val logRef = firestore.collection("adminLog").document()

          batch.set(newResRef, hashMapOf(
            "name" to trimmedName,
            "apartment" to trimmedApartment,
            "active" to true,
            "role" to "resident",
          ))
          batch.delete(oldResRef)
          batch.delete(oldBindingRef)
          batch.set(logRef, hashMapOf(
            "action" to "resetResidentCode",
            "summary" to "Gerado novo código e eliminado o registo anterior de $trimmedName, $trimmedApartment",
            "createdAt" to FieldValue.serverTimestamp(),
          ))

          batch.commit().await()
          return Result.success(newCode)
        }
      }
      Result.failure(Exception("Não foi possível gerar um código único após 5 tentativas."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun unbindDevice(code: String): Result<Unit> {
    return try {
      val residentDoc = firestore.collection("residents").document(code).get().await()
      if (!residentDoc.exists()) return Result.failure(Exception("Morador não encontrado."))
      val role = residentDoc.getString("role") ?: "resident"
      if (role == "admin") {
        return Result.failure(Exception("Não é possível libertar o telemóvel de administradores."))
      }
      val resName = residentDoc.getString("name") ?: ""
      val resApt = residentDoc.getString("apartment") ?: ""

      val batch = firestore.batch()
      val bindingRef = firestore.collection("bindings").document(code)
      val logRef = firestore.collection("adminLog").document()
      batch.delete(bindingRef)
      batch.set(logRef, hashMapOf(
        "action" to "unbindDevice",
        "summary" to "Libertado o telemóvel de $resName, $resApt",
        "createdAt" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun deleteResident(code: String, name: String, apartment: String): Result<Unit> {
    return try {
      val resDoc = firestore.collection("residents").document(code).get().await()
      if (!resDoc.exists()) return Result.failure(Exception("Morador não encontrado."))
      val role = resDoc.getString("role") ?: "resident"
      if (role == "admin") {
        return Result.failure(Exception("Não é possível eliminar administradores."))
      }

      val trimmedCode = code.trim()
      val usersSnapshot = firestore.collection("users").whereEqualTo("residentCode", trimmedCode).get().await()
      val occSnapshot = firestore.collection("ocorrencias").whereEqualTo("residentCode", trimmedCode).get().await()
      val photoIds = occSnapshot.documents.map { it.id }

      val photoDocs = coroutineScope {
        photoIds.map { id ->
          async {
            val pDoc = firestore.collection("ocorrenciasFotos").document(id).get().await()
            if (pDoc.exists()) pDoc.reference else null
          }
        }.awaitAll().filterNotNull()
      }

      val avisosSnapshot = firestore.collection("avisos").get().await()
      val allOcorrenciasSnapshot = firestore.collection("ocorrencias").get().await()

      val batch = firestore.batch()
      val resRef = firestore.collection("residents").document(trimmedCode)
      val bindingRef = firestore.collection("bindings").document(trimmedCode)
      val logRef = firestore.collection("adminLog").document()

      batch.delete(resRef)
      batch.delete(bindingRef)

      usersSnapshot.documents.forEach { batch.delete(it.reference) }
      occSnapshot.documents.forEach { batch.delete(it.reference) }
      photoDocs.forEach { batch.delete(it) }

      avisosSnapshot.documents.forEach { doc ->
        val ref = doc.reference
        val readByMap = doc.get("readBy") as? Map<*, *>
        val reactionsMap = doc.get("reactions") as? Map<*, *>
        if (readByMap != null && readByMap.containsKey(trimmedCode)) {
          batch.update(ref, FieldPath.of("readBy", trimmedCode), FieldValue.delete())
        }
        if (reactionsMap != null && reactionsMap.containsKey(trimmedCode)) {
          batch.update(ref, FieldPath.of("reactions", trimmedCode), FieldValue.delete())
        }
      }

      allOcorrenciasSnapshot.documents.forEach { doc ->
        val ref = doc.reference
        val reactionsMap = doc.get("reactions") as? Map<*, *>
        if (reactionsMap != null && reactionsMap.containsKey(trimmedCode)) {
          batch.update(ref, FieldPath.of("reactions", trimmedCode), FieldValue.delete())
        }
      }

      batch.set(logRef, hashMapOf(
        "action" to "deleteResident",
        "summary" to "Eliminada conta de morador e respetivos dados (RGPD)",
        "createdAt" to FieldValue.serverTimestamp(),
      ))

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun saveKnowledge(title: String, text: String): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedText = text.trim()
    if (trimmedTitle.isEmpty() || trimmedTitle.length > 120) {
      return Result.failure(IllegalArgumentException("Título inválido."))
    }
    if (trimmedText.isEmpty() || trimmedText.length > 20000) {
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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }

  override suspend fun setWhatsappUrl(url: String): Result<Unit> {
    val trimmedUrl = url.trim()
    if (!trimmedUrl.startsWith("https://chat.whatsapp.com/")) {
      return Result.failure(IllegalArgumentException("URL inválido do WhatsApp."))
    }
    return try {
      firestore.collection("config").document("app")
        .set(mapOf("whatsappGroupUrl" to trimmedUrl), SetOptions.merge())
        .await()
      writeLog("setWhatsappUrl", "Atualizada ligação do WhatsApp")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(e)
    }
  }
}

class FakeAdminRepository(
  initialResidents: List<ResidentProfile> = emptyList(),
  initialBoundCodes: Set<String> = emptySet(),
  var shouldFail: Boolean = false,
) : AdminRepository {
  private val _residents = mutableListOf<ResidentProfile>().apply { addAll(initialResidents) }
  val residents: List<ResidentProfile> get() = _residents
  private val _boundCodes = mutableSetOf<String>().apply { addAll(initialBoundCodes) }
  val boundCodes: Set<String> get() = _boundCodes
  val logs = mutableListOf<Pair<String, String>>()
  val knowledgeBase = mutableMapOf<String, String>()
  var whatsappUrl: String = ""

  override suspend fun createResident(name: String, apartment: String): Result<String> {
    if (shouldFail) return Result.failure(Exception("Erro ao criar morador."))
    val trimmedName = name.trim()
    val trimmedApartment = apartment.trim()
    if (trimmedName.isEmpty() || trimmedName.length > 80) return Result.failure(IllegalArgumentException("Nome inválido."))
    if (trimmedApartment.isEmpty() || trimmedApartment.length > 40) return Result.failure(IllegalArgumentException("Apartamento inválido."))

    val code = "FAKE${_residents.size + 1}"
    val profile = ResidentProfile(trimmedName, trimmedApartment, role = "resident", code = code, active = true, bound = false)
    _residents.add(profile)
    writeLog("addResident", "Criado morador $trimmedName, $trimmedApartment")
    return Result.success(code)
  }

  override suspend fun findResidents(name: String, apartment: String): Result<List<ResidentProfile>> {
    val trimmedName = name.trim().lowercase()
    val trimmedApartment = apartment.trim().lowercase().replace(".", "")
    val matches = _residents.filter { res ->
      val resAptClean = res.apartment.lowercase().replace(".", "")
      val nMatch = trimmedName.isEmpty() || res.name.lowercase().contains(trimmedName)
      val aMatch = trimmedApartment.isEmpty() || resAptClean.contains(trimmedApartment)
      nMatch && aMatch
    }.map { it.copy(bound = it.code in _boundCodes) }
    return Result.success(matches)
  }

  override suspend fun setResidentActive(code: String, active: Boolean): Result<Unit> {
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

  override suspend fun resetResidentCode(oldCode: String, name: String, apartment: String): Result<String> {
    if (shouldFail) return Result.failure(Exception("Erro ao redefinir código."))
    val index = _residents.indexOfFirst { it.code == oldCode }
    if (index == -1) return Result.failure(Exception("Morador não encontrado."))
    val current = _residents[index]
    if (current.role == "admin") {
      return Result.failure(Exception("Não é possível alterar códigos de administradores."))
    }
    val newCode = "NEWFAKE${_residents.size + 1}"
    _residents.removeAt(index)
    _boundCodes.remove(oldCode)
    val newProfile = current.copy(code = newCode, active = true, bound = false)
    _residents.add(newProfile)
    writeLog("resetResidentCode", "Gerado novo código e eliminado o registo anterior de ${name.trim()}, ${apartment.trim()}")
    return Result.success(newCode)
  }

  override suspend fun unbindDevice(code: String): Result<Unit> {
    if (shouldFail) return Result.failure(Exception("Erro ao libertar telemóvel."))
    val index = _residents.indexOfFirst { it.code == code }
    if (index == -1) return Result.failure(Exception("Morador não encontrado."))
    val resident = _residents[index]
    if (resident.role == "admin") {
      return Result.failure(Exception("Não é possível libertar o telemóvel de administradores."))
    }
    _boundCodes.remove(code)
    _residents[index] = resident.copy(bound = false)
    writeLog("unbindDevice", "Libertado o telemóvel de ${resident.name}, ${resident.apartment}")
    return Result.success(Unit)
  }

  override suspend fun deleteResident(code: String, name: String, apartment: String): Result<Unit> {
    if (shouldFail) return Result.failure(Exception("Erro ao eliminar morador."))
    val index = _residents.indexOfFirst { it.code == code }
    if (index == -1) return Result.failure(Exception("Morador não encontrado."))
    val current = _residents[index]
    if (current.role == "admin") {
      return Result.failure(Exception("Não é possível eliminar administradores."))
    }
    _residents.removeAt(index)
    _boundCodes.remove(code)
    writeLog("deleteResident", "Eliminada conta de morador e respetivos dados (RGPD)")
    return Result.success(Unit)
  }

  override suspend fun saveKnowledge(title: String, text: String): Result<Unit> {
    if (shouldFail) return Result.failure(Exception("Erro ao guardar."))
    val trimmedTitle = title.trim()
    val trimmedText = text.trim()
    if (trimmedTitle.isEmpty() || trimmedTitle.length > 120) return Result.failure(IllegalArgumentException("Título inválido."))
    if (trimmedText.isEmpty() || trimmedText.length > 20000) return Result.failure(IllegalArgumentException("Texto inválido."))

    knowledgeBase[trimmedTitle] = trimmedText
    writeLog("saveKnowledge", "Guardado documento na base de conhecimento: $trimmedTitle")
    return Result.success(Unit)
  }

  override suspend fun setWhatsappUrl(url: String): Result<Unit> {
    if (!url.trim().startsWith("https://chat.whatsapp.com/")) {
      return Result.failure(IllegalArgumentException("URL inválido."))
    }
    whatsappUrl = url.trim()
    writeLog("setWhatsappUrl", "Atualizada ligação do WhatsApp")
    return Result.success(Unit)
  }

  override suspend fun writeLog(action: String, summary: String): Result<Unit> {
    logs.add(action to summary)
    return Result.success(Unit)
  }
}
