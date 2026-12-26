package com.sairansorosie.form.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

/** Explicit development milestone boundary, not a simulated successful action. */
class DeferredDestination(
    activity: SealedLightActivity,
    private val destination: String,
    private val context: String? = null,
) : SimpleLightScreen<Unit>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(
                Modifier.fillMaxSize().background(colors.background).padding(horizontal = 1f.gridUnitsAsDp()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LightText("$destination is not implemented yet.", LightTextVariant.Copy)
                context?.let { LightText(it, LightTextVariant.Detail, lighten = true) }
                Box(
                    Modifier.heightIn(min = 48.dp).lightClickable(role = Role.Button) { goBack() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LightText("Back", LightTextVariant.Fine)
                }
            }
        }
    }
}
