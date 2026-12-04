package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ZoomInMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.CoolGreyBackground
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HospitalNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextSecondary

@Composable
fun EvidenceViewerDialog(
  state: EvidenceViewerState,
  onDismiss: () -> Unit,
  onSavePng: (android.net.Uri) -> Unit,
) {
  val context = LocalContext.current
  val createDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
      if (uri != null) {
        onSavePng(uri)
      }
    }

  val decodedBitmap =
    remember(state.pngBytes) {
      state.pngBytes?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
    }

  var scale by remember(state.pngBytes) { mutableFloatStateOf(1f) }
  var offset by remember(state.pngBytes) { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackHandler(onBack = onDismiss)

    Surface(
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
      color = CoolGreyBackground,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Navy header bar
        Surface(color = HospitalNavy, contentColor = PureWhite) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.evidence_viewer_title),
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite,
              )
              Text(
                text = "${state.policyTitle} • ${state.filename} • Page ${state.pageNumber}",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (decodedBitmap != null) {
              if (scale > 1.05f) {
                IconButton(
                  onClick = {
                    scale = 1f
                    offset = Offset.Zero
                  },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("reset_zoom_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ZoomInMap,
                    contentDescription = "Reset zoom",
                    tint = PureWhite,
                  )
                }
              }
              Button(
                onClick = { createDocumentLauncher.launch(state.suggestedDownloadFilename()) },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = HospitalNavy,
                  ),
                shape = RoundedCornerShape(8.dp),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("download_evidence_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Download,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.download_evidence_image))
              }
              Spacer(modifier = Modifier.width(8.dp))
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("close_evidence_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.evidence_close),
                tint = PureWhite,
              )
            }
          }
        }

        // Evidence image viewport
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(CoolGreyBackground)
              .pointerInput(decodedBitmap) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val newScale = (scale * zoom).coerceIn(1f, 4f)
                  scale = newScale
                  offset =
                    if (newScale > 1f) {
                      offset + pan
                    } else {
                      Offset.Zero
                    }
                }
              }
              .padding(12.dp),
          contentAlignment = Alignment.Center,
        ) {
          when {
            state.isLoading -> {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = HospitalNavy)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = "Rendering original PDF page ${state.pageNumber}…",
                  style = MaterialTheme.typography.bodyLarge,
                  color = TextSecondary,
                )
              }
            }
            state.errorMessage != null -> {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.ErrorOutline,
                  contentDescription = null,
                  tint = ErrorRed,
                  modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = state.errorMessage,
                  style = MaterialTheme.typography.bodyLarge,
                  color = ErrorRed,
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                  onClick = onDismiss,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(stringResource(R.string.evidence_close))
                }
              }
            }
            decodedBitmap != null -> {
              Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Image(
                  bitmap = decodedBitmap.asImageBitmap(),
                  contentDescription =
                    "Original evidence page ${state.pageNumber} from ${state.policyTitle}",
                  contentScale = ContentScale.FillWidth,
                  modifier =
                    Modifier.fillMaxWidth()
                      .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                      )
                      .testTag("evidence_page_image"),
                )
              }
            }
          }
        }
      }
    }
  }
}
