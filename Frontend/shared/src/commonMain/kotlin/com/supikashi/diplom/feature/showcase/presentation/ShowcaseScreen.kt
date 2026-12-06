package com.supikashi.diplom.feature.showcase.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.supikashi.diplom.core.designsystem.*
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShowcaseScreen(onBack: () -> Unit) {
    val palette = LocalPalette.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var applied by rememberSaveable { mutableIntStateOf(-1) }
    var saved by rememberSaveable { mutableStateOf(false) }
    val samplesScroll = rememberScrollState()
    val tokensScroll = rememberScrollState()
    val tabs = listOf(NavItem(stringResource(Res.string.samples), Res.drawable.layout_tiles),
        NavItem(stringResource(Res.string.tokens), Res.drawable.swatches))
    FoundationLayout(
        title = stringResource(Res.string.showcase),
        headerAction = { AppIconButton(Res.drawable.chevron_back, stringResource(Res.string.go_back), onBack) },
        bottomBar = { FloatingNavBar(tabs, tab, { tab = it }) },
        scrollState = if (tab == 0) samplesScroll else tokensScroll,
    ) {
        if (tab == 0) {
            TextFieldSamples()
            val roles = listOf(stringResource(Res.string.customer), stringResource(Res.string.worker))
            SectionTitle(stringResource(Res.string.project_card))
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.x1)) {
                        Text(stringResource(Res.string.sample_project), style = MaterialTheme.typography.titleMedium)
                        Text(roles.getOrNull(applied) ?: stringResource(Res.string.no_role), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    }
                    AppIconButton(if (saved) Res.drawable.bookmark_filled else Res.drawable.bookmark,
                        stringResource(if (saved) Res.string.unsave else Res.string.save_sample), { saved = !saved })
                }
            }
            SectionTitle(stringResource(Res.string.profile_type))
            OptionSlider(roles, selected, { selected = it })
            PrimaryButton({ applied = selected }, Modifier.fillMaxWidth(), enabled = selected != applied) {
                Text(stringResource(Res.string.apply_role))
            }
            SecondaryButton({
                selected = 0
                applied = -1
                saved = false
            }, Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.reset_sample))
            }
        } else TokenSamples()
    }
}

@Composable
private fun TextFieldSamples() {
    val email = remember { TextFieldState() }
    val password = remember { TextFieldState() }
    val emailError = if (email.text.isNotEmpty() && '@' !in email.text) {
        stringResource(Res.string.sample_email_error)
    } else null

    SectionTitle(stringResource(Res.string.text_fields))
    AppTextField(
        state = email,
        label = stringResource(Res.string.email),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
        errorMessage = emailError,
    )
    AppTextField(
        state = password,
        label = stringResource(Res.string.password),
        isPassword = true,
    )
}

@Composable
private fun SectionTitle(title: String) = Text(title, style = MaterialTheme.typography.titleMedium)

@Composable
private fun TokenSamples() {
    val palette = LocalPalette.current
    val type = MaterialTheme.typography
    SectionTitle(stringResource(Res.string.palette))
    AppCard {
        for ((label, color) in listOf(
            Res.string.color_brand to palette.accent, Res.string.color_page to palette.page,
            Res.string.color_action to palette.actionSurface, Res.string.color_text to palette.ink,
            Res.string.color_outline to palette.outline, Res.string.color_selected to palette.selected,
            Res.string.color_error to palette.error,
        )) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.x3)) {
                Box(Modifier.size(Space.x8).background(color, CircleShape))
                Text(stringResource(label), style = type.bodyMedium)
            }
        }
    }
    SectionTitle(stringResource(Res.string.typography))
    AppCard {
        val samples: List<Pair<String, TextStyle>> = listOf(
            "Unbounded" to type.displayLarge, "Unbounded" to type.headlineLarge, "Unbounded" to type.titleMedium,
            "Exo 2" to type.titleLarge, "Exo 2" to type.bodyLarge, "Exo 2" to type.titleSmall,
            "Exo 2" to type.labelLarge, "Exo 2" to type.bodySmall,
        )
        samples.forEach { (font, style) ->
            Text("$font · ${style.fontSize.value.toInt()}/${style.lineHeight.value.toInt()}", style = style)
        }
    }
    SectionTitle(stringResource(Res.string.spacing))
    AppCard {
        listOf(Space.x1, Space.x2, Space.x3, Space.x4, Space.x5, Space.x6, Space.x8, Space.x10, Space.x12).forEach { space ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.x3)) {
                Text("${space.value.toInt()} dp", Modifier.width(56.dp), style = type.labelLarge)
                Box(Modifier.width(space).height(Space.x2).background(palette.accent, AppShapes.Capsule))
            }
        }
    }
}

@ScreenPreview
@Composable
private fun ShowcaseScreenPreview() {
    DiplomTheme {
        ShowcaseScreen(onBack = {})
    }
}
