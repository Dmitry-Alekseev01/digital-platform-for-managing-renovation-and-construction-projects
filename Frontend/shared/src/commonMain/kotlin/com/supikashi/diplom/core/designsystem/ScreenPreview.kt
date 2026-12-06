package com.supikashi.diplom.core.designsystem

import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_NIGHT_NO
import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_NIGHT_YES
import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_TYPE_NORMAL
import androidx.compose.ui.tooling.preview.Preview

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION)
@Preview(name = "Light", widthDp = 390, heightDp = 844, uiMode = UI_MODE_TYPE_NORMAL or UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 390, heightDp = 844, uiMode = UI_MODE_TYPE_NORMAL or UI_MODE_NIGHT_YES)
internal annotation class ScreenPreview
