package com.condominiovirtual.app.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class AdminConfigSnapshot(
  val whatsappGroupUrl: String = "",
  val assistantModel: String = "",
)

data class AdminLogEntry(
  val id: String = "",
  val action: String = "",
  val summary: String = "",
  val createdAt: Date? = null,
)

interface AdminDatabaseReader {
  suspend fun listResidents(query: String = ""): Result<List<ResidentProfile>>
  suspend fun listKnowledge(): Result<List<KnowledgeDocument>>
  suspend fun listAvisos(limit: Int = 20): Result<List<Aviso>>
  suspend fun listOcorrencias(limit: Int = 30): Result<List<Ocorrencia>>
  suspend fun getConfig(): Result<AdminConfigSnapshot>
  suspend fun listAdminLog(limit: Int = 20): Result<List<AdminLogEntry>>
}

class FirestoreAdminDatabaseReader(
  private val onAccessDenied: suspend () -> Unit = { CondominioRepository.authRepository.handleAccessDenied() },
) : AdminDatabaseReader {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  private companion object {
    const val TAG = "AdminDatabaseReader"
  }

  override suspend fun listResidents(query: String): Result<List<ResidentProfile>> {
    return try {
      val snapshot = firestore.collection("residents").get().await()
      val filter = query.trim().lowercase()
      val normalizedFilter = normalizeApartment(query)

      val residents = coroutineScope {
        snapshot.documents.map { doc ->
          async {
            val isBound = try {
              firestore.collection("bindings").document(doc.id).get().await().exists()
            } catch (e: CancellationException) {
              throw e
            } catch (_: Exception) {
              false
            }
            ResidentProfile(
              name = doc.getString("name") ?: "",
              apartment = doc.getString("apartment") ?: "",
              role = doc.getString("role") ?: "resident",
              code = "", // Never expose invitation codes to the LLM
              active = doc.getBoolean("active") ?: true,
              bound = isBound, // Never expose deviceHash to the LLM
            )
          }
        }.awaitAll()
      }.filter { resident ->
        if (filter.isEmpty()) true
        else {
          resident.name.lowercase().contains(filter) ||
            normalizeApartment(resident.apartment).contains(normalizedFilter)
        }
      }.sortedWith(compareBy({ it.apartment.lowercase() }, { it.name.lowercase() }))

      Result.success(residents)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to list residents", e)
      Result.failure(e)
    }
  }

  override suspend fun listKnowledge(): Result<List<KnowledgeDocument>> {
    return try {
      val snapshot = firestore.collection("knowledge").get().await()
      val docs = snapshot.documents.mapNotNull { doc ->
        val title = doc.getString("title") ?: ""
        val text = doc.getString("text") ?: ""
        val order = doc.getLong("order") ?: 0L
        if (title.isBlank() && text.isBlank()) null
        else KnowledgeDocument(id = doc.id, title = title, text = text, order = order)
      }.sortedBy { it.order }

      Result.success(docs)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to list knowledge", e)
      Result.failure(e)
    }
  }

  override suspend fun listAvisos(limit: Int): Result<List<Aviso>> {
    return try {
      val cappedLimit = limit.coerceIn(1, 50).toLong()
      val snapshot = firestore.collection("avisos")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(cappedLimit)
        .get()
        .await()

      val avisos = snapshot.documents.map { doc ->
        Aviso(
          id = doc.id,
          title = doc.getString("title") ?: "",
          body = doc.getString("body") ?: "",
          authorName = doc.getString("authorName") ?: "",
          createdAt = doc.getTimestamp("createdAt")?.toDate(),
        )
      }
      Result.success(avisos)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to list avisos", e)
      Result.failure(e)
    }
  }

  override suspend fun listOcorrencias(limit: Int): Result<List<Ocorrencia>> {
    return try {
      val cappedLimit = limit.coerceIn(1, 50).toLong()
      val snapshot = firestore.collection("ocorrencias")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(cappedLimit)
        .get()
        .await()

      val ocorrencias = snapshot.documents.map { doc ->
        Ocorrencia(
          id = doc.id,
          category = doc.getString("category") ?: "",
          location = doc.getString("location") ?: "",
          description = doc.getString("description") ?: "",
          urgent = doc.getBoolean("urgent") ?: false,
          hasPhoto = doc.getBoolean("hasPhoto") ?: false,
          status = doc.getString("status") ?: "recebida",
          residentCode = "", // Never expose invitation codes to the LLM
          residentName = doc.getString("residentName") ?: "",
          apartment = doc.getString("apartment") ?: "",
          createdAt = doc.getTimestamp("createdAt")?.toDate(),
          updatedAt = doc.getTimestamp("updatedAt")?.toDate(),
          resolvedAt = doc.getTimestamp("resolvedAt")?.toDate(),
          adminNote = doc.getString("adminNote") ?: "",
        )
      }
      Result.success(ocorrencias)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to list ocorrencias", e)
      Result.failure(e)
    }
  }

  override suspend fun getConfig(): Result<AdminConfigSnapshot> {
    return try {
      val doc = firestore.collection("config").document("app").get().await()
      Result.success(
        AdminConfigSnapshot(
          whatsappGroupUrl = doc.getString("whatsappGroupUrl") ?: "",
          assistantModel = doc.getString("assistantModel") ?: "",
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to read config/app", e)
      Result.failure(e)
    }
  }

  override suspend fun listAdminLog(limit: Int): Result<List<AdminLogEntry>> {
    return try {
      val cappedLimit = limit.coerceIn(1, 50).toLong()
      val snapshot = firestore.collection("adminLog")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(cappedLimit)
        .get()
        .await()

      val logs = snapshot.documents.map { doc ->
        AdminLogEntry(
          id = doc.id,
          action = doc.getString("action") ?: "",
          summary = doc.getString("summary") ?: "",
          createdAt = doc.getTimestamp("createdAt")?.toDate(),
        )
      }
      Result.success(logs)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to list adminLog", e)
      Result.failure(e)
    }
  }

  private fun normalizeApartment(raw: String): String =
    raw.trim().lowercase().replace(".º", "º").replace(".ª", "ª")
}

object AdminReadToolFormatter {
  private const val MAX_KNOWLEDGE_TOTAL_CHARS = 24_000
  private const val MAX_SINGLE_DOC_CHARS = 6_000
  private const val MAX_TEXT_PREVIEW_CHARS = 600

  fun formatDate(date: Date?): String {
    if (date == null) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(date)
  }

  fun residentsResponse(
    residents: List<ResidentProfile>,
    shareNames: Boolean = com.condominiovirtual.app.ADMIN_AGENT_SHARES_RESIDENT_NAMES,
  ): JsonObject = buildJsonObject {
    put("status", "ok")
    put("count", residents.size)
    putJsonArray("residents") {
      residents.take(100).forEach { r ->
        add(
          buildJsonObject {
            if (shareNames) {
              put("name", r.name)
            }
            put("apartment", r.apartment)
            put("active", r.active)
            put("role", r.role)
            put("vinculado", r.bound)
          }
        )
      }
    }
  }

  fun knowledgeResponse(docs: List<KnowledgeDocument>): JsonObject {
    var remaining = MAX_KNOWLEDGE_TOTAL_CHARS
    return buildJsonObject {
      put("status", "ok")
      put("count", docs.size)
      putJsonArray("documents") {
        docs.sortedBy { it.order }.forEach { doc ->
          if (remaining <= 0) return@forEach
          val limit = minOf(MAX_SINGLE_DOC_CHARS, remaining)
          val text = if (doc.text.length > limit) {
            doc.text.take(limit) + "… [truncado]"
          } else {
            doc.text
          }
          remaining -= text.length
          add(
            buildJsonObject {
              put("id", doc.id)
              put("title", doc.title)
              put("order", doc.order)
              put("text", text)
            }
          )
        }
      }
    }
  }

  fun avisosResponse(
    avisos: List<Aviso>,
    shareNames: Boolean = com.condominiovirtual.app.ADMIN_AGENT_SHARES_RESIDENT_NAMES,
  ): JsonObject = buildJsonObject {
    put("status", "ok")
    put("count", avisos.size)
    putJsonArray("avisos") {
      avisos.forEach { aviso ->
        add(
          buildJsonObject {
            put("title", aviso.title)
            put("body", aviso.body.take(MAX_TEXT_PREVIEW_CHARS))
            if (shareNames) {
              put("authorName", aviso.authorName)
            }
            put("createdAt", formatDate(aviso.createdAt))
          }
        )
      }
    }
  }

  fun ocorrenciasResponse(
    ocorrencias: List<Ocorrencia>,
    shareNames: Boolean = com.condominiovirtual.app.ADMIN_AGENT_SHARES_RESIDENT_NAMES,
  ): JsonObject = buildJsonObject {
    put("status", "ok")
    put("count", ocorrencias.size)
    putJsonArray("ocorrencias") {
      ocorrencias.forEach { occ ->
        add(
          buildJsonObject {
            put("category", occ.categoryDisplayName)
            put("location", occ.locationDisplayName)
            put("description", occ.description.take(MAX_TEXT_PREVIEW_CHARS))
            put("urgent", occ.urgent)
            put("status", occ.statusDisplayName)
            put("apartment", occ.apartment)
            if (shareNames) {
              put("residentName", occ.residentName)
            }
            put("adminNote", occ.adminNote.take(MAX_TEXT_PREVIEW_CHARS))
            put("createdAt", formatDate(occ.createdAt))
          }
        )
      }
    }
  }

  fun configResponse(config: AdminConfigSnapshot): JsonObject = buildJsonObject {
    put("status", "ok")
    putJsonObject("config") {
      put("whatsappGroupUrl", config.whatsappGroupUrl)
      put("assistantModel", config.assistantModel)
    }
  }

  fun adminLogResponse(
    entries: List<AdminLogEntry>,
    shareNames: Boolean = com.condominiovirtual.app.ADMIN_AGENT_SHARES_RESIDENT_NAMES,
  ): JsonObject = buildJsonObject {
    put("status", "ok")
    put("count", entries.size)
    putJsonArray("logs") {
      entries.forEach { entry ->
        add(
          buildJsonObject {
            put("action", entry.action)
            if (shareNames) {
              put("summary", entry.summary)
            }
            put("createdAt", formatDate(entry.createdAt))
          }
        )
      }
    }
  }

  fun errorResponse(message: String): JsonObject = buildJsonObject {
    put("status", "error")
    put("message", message)
  }
}

class FakeAdminDatabaseReader(
  var residents: List<ResidentProfile> = emptyList(),
  var knowledge: List<KnowledgeDocument> = emptyList(),
  var avisos: List<Aviso> = emptyList(),
  var ocorrencias: List<Ocorrencia> = emptyList(),
  var config: AdminConfigSnapshot = AdminConfigSnapshot(),
  var adminLog: List<AdminLogEntry> = emptyList(),
  var boundCodes: Set<String> = emptySet(),
  var shouldFail: Boolean = false,
) : AdminDatabaseReader {
  private fun failure() = Result.failure<Nothing>(Exception("PERMISSION_DENIED"))

  override suspend fun listResidents(query: String): Result<List<ResidentProfile>> {
    if (shouldFail) return failure()
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) residents else residents.filter {
      it.name.lowercase().contains(q) || it.apartment.lowercase().contains(q)
    }
    return Result.success(
      filtered.map { r ->
        val isBound = r.bound || (r.code.isNotBlank() && r.code in boundCodes)
        r.copy(code = "", bound = isBound)
      }
    )
  }

  override suspend fun listKnowledge(): Result<List<KnowledgeDocument>> {
    if (shouldFail) return failure()
    return Result.success(knowledge.sortedBy { it.order })
  }

  override suspend fun listAvisos(limit: Int): Result<List<Aviso>> {
    if (shouldFail) return failure()
    return Result.success(avisos.take(limit))
  }

  override suspend fun listOcorrencias(limit: Int): Result<List<Ocorrencia>> {
    if (shouldFail) return failure()
    return Result.success(ocorrencias.take(limit).map { it.copy(residentCode = "") })
  }

  override suspend fun getConfig(): Result<AdminConfigSnapshot> {
    if (shouldFail) return failure()
    return Result.success(config)
  }

  override suspend fun listAdminLog(limit: Int): Result<List<AdminLogEntry>> {
    if (shouldFail) return failure()
    return Result.success(adminLog.take(limit))
  }
}
