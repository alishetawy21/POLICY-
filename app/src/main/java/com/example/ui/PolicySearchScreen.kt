package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Pageview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.engine.SearchOutcome
import com.example.engine.SearchResult
import com.example.ui.theme.ClinicalBlue
import com.example.ui.theme.CoolGreyBackground
import com.example.ui.theme.HospitalNavy
import com.example.ui.theme.IceSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SoftGreySurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import java.util.Locale

@Composable
fun PolicySearchScreen(
  viewModel: PolicySearchViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val pdfPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) {
        viewModel.importPdfUris(context, uris)
      }
    }

  LaunchedEffect(uiState.userMessage) {
    val msg = uiState.userMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearUserMessage()
    }
  }

  var selectedPhoneTab by rememberSaveable { mutableIntStateOf(0) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isTabletLayout = maxWidth >= 840.dp

    if (!isTabletLayout && selectedPhoneTab != 0) {
      BackHandler { selectedPhoneTab = 0 }
    }

    Scaffold(
      containerColor = CoolGreyBackground,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        HospitalTopHeader(
          onPrivacyClick = { viewModel.setShowPrivacyDialog(true) },
        )
      },
      bottomBar = {
        if (!isTabletLayout) {
          NavigationBar(
            containerColor = PureWhite,
            windowInsets = WindowInsets.navigationBars,
          ) {
            NavigationBarItem(
              selected = selectedPhoneTab == 0,
              onClick = { selectedPhoneTab = 0 },
              icon = {
                Icon(
                  imageVector =
                    if (selectedPhoneTab == 0) Icons.Filled.Search else Icons.Outlined.Search,
                  contentDescription = "Search Policies",
                )
              },
              label = { Text("Search") },
              modifier = Modifier.testTag("nav_search_tab"),
            )
            NavigationBarItem(
              selected = selectedPhoneTab == 1,
              onClick = { selectedPhoneTab = 1 },
              icon = {
                Icon(
                  imageVector =
                    if (selectedPhoneTab == 1) Icons.Filled.FolderOpen
                    else Icons.Outlined.FolderOpen,
                  contentDescription = "Policy Library",
                )
              },
              label = {
                Text("Policies (${uiState.documents.size})")
              },
              modifier = Modifier.testTag("nav_policies_tab"),
            )
          }
        }
      },
    ) { innerPadding ->
      if (isTabletLayout) {
        Row(
          modifier =
            Modifier.fillMaxSize()
              .padding(innerPadding)
              .padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          PolicyLibraryPanel(
            documents = uiState.documents,
            isImporting = uiState.isImporting,
            importProgressText = uiState.importProgressText,
            onUploadClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
            onEditTitle = viewModel::updatePolicyTitle,
            onRemovePolicy = viewModel::removePolicy,
            onClearAll = viewModel::clearAllPolicies,
            modifier = Modifier.weight(0.4f).fillMaxHeight(),
          )

          SearchAndResultsPanel(
            uiState = uiState,
            onQueryChange = viewModel::onQueryChange,
            onSearch = { viewModel.runSearch() },
            onExampleClick = { example -> viewModel.runSearch(example) },
            onViewEvidence = { result -> viewModel.openEvidencePage(context, result) },
            onOpenLibrary = {},
            showUploadShortcut = false,
            modifier = Modifier.weight(0.6f).fillMaxHeight(),
          )
        }
      } else {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .padding(innerPadding)
              .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          if (selectedPhoneTab == 0) {
            SearchAndResultsPanel(
              uiState = uiState,
              onQueryChange = viewModel::onQueryChange,
              onSearch = { viewModel.runSearch() },
              onExampleClick = { example -> viewModel.runSearch(example) },
              onViewEvidence = { result -> viewModel.openEvidencePage(context, result) },
              onOpenLibrary = { selectedPhoneTab = 1 },
              showUploadShortcut = uiState.documents.isEmpty(),
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            PolicyLibraryPanel(
              documents = uiState.documents,
              isImporting = uiState.isImporting,
              importProgressText = uiState.importProgressText,
              onUploadClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
              onEditTitle = viewModel::updatePolicyTitle,
              onRemovePolicy = viewModel::removePolicy,
              onClearAll = viewModel::clearAllPolicies,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
    }
  }

  uiState.activeEvidence?.let { evidenceState ->
    EvidenceViewerDialog(
      state = evidenceState,
      onDismiss = viewModel::closeEvidencePage,
      onSavePng = { uri -> viewModel.saveEvidencePngToUri(context, uri) },
    )
  }

  if (uiState.showPrivacyDialog) {
    PrivacyAndLimitationsDialog(
      onDismiss = { viewModel.setShowPrivacyDialog(false) },
    )
  }
}

@Composable
private fun HospitalTopHeader(
  onPrivacyClick: () -> Unit,
) {
  Surface(
    color = HospitalNavy,
    contentColor = PureWhite,
    shadowElevation = 2.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = ClinicalBlue,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.LocalHospital,
          contentDescription = null,
          tint = PureWhite,
          modifier = Modifier.padding(10.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.app_header_title),
          style = MaterialTheme.typography.titleLarge,
          color = PureWhite,
        )
        Text(
          text = stringResource(R.string.app_header_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = PureWhite.copy(alpha = 0.85f),
        )
      }
      TextButton(
        onClick = onPrivacyClick,
        colors = ButtonDefaults.textButtonColors(contentColor = PureWhite),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("privacy_notice_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Security,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Privacy & OCR", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchAndResultsPanel(
  uiState: PolicySearchUiState,
  onQueryChange: (String) -> Unit,
  onSearch: () -> Unit,
  onExampleClick: (String) -> Unit,
  onViewEvidence: (SearchResult) -> Unit,
  onOpenLibrary: () -> Unit,
  showUploadShortcut: Boolean,
  modifier: Modifier = Modifier,
) {
  val keyboardController = LocalSoftwareKeyboardController.current
  val exampleQuestions =
    listOf(
      stringResource(R.string.example_q_1),
      stringResource(R.string.example_q_2),
      stringResource(R.string.example_q_3),
    )

  LazyColumn(
    modifier = modifier.testTag("search_results_list"),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(bottom = 12.dp),
  ) {
    // Search Box Card
    item(key = "search_controls") {
      Surface(
        color = PureWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.search_section_title),
              style = MaterialTheme.typography.titleLarge,
              color = HospitalNavy,
            )
            Surface(
              color = IceSurface,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = "LOCAL TF-IDF • EVIDENCE ONLY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = HospitalNavy,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChange,
            placeholder = {
              Text(
                text = stringResource(R.string.search_hint),
                style = MaterialTheme.typography.bodyLarge,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = HospitalNavy,
              )
            },
            trailingIcon = {
              if (uiState.query.isNotEmpty()) {
                IconButton(
                  onClick = { onQueryChange("") },
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("clear_query_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Clear,
                    contentDescription = "Clear search query",
                  )
                }
              }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions =
              KeyboardActions(
                onSearch = {
                  keyboardController?.hide()
                  onSearch()
                }
              ),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HospitalNavy,
                unfocusedBorderColor = SlateBorder,
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = CoolGreyBackground,
              ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("search_query_input"),
          )

          Spacer(modifier = Modifier.height(10.dp))

          Button(
            onClick = {
              keyboardController?.hide()
              onSearch()
            },
            enabled = !uiState.isSearching,
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("search_policies_button"),
            shape = RoundedCornerShape(10.dp),
            colors =
              ButtonDefaults.buttonColors(containerColor = HospitalNavy, contentColor = PureWhite),
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.search_button),
              style = MaterialTheme.typography.labelLarge,
            )
          }

          if (uiState.isSearching) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HospitalNavy)
          }

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = stringResource(R.string.example_questions_label),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            exampleQuestions.forEachIndexed { idx, question ->
              AssistChip(
                onClick = {
                  keyboardController?.hide()
                  onExampleClick(question)
                },
                label = {
                  Text(
                    text = question,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HospitalNavy,
                  )
                },
                colors = AssistChipDefaults.assistChipColors(containerColor = IceSurface),
                border = BorderStroke(1.dp, SlateBorder),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("example_chip_${idx + 1}"),
              )
            }
          }
        }
      }
    }

    // Results Area
    when (val outcome = uiState.searchOutcome) {
      null -> {
        item(key = "empty_prompt") {
          Surface(
            color = PureWhite,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = ClinicalBlue,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = stringResource(R.string.empty_search_prompt),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
              )
              if (showUploadShortcut) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                  onClick = onOpenLibrary,
                  colors = ButtonDefaults.buttonColors(containerColor = ClinicalBlue),
                  modifier =
                    Modifier.heightIn(min = 48.dp).testTag("go_to_upload_shortcut_button"),
                ) {
                  Text("Upload Policy PDFs")
                }
              }
            }
          }
        }
      }
      is SearchOutcome.NoEvidence -> {
        item(key = "no_evidence") {
          Surface(
            color = WarningAmberContainer,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("no_evidence_card"),
          ) {
            Column(modifier = Modifier.padding(20.dp)) {
              Text(
                text = "No Supporting Evidence Found",
                style = MaterialTheme.typography.titleMedium,
                color = WarningAmber,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = outcome.message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
              )
            }
          }
        }
      }
      is SearchOutcome.Results -> {
        item(key = "results_header") {
          Surface(
            color = PureWhite,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text =
                  "${outcome.items.size} Matching Policy Page${if (outcome.items.size == 1) "" else "s"}",
                style = MaterialTheme.typography.titleMedium,
                color = HospitalNavy,
              )
              Text(
                text = "TF-IDF relevance score (not probability)",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
          }
        }
        items(
          items = outcome.items,
          key = { "${it.policyId}_${it.pageNumber}" },
        ) { item ->
          SearchResultCard(
            result = item,
            onViewEvidence = { onViewEvidence(item) },
          )
        }
      }
    }
  }
}

