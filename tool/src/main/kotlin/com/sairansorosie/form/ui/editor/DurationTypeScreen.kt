package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.model.*
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

internal class DurationTypeScreen(activity: SealedLightActivity, private val activityType: ActivityType,
    private val current: StepTargetType) : SimpleLightScreen<StepTargetType>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text("Duration type"),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
                LightScrollView {
                StepTargetType.available(activityType).forEach { type ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { selected = type == current }
                        .lightClickable(role = Role.RadioButton, onClickLabel = type.labelFor(activityType)) { goBack(type) }
                        .padding(start = 1f.gridUnitsAsDp(), top = 0.75f.gridUnitsAsDp(), bottom = 0.75f.gridUnitsAsDp()), verticalAlignment = Alignment.CenterVertically) {
                        LightText(type.labelFor(activityType), LightTextVariant.Copy, Modifier.weight(1f), underline = type == current)
                    }
                }
                }
            }
        }
    }
}
