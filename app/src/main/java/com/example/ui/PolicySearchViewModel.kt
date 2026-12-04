package com.example.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.PolicyDocument
import com.example.engine.PolicyEngine
import com.example.engine.SearchOutcome
import com.example.engine.SearchResult
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EvidenceViewerState(
  val policyTitle: String,
  val filename: String,
  val pageNumber: Int,
  val isLoading: Boolean = false,
  val pngBytes: ByteArray? = null,
  val errorMessage: String? = null,
) {
  fun suggestedDownloadFilename(): String {
    val safeBase =
      filename
        .substringBeforeLast('.')
        .replace(Regex("[^A-Za-z0-9_-]"), "_")
        .ifBlank { "policy" }
    return "evidence_${safeBase}_page_${pageNumber}.png"
  }
}

data class PolicySearchUiState(
  val documents: List<PolicyDocument> = emptyList(),
  val isImporting: Boolean = false,
  val importProgressText: String? = null,
  val query: String = "",
  val isSearching: Boolean = false,
  val searchOutcome: SearchOutcome? = null,
  val activeEvidence: EvidenceViewerState? = null,
  val showPrivacyDialog: Boolean = false,
  val userMessage: String? = null,
)

class PolicySearchViewModel(
  private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
  private val computeDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

  private val _uiState = MutableStateFlow(PolicySearchUiState())
  val uiState: StateFlow<PolicySearchUiState> = _uiState.asStateFlow()

  fun importPdfUris(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    val appContext = context.applicationContext
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isImporting = true,
          importProgressText = "Reading ${uris.size} PDF file${if (uris.size == 1) "" else "s"} locally…",
          userMessage = null,
        )
      }

      val importedDocs =
        withContext(ioDispatcher) {
          PolicyEngine.initialize(appContext)
          uris.map { uri ->
            val filename = resolveDisplayName(appContext, uri)
            val defaultTitle = PolicyEngine.deriveDefaultTitle(filename)
            val bytes = readUriBytesSafely(appContext, uri)
            if (bytes == null) {
              PolicyEngine.extractPolicyPdf(
                pdfBytes = ByteArray(0),
                policyTitle = defaultTitle,
                filename = filename,
              ).copy(
                statusMessage = "Unable to open \"$filename\" from device storage."
              )
            } else {
              PolicyEngine.extractPolicyPdf(
                pdfBytes = bytes,
                policyTitle = defaultTitle,
                filename = filename,
              )
            }
          }
        }

      _uiState.update { current ->
        val updatedDocs = current.documents + importedDocs
        val updatedOutcome =
          if (current.searchOutcome != null && current.query.isNotBlank()) {
            PolicyEngine.searchPolicies(current.query, updatedDocs)
          } else {
            current.searchOutcome
          }
        current.copy(
          documents = updatedDocs,
          isImporting = false,
          importProgressText = null,
          searchOutcome = updatedOutcome,
        )
      }
    }
  }

  fun updatePolicyTitle(policyId: String, newTitle: String) {
    val cleaned = newTitle.trim()
    if (cleaned.isEmpty()) return
    _uiState.update { current ->
      val updatedDocs =
        current.documents.map { doc ->
          if (doc.id == policyId) doc.copy(policyTitle = cleaned) else doc
        }
      val updatedOutcome =
        when (val outcome = current.searchOutcome) {
          is SearchOutcome.Results ->
            outcome.copy(
              items =
                outcome.items.map { item ->
                  if (item.policyId == policyId) item.copy(policyTitle = cleaned) else item
                }
            )
          else -> outcome
        }
      current.copy(documents = updatedDocs, searchOutcome = updatedOutcome)
    }
  }

  fun removePolicy(policyId: String) {
    _uiState.update { current ->
      val updatedDocs = current.documents.filterNot { it.id == policyId }
      val updatedOutcome =
        if (current.searchOutcome != null && current.query.isNotBlank()) {
          PolicyEngine.searchPolicies(current.query, updatedDocs)
        } else {
          null
        }
      current.copy(documents = updatedDocs, searchOutcome = updatedOutcome)
    }
  }

  fun clearAllPolicies() {
    _uiState.update { current ->
      current.copy(
        documents = emptyList(),
        searchOutcome = null,
        activeEvidence = null,
        userMessage = "All uploaded policies cleared from this session.",
      )
    }
  }

  fun onQueryChange(newQuery: String) {
    _uiState.update { it.copy(query = newQuery) }
  }

  fun runSearch(overrideQuery: String? = null) {
    val targetQuery = (overrideQuery ?: _uiState.value.query).trim()
    val docsSnapshot = _uiState.value.documents
    if (targetQuery.isEmpty() || docsSnapshot.none { it.isSearchable }) {
      _uiState.update {
        it.copy(
          query = overrideQuery ?: it.query,
          isSearching = false,
          searchOutcome = SearchOutcome.NoEvidence(query = targetQuery),
        )
      }
      return
    }

    _uiState.update { it.copy(query = overrideQuery ?: it.query, isSearching = true) }

    viewModelScope.launch {
      val outcome =
        withContext(computeDispatcher) {
          PolicyEngine.searchPolicies(query = targetQuery, documents = docsSnapshot)
        }
      _uiState.update { it.copy(isSearching = false, searchOutcome = outcome) }
    }
  }

  fun openEvidencePage(context: Context, result: SearchResult) {
    val doc = _uiState.value.documents.firstOrNull { it.id == result.policyId }
    if (doc == null) {
      _uiState.update {
        it.copy(
          activeEvidence =
            EvidenceViewerState(
              policyTitle = result.policyTitle,
              filename = result.filename,
              pageNumber = result.pageNumber,
              isLoading = false,
              errorMessage = "Original PDF document is no longer loaded in this session.",
            )
        )
      }
      return
    }

    _uiState.update {
      it.copy(
        activeEvidence =
          EvidenceViewerState(
            policyTitle = doc.policyTitle,
            filename = doc.filename,
            pageNumber = result.pageNumber,
            isLoading = true,
          )
      )
    }

    val appContext = context.applicationContext
    viewModelScope.launch {
      val renderedResult =
        withContext(Dispatchers.IO) {
          runCatching {
            PolicyEngine.initialize(appContext)
            PolicyEngine.renderEvidencePage(
              pdfBytes = doc.pdfBytes,
              policyTitle = doc.policyTitle,
              filename = doc.filename,
              pageNumber = result.pageNumber,
            )
          }
        }

      _uiState.update { current ->
        val viewer = current.activeEvidence ?: return@update current
        renderedResult.fold(
          onSuccess = { pngBytes ->
            current.copy(activeEvidence = viewer.copy(isLoading = false, pngBytes = pngBytes))
          },
          onFailure = { error ->
            current.copy(
              activeEvidence =
                viewer.copy(
                  isLoading = false,
                  errorMessage = error.message ?: "Unable to render original PDF page.",
                )
            )
          },
        )
      }
    }
  }

  fun closeEvidencePage() {
    _uiState.update { it.copy(activeEvidence = null) }
  }

  fun saveEvidencePngToUri(context: Context, destinationUri: Uri) {
    val pngBytes = _uiState.value.activeEvidence?.pngBytes ?: return
    val appContext = context.applicationContext
    viewModelScope.launch {
      val saved =
        withContext(Dispatchers.IO) {
          runCatching {
            appContext.contentResolver.openOutputStream(destinationUri)?.use { out ->
              out.write(pngBytes)
              out.flush()
            } ?: error("Failed to open destination file.")
          }
        }
      _uiState.update {
        it.copy(
          userMessage =
            saved.fold(
              onSuccess = { "Evidence page PNG saved." },
              onFailure = { err -> "Could not save evidence image: ${err.message}" },
            )
        )
      }
    }
  }

  fun setShowPrivacyDialog(show: Boolean) {
    _uiState.update { it.copy(showPrivacyDialog = show) }
  }

  fun clearUserMessage() {
    _uiState.update { it.copy(userMessage = null) }
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String {
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
              val name = cursor.getString(idx)
              if (!name.isNullOrBlank()) return name
            }
          }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "policy.pdf" } ?: "policy.pdf"
  }

  private fun readUriBytesSafely(context: Context, uri: Uri): ByteArray? {
    return runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        while (true) {
          val read = input.read(chunk)
          if (read <= 0) break
          buffer.write(chunk, 0, read)
        }
        buffer.toByteArray()
      }
    }.getOrNull()
  }
}
