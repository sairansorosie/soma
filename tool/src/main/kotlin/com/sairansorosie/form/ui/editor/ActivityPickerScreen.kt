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
import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.ui.components.ActivityIcon
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

internal class ActivityPickerScreen(activity: SealedLightActivity, private val initial: ActivityType?, private val title: String = "Activity") :
    SimpleLightScreen<ActivityType>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(title),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
                LightScrollView {
                ActivityType.entries.sortedWith(compareBy<ActivityType> { it == ActivityType.OTHER }.thenBy { it.label }).forEach { item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { selected = item == initial }
                        .lightClickable(role = Role.RadioButton, onClickLabel = item.label) { goBack(item) }
                        .padding(start = 1f.gridUnitsAsDp(), top = 0.75f.gridUnitsAsDp(), bottom = 0.75f.gridUnitsAsDp()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                        ActivityIcon(item, size = 14.dp, decorative = true)
                        LightText(item.label, LightTextVariant.Copy, Modifier.weight(1f), underline = item == initial)
                    }
                }
                }
            }
        }
    }
}
