package com.bitstream.app.ui.screens.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bitstream.app.data.BackupManager
import com.bitstream.app.ui.components.BackPill
import com.bitstream.app.ui.components.ConfirmDialog
import com.bitstream.app.ui.components.Pressable
import com.bitstream.app.ui.components.findActivity
import com.bitstream.app.ui.i18n.LocalStrings
import com.bitstream.app.ui.theme.CloudMuted
import com.bitstream.app.ui.theme.Ink
import com.bitstream.app.ui.theme.InkSurface

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    // Restoring overwrites settings, lists and history, so confirm after the file
    // has been picked and before anything is applied.
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            val data = BackupManager.export(context).toByteArray()
            context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                ?: error("no output stream")
            true
        }.getOrDefault(false)
        toast(if (ok) s.extra.backupExported else s.extra.backupFailed)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingImport = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        BackPill(label = "‹ ${s.back}", onClick = onBack)
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.extra.backupTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = s.extra.backupDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = CloudMuted
        )
        Spacer(Modifier.height(20.dp))

        BackupAction(
            title = s.extra.backupExport,
            subtitle = s.extra.backupExportDesc
        ) { exportLauncher.launch("bitstream-backup.json") }

        BackupAction(
            title = s.extra.backupImport,
            subtitle = s.extra.backupImportDesc
        ) { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }

        Spacer(Modifier.height(40.dp))
    }

    pendingImport?.let { uri ->
        ConfirmDialog(
            title = s.extra.backupImport,
            message = s.extra.importBackupConfirm,
            confirmLabel = s.confirm,
            cancelLabel = s.cancel,
            onConfirm = {
                pendingImport = null
                val ok = runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().decodeToString()
                    } ?: error("no input stream")
                    BackupManager.import(context, text)
                    true
                }.getOrDefault(false)
                if (ok) {
                    toast(s.extra.backupImported)
                    // The stores read their preferences lazily, so restart to be sure
                    // every screen picks up the restored values.
                    context.findActivity()?.recreate()
                } else {
                    toast(s.extra.backupFailed)
                }
            },
            onCancel = { pendingImport = null }
        )
    }
}

@Composable
private fun BackupAction(title: String, subtitle: String, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(InkSurface)
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = CloudMuted)
        }
    }
}
