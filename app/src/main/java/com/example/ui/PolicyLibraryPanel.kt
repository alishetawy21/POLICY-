package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PolicyDocument
import com.example.engine.PolicyStatus
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedContainer
import com.example.ui.theme.HospitalNavy
import com.example.ui.theme.IceSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SuccessTeal
import com.example.ui.theme.SuccessTealContainer
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

@Composable
fun PolicyLibraryPanel(
  documents: List<PolicyDocument>,
  isImporting: Boolean,
  importProgressText: String?,
  onUploadClick: () -> Unit,
  onEditTitle: (policyId: String, newTitle: String) -> Unit,
  onRemovePolicy: (policyId: String) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingDoc by remember { mutableStateOf<PolicyDocument?>(null) }

  val indexedCount = documents.count { it.isSearchable }
  val totalSearchablePages = documents.sumOf { it.searchablePageCount }
  val failedCount = documents.count { !it.isSearchable }

  Surface(
    modifier = modifier,
    color = PureWhite,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, SlateBorder),
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.upload_section_title),
            style = MaterialTheme.typography.titleLarge,
            color = HospitalNavy,
          )
          Text(
            text =
              if (documents.isEmpty()) {
                "Local PDF index (0 documents)"
              } else {
                "$indexedCount indexed • $totalSearchablePages searchable page${if (totalSearchablePages == 1) "" else "s"}" +
                  if (failedCount > 0) " • $failedCount flagged" else ""
              },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        if (documents.isNotEmpty()) {
          TextButton(
            onClick = onClearAll,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_policies_button"),
          ) {
            Text(stringResource(R.string.clear_policies_button), color = ErrorRed)
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = onUploadClick,
        enabled = !isImporting,
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("upload_pdfs_button"),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = HospitalNavy, contentColor = PureWhite),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.UploadFile,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.upload_pdfs_button),
          style = MaterialTheme.typography.labelLarge,
        )
      }

      if (isImporting) {
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HospitalNavy)
        if (!importProgressText.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = importProgressText,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (documents.isEmpty()) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .weight(1f, fill = false)
              .padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_policy_empty),
            contentDescription = "Hospital policy binders illustration",
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 170.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.empty_library_title),
            style = MaterialTheme.typography.titleMedium,
            color = HospitalNavy,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.empty_library_body),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().weight(1f),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(documents, key = { it.id }) { doc ->
            PolicyDocumentCard(
              document = doc,
              onEditTitleClick = { editingDoc = doc },
              onRemoveClick = { onRemovePolicy(doc.id) },
            )
          }
        }
      }
    }
  }

  editingDoc?.let { target ->
    EditPolicyTitleDialog(
      currentTitle = target.policyTitle,
      filename = target.filename,
      onDismiss = { editingDoc = null },
      onConfirm = { newTitle ->
        onEditTitle(target.id, newTitle)
        editingDoc = null
      },
    )
  }
}

@Composable
private fun PolicyDocumentCard(
  document: PolicyDocument,
  onEditTitleClick: () -> Unit,
  onRemoveClick: () -> Unit,
) {
  val (badgeBg, badgeFg, badgeIcon, badgeLabel) =
    when (document.status) {
      PolicyStatus.INDEXED ->
        Quad(
          SuccessTealContainer,
          SuccessTeal,
          Icons.Filled.CheckCircle,
          "INDEXED • ${document.searchablePageCount}/${document.totalPdfPages} PAGES",
        )
      PolicyStatus.NO_EXTRACTABLE_TEXT ->
        Quad(
          WarningAmberContainer,
          WarningAmber,
          Icons.Filled.WarningAmber,
          "NO TEXT • OCR REQUIRED",
        )
      PolicyStatus.PASSWORD_PROTECTED ->
        Quad(
          ErrorRedContainer,
          ErrorRed,
          Icons.Filled.Lock,
          "PASSWORD PROTECTED",
        )
      PolicyStatus.EMPTY_FILE ->
        Quad(
          ErrorRedContainer,
          ErrorRed,
          Icons.Filled.ErrorOutline,
          "EMPTY FILE",
        )
      PolicyStatus.INVALID_OR_CORRUPT ->
        Quad(
          ErrorRedContainer,
          ErrorRed,
          Icons.Filled.ErrorOutline,
          "UNREADABLE PDF",
        )
    }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("policy_card_${document.id}"),
    shape = RoundedCornerShape(10.dp),
    colors = CardDefaults.cardColors(containerColor = IceSurface.copy(alpha = 0.45f)),
    border = BorderStroke(1.dp, SlateBorder),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = Icons.Filled.Description,
          contentDescription = null,
          tint = HospitalNavy,
          modifier = Modifier.padding(top = 2.dp).size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = document.policyTitle,
            style = MaterialTheme.typography.titleMedium,
            color = HospitalNavy,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = document.filename,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onEditTitleClick,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_title_${document.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = stringResource(R.string.edit_title_cd),
            tint = HospitalNavy,
          )
        }
        IconButton(
          onClick = onRemoveClick,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("remove_policy_${document.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = stringResource(R.string.remove_policy_cd),
            tint = ErrorRed,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        color = badgeBg,
        shape = RoundedCornerShape(6.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = badgeIcon,
            contentDescription = null,
            tint = badgeFg,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = badgeFg,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = document.statusMessage,
        style = MaterialTheme.typography.bodyMedium,
        color = if (document.isSearchable) TextSecondary else badgeFg,
      )
    }
  }
}

@Composable
private fun EditPolicyTitleDialog(
  currentTitle: String,
  filename: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var draftTitle by remember(currentTitle) { mutableStateOf(currentTitle) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Assign Policy Title",
        style = MaterialTheme.typography.titleLarge,
        color = HospitalNavy,
      )
    },
    text = {
      Column {
        Text(
          text = "File: $filename",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = draftTitle,
          onValueChange = { draftTitle = it },
          label = { Text(stringResource(R.string.policy_title_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_policy_title_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(draftTitle) },
        enabled = draftTitle.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = HospitalNavy),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("save_policy_title_button"),
      ) {
        Text("Save Title")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text("Cancel")
      }
    },
  )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
