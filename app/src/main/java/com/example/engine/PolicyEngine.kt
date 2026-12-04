package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Local, privacy-preserving policy retrieval engine.
 *
 * Performs PDF text extraction, local TF-IDF ranking across uploaded policy pages,
 * and original evidence page rendering with an embedded traceability banner.
 * No network calls, external AI services, or UI code live in this engine.
 */
object PolicyEngine {

  const val NO_EVIDENCE_MESSAGE =
    "No supporting evidence was found in the uploaded policies. Please consult the original policy or the responsible department."

  private val STOP_WORDS =
    setOf(
      "a", "an", "and", "are", "as", "at", "be", "by", "can", "did", "do", "does",
      "for", "from", "had", "has", "have", "how", "in", "into", "is", "it", "its",
      "may", "must", "not", "of", "on", "or", "our", "policy", "say", "shall", "should",
      "that", "the", "their", "them", "there", "these", "this", "those", "to", "was",
      "were", "what", "when", "where", "which", "who", "will", "with", "would",
    )

  @Volatile private var pdfBoxInitialized = false

  /**
   * Initializes PDFBox Android font/resource assets once per application process.
   */
  fun initialize(context: Context) {
    if (!pdfBoxInitialized) {
      synchronized(this) {
        if (!pdfBoxInitialized) {
          PDFBoxResourceLoader.init(context.applicationContext)
          pdfBoxInitialized = true
        }
      }
    }
  }

  /**
   * Extracts text page-by-page from a policy PDF byte array.
   *
   * - Preserves 1-indexed page numbers.
   * - Detects empty files, password-protected PDFs, invalid/corrupt files, and scanned PDFs
   *   with no extractable text layer (noting that scanned PDFs require OCR).
   */
  fun extractPolicyPdf(
    pdfBytes: ByteArray,
    policyTitle: String,
    filename: String,
    policyId: String = UUID.randomUUID().toString(),
  ): PolicyDocument {
    val cleanFilename = filename.ifBlank { "unnamed_policy.pdf" }
    val cleanTitle = policyTitle.ifBlank { deriveDefaultTitle(cleanFilename) }

    if (pdfBytes.isEmpty()) {
      return PolicyDocument(
        id = policyId,
        policyTitle = cleanTitle,
        filename = cleanFilename,
        pdfBytes = pdfBytes,
        status = PolicyStatus.EMPTY_FILE,
        statusMessage = "The uploaded file \"$cleanFilename\" is empty (0 bytes).",
        totalPdfPages = 0,
        pages = emptyList(),
      )
    }

    return try {
      PDDocument.load(ByteArrayInputStream(pdfBytes)).use { document ->
        if (document.isEncrypted) {
          return PolicyDocument(
            id = policyId,
            policyTitle = cleanTitle,
            filename = cleanFilename,
            pdfBytes = pdfBytes,
            status = PolicyStatus.PASSWORD_PROTECTED,
            statusMessage =
              "\"$cleanFilename\" is password-protected or encrypted and cannot be indexed without unlocking.",
            totalPdfPages = document.numberOfPages,
            pages = emptyList(),
          )
        }

        val pageCount = document.numberOfPages
        if (pageCount <= 0) {
          return PolicyDocument(
            id = policyId,
            policyTitle = cleanTitle,
            filename = cleanFilename,
            pdfBytes = pdfBytes,
            status = PolicyStatus.INVALID_OR_CORRUPT,
            statusMessage = "\"$cleanFilename\" contains 0 pages.",
            totalPdfPages = 0,
            pages = emptyList(),
          )
        }

        val stripper = PDFTextStripper()
        val extractedPages = ArrayList<PolicyPageRecord>(pageCount)
        for (pageNum in 1..pageCount) {
          stripper.startPage = pageNum
          stripper.endPage = pageNum
          val text = normalizeExtractedText(stripper.getText(document))
          extractedPages.add(PolicyPageRecord(pageNumber = pageNum, rawText = text))
        }

        val searchableCount = extractedPages.count { it.rawText.isNotBlank() }
        if (searchableCount == 0) {
          PolicyDocument(
            id = policyId,
            policyTitle = cleanTitle,
            filename = cleanFilename,
            pdfBytes = pdfBytes,
            status = PolicyStatus.NO_EXTRACTABLE_TEXT,
            statusMessage =
              "No extractable text found in \"$cleanFilename\" ($pageCount page${if (pageCount == 1) "" else "s"}). Scanned image-only PDFs require OCR before upload.",
            totalPdfPages = pageCount,
            pages = extractedPages,
          )
        } else {
          PolicyDocument(
            id = policyId,
            policyTitle = cleanTitle,
            filename = cleanFilename,
            pdfBytes = pdfBytes,
            status = PolicyStatus.INDEXED,
            statusMessage =
              "Indexed $searchableCount searchable page${if (searchableCount == 1) "" else "s"} of $pageCount.",
            totalPdfPages = pageCount,
            pages = extractedPages,
          )
        }
      }
    } catch (_: InvalidPasswordException) {
      PolicyDocument(
        id = policyId,
        policyTitle = cleanTitle,
        filename = cleanFilename,
        pdfBytes = pdfBytes,
        status = PolicyStatus.PASSWORD_PROTECTED,
        statusMessage =
          "\"$cleanFilename\" is password-protected and cannot be read. Please supply an unlocked PDF.",
        totalPdfPages = 0,
        pages = emptyList(),
      )
    } catch (e: Exception) {
      PolicyDocument(
        id = policyId,
        policyTitle = cleanTitle,
        filename = cleanFilename,
        pdfBytes = pdfBytes,
        status = PolicyStatus.INVALID_OR_CORRUPT,
        statusMessage =
          "Could not read \"$cleanFilename\" as a valid PDF (${e.message ?: "corrupt or unsupported format"}).",
        totalPdfPages = 0,
        pages = emptyList(),
      )
    }
  }

