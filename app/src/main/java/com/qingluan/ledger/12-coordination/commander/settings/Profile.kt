package com.qingluan.ledger

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ProfileHeader(vm: LedgerViewModel, rows: List<Entry>, cats: List<Category> = emptyList()) {
    val context = LocalContext.current
    val profile by vm.profile.collectAsState()
    val hideAmounts = LocalExperience.current.hideAmounts
    val stats = remember(rows, cats) { profileStats(rows, cats) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var nickname by rememberSaveable(profile.nickname) { mutableStateOf(profile.nickname) }
    val feedback = rememberAppFeedback()
    var image by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(profile.avatarRevision) {
        image =
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(File(context.filesDir, "avatar.jpg").path)
            }
    }
    DisposableEffect(image) {
        val old = image
        onDispose { old?.recycle() }
    }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    var cropCameraPath by remember { mutableStateOf("") }
    var cameraPath by rememberSaveable { mutableStateOf("") }
    val photo = rememberImagePicker({ cropUri = it }, { vm.message.value = "无法打开系统图片选择器" })
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (cameraPath.isNotEmpty()) {
                val file = File(cameraPath)
                if (success) {
                    val uri =
                        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    cropCameraPath = file.path
                    cropUri = uri
                } else file.delete()
                cameraPath = ""
            }
        }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(64.dp).elasticClickable { editing = true }.testTag("profile-avatar")
            ) {
                Box(Modifier.fillMaxSize().clip(CircleShape)) {
                    val avatarImage = image
                    if (avatarImage != null)
                        Image(
                            avatarImage.asImageBitmap(),
                            "头像",
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    else
                        Image(
                            painterResource(R.drawable.brand_logo),
                            "头像",
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                }
                Surface(
                    Modifier.align(Alignment.BottomEnd).size(24.dp).testTag("profile-edit-badge"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.Outlined.Edit,
                        null,
                        Modifier.padding(4.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(Modifier.weight(1f).elasticClickable { editing = true }.padding(start = 16.dp)) {
                Text(
                    profile.nickname.ifBlank { "青鸾记账" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
                Text(
                    "已记账 ${stats.days} 天   ·   ${stats.count} 笔",
                    Modifier.padding(top = 5.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(.42f))
        stats.balances.forEach { (code, amount) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "累计结余 · " + code,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    visibleMoney(amount, code, hideAmounts),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(.42f))
    }
    if (editing)
        GlassAlertDialog(
            onDismissRequest = {
                editing = false
                nickname = profile.nickname
            },
            title = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("个人资料", Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            vm.resetProfile()
                            nickname = ""
                            editing = false
                        }
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Outlined.RestartAlt, "重置个人资料")
                    }
                }
            },
            text = {
                Column {
                    OutlinedTextField(
                        nickname,
                        { nickname = it.take(24) },
                        Modifier.fillMaxWidth().testTag("profile-nickname"),
                        singleLine = true,
                        label = { Text("昵称") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            onClick = {
                                feedback()
                                try {
                                    photo()
                                } catch (_: Exception) {
                                    vm.message.value = "无法打开相册"
                                }
                            }
                        ) {
                            Text("相册")
                        }
                        TextButton(
                            onClick = {
                                feedback()
                                try {
                                    val directory =
                                        File(context.cacheDir, "camera").apply { mkdirs() }
                                    val file = File.createTempFile("avatar-", ".jpg", directory)
                                    cameraPath = file.path
                                    camera.launch(
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.files",
                                            file,
                                        )
                                    )
                                } catch (e: Exception) {
                                    if (cameraPath.isNotEmpty()) File(cameraPath).delete()
                                    cameraPath = ""
                                    vm.message.value =
                                        if (e is android.content.ActivityNotFoundException)
                                            "没有可用的相机"
                                        else "无法打开相机"
                                }
                            }
                        ) {
                            Text("拍照")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.nickname(nickname)
                        editing = false
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editing = false
                        nickname = profile.nickname
                    }
                ) {
                    Text("取消")
                }
            },
        )
    cropUri?.let { uri ->
        AvatarCropDialog(
            uri,
            dismiss = {
                cropUri = null
                if (cropCameraPath.isNotBlank()) File(cropCameraPath).delete()
                cropCameraPath = ""
            },
            save = { bitmap ->
                vm.action {
                    try {
                        commitAvatar(context, bitmap)
                        context.preferences.edit {
                            it[
                                androidx.datastore.preferences.core.longPreferencesKey(
                                    "avatarRevision"
                                )] = System.nanoTime()
                        }
                        if (cropCameraPath.isNotBlank()) File(cropCameraPath).delete()
                        cropCameraPath = ""
                        cropUri = null
                    } finally {
                        cropUri = null
                        bitmap.recycle()
                    }
                }
            },
        )
    }
}