@Composable
private fun SearchResultCard(
  result: SearchResult,
  onViewEvidence: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .testTag("result_card_${result.policyId}_p${result.pageNumber}"),
    shape = RoundedCornerShape(10.dp),
    colors = CardDefaults.cardColors(containerColor = PureWhite),
    border = BorderStroke(1.dp, SlateBorder),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = result.policyTitle,
            style = MaterialTheme.typography.titleMedium,
            color = HospitalNavy,
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "FILE: ${result.filename}  •  PAGE ${result.pageNumber}",
            style = MaterialTheme.typography.labelMedium,
            color = ClinicalBlue,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          color = IceSurface,
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = String.format(Locale.US, "Score: %.3f", result.relevanceScore),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = HospitalNavy,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Surface(
        color = SoftGreySurface.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = "RETRIEVED POLICY TEXT (EXCERPT)",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = TextSecondary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = result.supportingExcerpt,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = onViewEvidence,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ClinicalBlue, contentColor = PureWhite),
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("view_evidence_${result.policyId}_p${result.pageNumber}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Pageview,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.view_evidence_page),
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }
}

@Composable
private fun PrivacyAndLimitationsDialog(
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.privacy_notice_title),
        style = MaterialTheme.typography.titleLarge,
        color = HospitalNavy,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
          color = IceSurface,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.privacy_notice_summary),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = HospitalNavy,
            modifier = Modifier.padding(10.dp),
          )
        }
        Text(
          text = stringResource(R.string.privacy_notice_body),
          style = MaterialTheme.typography.bodyMedium,
          color = TextPrimary,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = HospitalNavy),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("close_privacy_dialog"),
      ) {
        Text("Understood")
      }
    },
  )
}