  /**
   * Performs local TF-IDF cosine-similarity search across all searchable pages in [documents].
   *
   * Returns [SearchOutcome.NoEvidence] when the query is blank, no searchable pages exist,
   * or no page achieves a meaningful match above [minScore].
   */
  fun searchPolicies(
    query: String,
    documents: List<PolicyDocument>,
    maxResults: Int = 10,
    minScore: Double = 0.05,
  ): SearchOutcome {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isEmpty()) {
      return SearchOutcome.NoEvidence(query = trimmedQuery)
    }

    val indexedPages =
      documents
        .filter { it.isSearchable }
        .flatMap { doc ->
          doc.pages
            .filter { it.rawText.isNotBlank() }
            .map { page -> IndexedPage(doc = doc, page = page, tokens = tokenize(page.rawText)) }
        }

    if (indexedPages.isEmpty()) {
      return SearchOutcome.NoEvidence(query = trimmedQuery)
    }

    val queryTokens = tokenize(trimmedQuery)
    if (queryTokens.isEmpty()) {
      return SearchOutcome.NoEvidence(query = trimmedQuery)
    }

    val docCount = indexedPages.size
    val documentFrequency = HashMap<String, Int>()
    for (entry in indexedPages) {
      for (term in entry.tokens.toSet()) {
        documentFrequency[term] = (documentFrequency[term] ?: 0) + 1
      }
    }

    fun idf(term: String): Double {
      val df = documentFrequency[term] ?: 0
      return ln((docCount + 1.0) / (df + 1.0)) + 1.0
    }

    val queryTermCounts = queryTokens.groupingBy { it }.eachCount()
    val queryWeights = HashMap<String, Double>(queryTermCounts.size)
    var queryNormSq = 0.0
    for ((term, count) in queryTermCounts) {
      if (documentFrequency.containsKey(term)) {
        val tf = 1.0 + ln(count.toDouble())
        val weight = tf * idf(term)
        queryWeights[term] = weight
        queryNormSq += weight * weight
      }
    }

    if (queryWeights.isEmpty() || queryNormSq == 0.0) {
      return SearchOutcome.NoEvidence(query = trimmedQuery)
    }
    val queryNorm = sqrt(queryNormSq)

    val rankedResults = ArrayList<SearchResult>()
    for (entry in indexedPages) {
      if (entry.tokens.isEmpty()) continue
      val pageTermCounts = entry.tokens.groupingBy { it }.eachCount()
      val matchedTerms = HashSet<String>()
      var dotProduct = 0.0
      var docNormSq = 0.0

      for ((term, count) in pageTermCounts) {
        val tf = 1.0 + ln(count.toDouble())
        val weight = tf * idf(term)
        docNormSq += weight * weight
        val qWeight = queryWeights[term]
        if (qWeight != null) {
          dotProduct += weight * qWeight
          matchedTerms.add(term)
        }
      }

      if (matchedTerms.isEmpty() || docNormSq == 0.0) continue

      val cosineSimilarity = dotProduct / (sqrt(docNormSq) * queryNorm)
      if (cosineSimilarity >= minScore) {
        val excerpt = buildSupportingExcerpt(entry.page.rawText, matchedTerms)
        rankedResults.add(
          SearchResult(
            policyId = entry.doc.id,
            policyTitle = entry.doc.policyTitle,
            filename = entry.doc.filename,
            pageNumber = entry.page.pageNumber,
            relevanceScore = cosineSimilarity,
            supportingExcerpt = excerpt,
          )
        )
      }
    }

