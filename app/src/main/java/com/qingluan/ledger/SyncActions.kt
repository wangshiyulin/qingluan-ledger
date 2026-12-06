package com.qingluan.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                save,
                Modifier.weight(1f).heightIn(min = 48.dp).testTag("sync-save"),
                enabled = !busy,
            ) {
                Text("保存连接")
            }
            OutlinedButton(
                test,
                Modifier.weight(1f).heightIn(min = 48.dp).testTag("sync-test"),
                enabled = !busy,
            ) {
                Text("测试连接")
            }
        }
        TextButton(
            clear,
            Modifier.align(Alignment.End).testTag("sync-clear"),
            enabled = !busy,
            colors = transparentButtonColors(),
        ) {
            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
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
            Icon(Icons.Rounded.CloudUpload, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("上传备份")
        }
        OutlinedButton(
            restore,
            Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sync-restore"),
            enabled = !busy,
        ) {
            Icon(Icons.Rounded.CloudDownload, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("下载恢复")
        }
    }
}
