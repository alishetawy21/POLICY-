package com.example.engine

/**
 * Status of an uploaded PDF policy file after local extraction.
 */
enum class PolicyStatus {
  INDEXED,
  NO_EXTRACTABLE_TEXT,
  PASSWORD_PROTECTED,
  EMPTY_FILE,
  INVALID_OR_CORRUPT,
}

/**
 * Extracted text for a single 1-indexed page of an uploaded policy PDF.
 */
data class PolicyPageRecord(
  val pageNumber: Int,
  val rawText: String,
)

/**
 * Represents a single uploaded hospital policy PDF and its extracted searchable pages.
 * The unique [id] guarantees duplicate filenames never collide or mis-render.
 */
data class PolicyDocument(
  val id: String,
  val policyTitle: String,
  val filename: String,
  val pdfBytes: ByteArray,
  val status: PolicyStatus,
  val statusMessage: String,
  val totalPdfPages: Int,
  val pages: List<PolicyPageRecord>,
) {
  val searchablePageCount: Int
    get() = pages.count { it.rawText.isNotBlank() }

  val isSearchable: Boolean
    get() = status == PolicyStatus.INDEXED && searchablePageCount > 0

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is PolicyDocument) return false
    return id == other.id &&
      policyTitle == other.policyTitle &&
      filename == other.filename &&
      status == other.status &&
      statusMessage == other.statusMessage &&
      totalPdfPages == other.totalPdfPages &&
      pages == other.pages &&
      pdfBytes.contentEquals(other.pdfBytes)
  }

  override fun hashCode(): Int {
    var result = id.hashCode()
    result = 31 * result + policyTitle.hashCode()
    result = 31 * result + filename.hashCode()
    result = 31 * result + pdfBytes.contentHashCode()
    result = 31 * result + status.hashCode()
    result = 31 * result + statusMessage.hashCode()
    result = 31 * result + totalPdfPages
    result = 31 * result + pages.hashCode()
    return result
  }
}

/**
 * A single traceable evidence match returned by local TF-IDF search.
 * [relevanceScore] is a TF-IDF cosine similarity score (not a probability or confidence percentage).
 */
data class SearchResult(
  val policyId: String,
  val policyTitle: String,
  val filename: String,
  val pageNumber: Int,
  val relevanceScore: Double,
  val supportingExcerpt: String,
)

/**
 * Sealed result returned by [PolicyEngine.searchPolicies].
 */
sealed class SearchOutcome {
  data class Results(
    val query: String,
    val items: List<SearchResult>,
  ) : SearchOutcome()

  data class NoEvidence(
    val query: String,
    val message: String = PolicyEngine.NO_EVIDENCE_MESSAGE,
  ) : SearchOutcome()
}