    if (rankedResults.isEmpty()) {
      return SearchOutcome.NoEvidence(query = trimmedQuery)
    }

    val sorted =
      rankedResults
        .sortedWith(
          compareByDescending<SearchResult> { it.relevanceScore }
            .thenBy { it.policyTitle }
            .thenBy { it.pageNumber }
        )
        .take(maxResults.coerceAtLeast(1))

    return SearchOutcome.Results(query = trimmedQuery, items = sorted)
  }

  /**
   * Renders the exact original PDF page [pageNumber] (1-indexed) to a PNG byte array,
   * embedding a clearly visible traceability banner at the top of the image:
   *   POLICY: [policyTitle]
   *   FILE: [filename]
   *   PAGE: [pageNumber]
   *
   * Throws [IllegalArgumentException] if the PDF is invalid or [pageNumber] does not exist.
   */
  fun renderEvidencePage(
    pdfBytes: ByteArray,
    policyTitle: String,
    filename: String,
    pageNumber: Int,
  ): ByteArray {
    require(pdfBytes.isNotEmpty()) { "PDF content is empty." }
    require(pageNumber >= 1) { "Page number must be >= 1 (received $pageNumber)." }

    val pageBitmap = renderOriginalPageBitmap(pdfBytes, pageNumber)
    val composedBitmap = addEvidenceBanner(pageBitmap, policyTitle, filename, pageNumber)
    val outputStream = ByteArrayOutputStream()
    composedBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
    if (composedBitmap !== pageBitmap) {
      pageBitmap.recycle()
    }
    composedBitmap.recycle()
    return outputStream.toByteArray()
  }

  private fun renderOriginalPageBitmap(pdfBytes: ByteArray, pageNumber: Int): Bitmap {
    // First attempt Android's native PdfRenderer (fast vector rendering via libpdfium on device).
    val platformBitmap = tryRenderWithAndroidPdfRenderer(pdfBytes, pageNumber)
    if (platformBitmap != null) {
      return platformBitmap
    }

    // Fallback to PDFBox's pure-JVM renderer (works seamlessly on JVM/Robolectric and edge PDFs).
    return PDDocument.load(ByteArrayInputStream(pdfBytes)).use { document ->
      val totalPages = document.numberOfPages
      if (pageNumber < 1 || pageNumber > totalPages) {
        throw IllegalArgumentException(
          "Requested page $pageNumber does not exist in \"$totalPages\"-page PDF."
        )
      }
      val renderer = PDFRenderer(document)
      renderer.renderImageWithDPI(pageNumber - 1, 150f)
    }
  }

  private fun tryRenderWithAndroidPdfRenderer(pdfBytes: ByteArray, pageNumber: Int): Bitmap? {
    var tempFile: File? = null
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    return try {
      tempFile = File.createTempFile("policy_evidence_", ".pdf")
      tempFile.writeBytes(pdfBytes)
      pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
      renderer = PdfRenderer(pfd)
      val totalPages = renderer.pageCount
      if (pageNumber < 1 || pageNumber > totalPages) {
        throw IllegalArgumentException(
          "Requested page $pageNumber does not exist in $totalPages-page PDF."
        )
      }
      renderer.openPage(pageNumber - 1).use { page ->
        val targetWidth = 1240
        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
        val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap
      }
    } catch (e: IllegalArgumentException) {
      throw e
    } catch (_: Throwable) {
      null
    } finally {
      try {
        renderer?.close()
      } catch (_: Throwable) {}
      try {
        pfd?.close()
      } catch (_: Throwable) {}
      try {
        tempFile?.delete()
      } catch (_: Throwable) {}
    }
  }

  private fun addEvidenceBanner(
    pageBitmap: Bitmap,
    policyTitle: String,
    filename: String,
    pageNumber: Int,
  ): Bitmap {
    val width = pageBitmap.width.coerceAtLeast(800)
    val scaleFactor = width / 1200f
    val paddingH = (28f * scaleFactor).coerceAtLeast(16f)
    val paddingV = (20f * scaleFactor).coerceAtLeast(12f)
    val textSize = (24f * scaleFactor).coerceAtLeast(14f)
    val lineSpacing = (10f * scaleFactor).coerceAtLeast(6f)

    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        this.textSize = textSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }

    val displayPolicy = policyTitle.ifBlank { filename }.take(90)
    val displayFile = filename.ifBlank { "unknown.pdf" }.take(90)
    val lines =
      listOf(
        "POLICY: $displayPolicy",
        "FILE:   $displayFile",
        "PAGE:   $pageNumber",
      )

    val bounds = Rect()
    textPaint.getTextBounds("POLICY:", 0, 7, bounds)
    val lineHeight = (bounds.height().coerceAtLeast(textSize.toInt()) + lineSpacing)
    val bannerHeight = (paddingV * 2 + lineHeight * lines.size).toInt()

    val combined =
      Bitmap.createBitmap(width, bannerHeight + pageBitmap.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(combined)
    canvas.drawColor(Color.WHITE)

    val bannerPaint =
      Paint().apply {
        color = Color.rgb(15, 41, 66) // Hospital Navy #0F2942
        style = Paint.Style.FILL
      }
    canvas.drawRect(0f, 0f, width.toFloat(), bannerHeight.toFloat(), bannerPaint)

    val accentPaint =
      Paint().apply {
        color = Color.rgb(30, 78, 121) // Clinical Slate Blue #1E4E79
        style = Paint.Style.FILL
      }
    canvas.drawRect(
      0f,
      (bannerHeight - (4f * scaleFactor).coerceAtLeast(2f)),
      width.toFloat(),
      bannerHeight.toFloat(),
      accentPaint,
    )

    var y = paddingV + textSize
    for (line in lines) {
      canvas.drawText(line, paddingH, y, textPaint)
      y += lineHeight
    }

    canvas.drawBitmap(pageBitmap, 0f, bannerHeight.toFloat(), null)
    return combined
  }

  internal fun tokenize(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    return text
      .lowercase(Locale.US)
      .split(Regex("[^a-z0-9]+"))
      .asSequence()
      .filter { token -> token.length >= 2 && token !in STOP_WORDS }
      .toList()
  }

  internal fun buildSupportingExcerpt(
    pageText: String,
    matchedTerms: Set<String>,
    maxChars: Int = 360,
  ): String {
    val clean = pageText.replace(Regex("\\s+"), " ").trim()
    if (clean.length <= maxChars) return clean

    val lower = clean.lowercase(Locale.US)
    var bestIndex = 0
    var bestHits = -1
    val step = 40
    var start = 0
    while (start < clean.length) {
      val end = (start + maxChars).coerceAtMost(clean.length)
      val window = lower.substring(start, end)
      var hits = 0
      for (term in matchedTerms) {
        if (window.contains(term)) hits++
      }
      if (hits > bestHits) {
        bestHits = hits
        bestIndex = start
      }
      if (end == clean.length) break
      start += step
    }

    // Snap start forward to a word boundary if not at index 0
    var excerptStart = bestIndex
    if (excerptStart > 0) {
      val nextSpace = clean.indexOf(' ', excerptStart)
      if (nextSpace in (excerptStart + 1)..(excerptStart + 25)) {
        excerptStart = nextSpace + 1
      }
    }
    var excerptEnd = (excerptStart + maxChars).coerceAtMost(clean.length)
    if (excerptEnd < clean.length) {
      val lastSpace = clean.lastIndexOf(' ', excerptEnd)
      if (lastSpace > excerptStart + maxChars / 2) {
        excerptEnd = lastSpace
      }
    }

    val prefix = if (excerptStart > 0) "…" else ""
    val suffix = if (excerptEnd < clean.length) "…" else ""
    return prefix + clean.substring(excerptStart, excerptEnd).trim() + suffix
  }

  fun deriveDefaultTitle(filename: String): String {
    return filename
      .substringBeforeLast('.')
      .replace('_', ' ')
      .replace('-', ' ')
      .replace(Regex("\\s+"), " ")
      .trim()
      .ifBlank { "Untitled Policy" }
  }

  private fun normalizeExtractedText(raw: String): String {
    return raw
      .replace("\r\n", "\n")
      .replace('\r', '\n')
      .lines()
      .map { it.trimEnd() }
      .joinToString("\n")
      .replace(Regex("\n{3,}"), "\n\n")
      .trim()
  }

  private data class IndexedPage(
    val doc: PolicyDocument,
    val page: PolicyPageRecord,
    val tokens: List<String>,
  )
}
