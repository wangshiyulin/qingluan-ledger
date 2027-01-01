package com.qingluan.ledger

import android.graphics.Typeface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberAppFont(style: AppAppearance): FontFamily {
    if (style.fontFamily != "custom") return systemFontFamily(style.fontFamily)
    val context = LocalContext.current.applicationContext
    val family by
        produceState<FontFamily>(FontFamily.Default, style.customFontId) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                            FontFamily(
                                Typeface.createFromFile(
                                    FontFiles.file(context, style.customFontId) ?: error("字体不存在")
                                )
                            )
                        }
                        .getOrDefault(FontFamily.Default)
                }
        }
    return family
}
