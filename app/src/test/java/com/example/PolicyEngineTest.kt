package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.engine.PolicyEngine
import com.example.engine.PolicyStatus
import com.example.engine.SearchOutcome
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PolicyEngineTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    PolicyEngine.initialize(context)
  }

  private fun createTestPdf(pages: List<String>): ByteArray {
    val document = PDDocument()
    pages.forEach { pageText ->
      val page = PDPage(PDRectangle.LETTER)
      document.addPage(page)
      if (pageText.isNotEmpty()) {
        PDPageContentStream(document, page).use { stream ->
          stream.beginText()
          stream.setFont(PDType1Font.HELVETICA, 12f)
          stream.newLineAtOffset(50f, 720f)
          val lines = pageText.split("\n")
          lines.forEachIndexed { idx, line ->
            if (idx > 0) stream.newLineAtOffset(0f, -16f)
            stream.showText(line)
          }
          stream.endText()
        }
      }
    }
    return ByteArrayOutputStream().use { out ->
      document.save(out)
      document.close()
      out.toByteArray()
    }
  }

  @Test
  fun `1_and_2_pdf_text_extraction_and_correct_1_indexed_page_numbering`() {
    val pdfBytes =
      createTestPdf(
        listOf(
          "Hospital ICU Central Line Care Policy. Perform sterile hand hygiene and chlorhexidine skin antisepsis.",
          "Inspect central venous catheter dressing every shift and replace transparent dressings every 7 days.",
        )
      )

    val extracted =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = pdfBytes,
        policyTitle = "ICU Central Line Care",
        filename = "icu_central_line.pdf",
      )

    assertEquals(PolicyStatus.INDEXED, extracted.status)
    assertEquals(2, extracted.totalPdfPages)
    assertEquals(2, extracted.searchablePageCount)
    assertEquals(1, extracted.pages[0].pageNumber)
    assertEquals(2, extracted.pages[1].pageNumber)
    assertTrue(extracted.pages[0].rawText.contains("chlorhexidine"))
    assertTrue(extracted.pages[1].rawText.contains("transparent dressings"))
  }

  @Test
  fun `3_policy_name_and_filename_preservation`() {
    val pdfBytes = createTestPdf(listOf("Blood transfusion crossmatch verification protocol."))
    val extracted =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = pdfBytes,
        policyTitle = "Blood Bank Transfusion Criteria",
        filename = "transfusion_sop_v4.pdf",
      )

    assertEquals("Blood Bank Transfusion Criteria", extracted.policyTitle)
    assertEquals("transfusion_sop_v4.pdf", extracted.filename)

    val outcome = PolicyEngine.searchPolicies("blood transfusion criteria", listOf(extracted))
    assertTrue(outcome is SearchOutcome.Results)
    val first = (outcome as SearchOutcome.Results).items.first()
    assertEquals("Blood Bank Transfusion Criteria", first.policyTitle)
    assertEquals("transfusion_sop_v4.pdf", first.filename)
    assertEquals(1, first.pageNumber)
  }

  @Test
  fun `4_search_retrieval_ranks_relevant_page_highest`() {
    val doc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes =
          createTestPdf(
            listOf(
              "General hospital visitor parking and cafeteria operating hours policy.",
              "ICU Central Line Care procedure: use full sterile barrier precautions during central venous catheter insertion.",
              "Pharmacy cold chain storage temperature monitoring log guidelines.",
            )
          ),
        policyTitle = "Hospital Clinical Compendium",
        filename = "compendium.pdf",
      )

    val outcome =
      PolicyEngine.searchPolicies("What is the ICU procedure for central line care?", listOf(doc))

    assertTrue(outcome is SearchOutcome.Results)
    val results = (outcome as SearchOutcome.Results).items
    assertTrue(results.isNotEmpty())
    assertEquals(2, results.first().pageNumber)
    assertTrue(results.first().supportingExcerpt.contains("Central Line", ignoreCase = true))
    assertTrue(results.first().relevanceScore > 0.05)
  }

  @Test
  fun `5_empty_query_returns_no_evidence_message`() {
    val doc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = createTestPdf(listOf("Ventilator-associated pneumonia prevention bundle.")),
        policyTitle = "VAP Bundle",
        filename = "vap.pdf",
      )

    val outcome = PolicyEngine.searchPolicies("   ", listOf(doc))
    assertTrue(outcome is SearchOutcome.NoEvidence)
    assertEquals(PolicyEngine.NO_EVIDENCE_MESSAGE, (outcome as SearchOutcome.NoEvidence).message)
  }

  @Test
  fun `6_empty_document_collection_returns_no_evidence_message`() {
    val outcome = PolicyEngine.searchPolicies("central line care", emptyList())
    assertTrue(outcome is SearchOutcome.NoEvidence)
    assertEquals(PolicyEngine.NO_EVIDENCE_MESSAGE, (outcome as SearchOutcome.NoEvidence).message)
  }

  @Test
  fun `7_no_match_returns_no_evidence_message`() {
    val doc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = createTestPdf(listOf("Fire evacuation assembly point and extinguisher checks.")),
        policyTitle = "Fire Safety",
        filename = "fire_safety.pdf",
      )

    val outcome =
      PolicyEngine.searchPolicies("pediatric chemotherapy intrathecal dosing", listOf(doc))
    assertTrue(outcome is SearchOutcome.NoEvidence)
    assertEquals(PolicyEngine.NO_EVIDENCE_MESSAGE, (outcome as SearchOutcome.NoEvidence).message)
  }

  @Test
  fun `8_and_9_render_evidence_page_produces_valid_non_empty_png`() {
    val pdfBytes =
      createTestPdf(
        listOf(
          "Page one title page.",
          "Page two documented criteria for packed red blood cell transfusion.",
        )
      )

    val pngBytes =
      PolicyEngine.renderEvidencePage(
        pdfBytes = pdfBytes,
        policyTitle = "Blood Transfusion Policy",
        filename = "blood_policy.pdf",
        pageNumber = 2,
      )

    // Verify valid PNG magic header: 89 50 4E 47 0D 0A 1A 0A
    assertTrue(pngBytes.size > 100)
    assertEquals(0x89.toByte(), pngBytes[0])
    assertEquals(0x50.toByte(), pngBytes[1])
    assertEquals(0x4E.toByte(), pngBytes[2])
    assertEquals(0x47.toByte(), pngBytes[3])

    val bitmap = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
    assertNotNull(bitmap)
    assertTrue(bitmap.width >= 600)
    assertTrue(bitmap.height >= 600)
  }

  @Test
  fun `10_invalid_and_empty_pdf_handling`() {
    val corrupt =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = "NOT A VALID PDF FILE".toByteArray(),
        policyTitle = "Corrupt",
        filename = "corrupt.pdf",
      )
    assertEquals(PolicyStatus.INVALID_OR_CORRUPT, corrupt.status)
    assertFalse(corrupt.isSearchable)

    val empty =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = ByteArray(0),
        policyTitle = "Empty",
        filename = "empty.pdf",
      )
    assertEquals(PolicyStatus.EMPTY_FILE, empty.status)
    assertFalse(empty.isSearchable)
  }

  @Test
  fun `11_nonexistent_page_handling_throws_illegal_argument`() {
    val pdfBytes = createTestPdf(listOf("Single page hospital policy."))

    val pageZeroThrown =
      runCatching {
        PolicyEngine.renderEvidencePage(pdfBytes, "Single Page", "single.pdf", 0)
      }.exceptionOrNull()
    assertTrue(pageZeroThrown is IllegalArgumentException)

    val outOfRangeThrown =
      runCatching {
        PolicyEngine.renderEvidencePage(pdfBytes, "Single Page", "single.pdf", 5)
      }.exceptionOrNull()
    assertTrue(outOfRangeThrown is IllegalArgumentException)
  }

  @Test
  fun `12_multiple_policies_with_different_and_duplicate_filenames`() {
    val icuDoc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes =
          createTestPdf(
            listOf("Ventilator-associated pneumonia prevention: elevate head of bed 30 to 45 degrees.")
          ),
        policyTitle = "VAP Prevention Policy",
        filename = "vap_prevention.pdf",
      )
    val bloodDoc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes =
          createTestPdf(
            listOf("Documented criteria for blood transfusion include hemoglobin below threshold and active bleeding.")
          ),
        policyTitle = "Blood Transfusion Policy",
        filename = "blood_transfusion.pdf",
      )
    val duplicateNameDoc =
      PolicyEngine.extractPolicyPdf(
        pdfBytes =
          createTestPdf(
            listOf("Duplicate filename addendum for blood transfusion consent verification.")
          ),
        policyTitle = "Blood Transfusion Addendum",
        filename = "blood_transfusion.pdf",
      )

    val vapSearch =
      PolicyEngine.searchPolicies(
        "ventilator-associated pneumonia prevention",
        listOf(icuDoc, bloodDoc, duplicateNameDoc),
      )
    assertTrue(vapSearch is SearchOutcome.Results)
    val vapTop = (vapSearch as SearchOutcome.Results).items.first()
    assertEquals("vap_prevention.pdf", vapTop.filename)
    assertEquals(icuDoc.id, vapTop.policyId)

    val bloodSearch =
      PolicyEngine.searchPolicies(
        "blood transfusion consent criteria",
        listOf(icuDoc, bloodDoc, duplicateNameDoc),
      )
    assertTrue(bloodSearch is SearchOutcome.Results)
    val bloodIds = (bloodSearch as SearchOutcome.Results).items.map { it.policyId }.toSet()
    assertTrue(bloodIds.contains(bloodDoc.id))
    assertTrue(bloodIds.contains(duplicateNameDoc.id))
    assertFalse(bloodDoc.id == duplicateNameDoc.id)
  }

  @Test
  fun `13_blank_image_only_pdf_flags_ocr_limitation`() {
    val blankPdf = createTestPdf(listOf(""))
    val extracted =
      PolicyEngine.extractPolicyPdf(
        pdfBytes = blankPdf,
        policyTitle = "Scanned Policy",
        filename = "scanned_policy.pdf",
      )

    assertEquals(PolicyStatus.NO_EXTRACTABLE_TEXT, extracted.status)
    assertFalse(extracted.isSearchable)
    assertTrue(extracted.statusMessage.contains("OCR", ignoreCase = true))
  }
}
