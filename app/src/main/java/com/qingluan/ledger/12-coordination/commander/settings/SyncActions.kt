package com.qingluan.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Same actions and touch targets for both transports, independent of form length. */
@Composable
internal fun SyncConnectionActions(
    busy: Boolean,
    save: () -> Unit,
    test: () -> Unit,
    clear: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ActionStrip(
            CardAction("保存连接", invoke = save),
            CardAction("测试连接", invoke = test),
            enabled = !busy,
        )
        TextButton(
            clear,
            Modifier.align(Alignment.End).testTag("sync-clear"),
            enabled = !busy,
            colors = transparentButtonColors(),
        ) {
            Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("清除")
        }
    }
}

@Composable
internal fun SyncTransferActions(busy: Boolean, upload: () -> Unit, restore: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            upload,
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sync-upload"),
            enabled = !busy,
        ) {
            Icon(Icons.Outlined.CloudUpload, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("上传备份")
        }
        OutlinedButton(
            restore,
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sync-restore"),
            enabled = !busy,
        ) {
            Icon(Icons.Outlined.CloudDownload, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("下载恢复")
        }
    }
}

@Composable
internal fun SyncMethodCard(
    provider: String,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    open: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = colors.secondaryContainer,
            ) {
                Icon(icon, null, Modifier.padding(10.dp).size(22.dp), tint = colors.primary)
            }
            Text(
                provider,
                Modifier.clickable(onClick = open),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
            )
            Text(title, style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(
                onClick = open,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Text("管理连接")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
            }
        }
    }
}
