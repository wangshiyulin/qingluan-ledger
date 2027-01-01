package com.qingluan.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun PageBackButton(onClick: () -> Unit, description: String = "返回") {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.size(48.dp)
            .pressResponse(source)
            .testTag("page-back")
            .clickable(
                source,
                null,
                role = Role.Button,
                onClick = feedbackClick(onClick),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.size(40.dp).tonalIcon(), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, description, Modifier.size(22.dp))
        }
    }
}
