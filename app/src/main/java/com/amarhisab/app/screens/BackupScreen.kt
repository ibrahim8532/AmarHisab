package com.amarhisab.app.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amarhisab.app.R
import com.amarhisab.app.data.backup.backupFileName
import com.amarhisab.app.data.models.AppSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch


private enum class BackupStatus { SUCCESS, ERROR }

/**
 * Backup / export screen.
 *
 * Tapping the save button opens the Android file picker, so the user chooses
 * exactly where the backup ZIP goes (phone storage, Google Drive, ...).
 * No storage permission is needed for this.
 */
@Composable
fun BackupScreen(
    settingsFlow: Flow<AppSettings>,
    onExportBackup: suspend (Uri) -> Boolean,
    onBack: () -> Unit
) {
    val settings by settingsFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    var isExporting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<BackupStatus?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            isExporting = true
            status = null
            scope.launch {
                val success = onExportBackup(uri)
                isExporting = false
                status = if (success) BackupStatus.SUCCESS else BackupStatus.ERROR
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(30.dp)
        ) {
            Text(
                stringResource(R.string.backup_back),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            stringResource(R.string.backup_title),
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(5.dp))

        Text(
            stringResource(R.string.backup_subtitle),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    stringResource(R.string.backup_explanation),
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(Modifier.height(14.dp))

                val lastBackupAt = settings?.lastBackupAt
                Text(
                    text = if (lastBackupAt == null) {
                        stringResource(R.string.backup_last_never)
                    } else {
                        stringResource(
                            R.string.backup_last_at,
                            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                .format(Date(lastBackupAt))
                        )
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        createDocumentLauncher.launch(
                            backupFileName(System.currentTimeMillis())
                        )
                    },
                    enabled = !isExporting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.backup_save_button))
                }

                if (isExporting) {
                    Spacer(Modifier.height(14.dp))
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.backup_saving))
                }

                when (status) {
                    BackupStatus.SUCCESS -> {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.backup_success),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    BackupStatus.ERROR -> {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.backup_error),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    null -> Unit
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            stringResource(R.string.backup_restore_note),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        }
    }
}
