package com.sairansorosie.form.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

sealed interface MonthJumpResult {
    data class Month(val value: YearMonth) : MonthJumpResult
    data object CurrentMonth : MonthJumpResult
}

/** Native child: Back cancels; a month tap navigates immediately. */
class MonthJumpScreen(activity: SealedLightActivity, private val initial: YearMonth) : SimpleLightScreen<MonthJumpResult>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            var year by remember { mutableIntStateOf(initial.year) }
            Column(Modifier.fillMaxSize().background(colors.background).padding(horizontal = 1f.gridUnitsAsDp()).verticalScroll(rememberScrollState())) {
                val headerHeight = 3f.gridUnitsAsDp()
                Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                Row(Modifier.fillMaxWidth().height(headerHeight), verticalAlignment = Alignment.CenterVertically) {
                    CalendarArrow("Back", previous = true, iconSize = 1.15f, targetHeight = headerHeight) { goBack() }
                    LightText("Jump to month", LightTextVariant.Subheading, Modifier.weight(1f), align = TextAlign.Center)
                    Spacer(Modifier.width(48.dp))
                }
                Row(Modifier.fillMaxWidth().height(headerHeight), verticalAlignment = Alignment.CenterVertically) {
                    CalendarArrow("Previous year", previous = true, enabled = year > 1,
                        iconSize = 1.15f, targetHeight = headerHeight) { year-- }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        LightText(year.toString(), LightTextVariant.Subheading)
                    }
                    CalendarArrow("Next year", previous = false, enabled = year < 9999,
                        iconSize = 1.15f, targetHeight = headerHeight) { year++ }
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(LightThemeTokens.colors.contentSecondary.copy(alpha = 0.25f)))
                Spacer(Modifier.height(4.dp))
                Month.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { month ->
                            val chosen = initial == YearMonth.of(year, month)
                            Box(
                                Modifier.weight(1f).heightIn(min = 58.dp)
                                    .semantics { selected = chosen }
                                    .lightClickable(role = Role.Button, onClickLabel = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)) {
                                        goBack(MonthJumpResult.Month(YearMonth.of(year, month)))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.widthIn(min = 64.dp).heightIn(min = 32.dp)
                                        .then(if (chosen) Modifier.border(1.dp, colors.content, CircleShape) else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LightText(month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), LightTextVariant.Paragraph,
                                        Modifier.padding(horizontal = 8.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.heightIn(min = 48.dp).lightClickable(role = Role.Button, onClickLabel = "Return to current month") {
                            goBack(MonthJumpResult.CurrentMonth)
                        }.padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText("Current month", LightTextVariant.Fine, lighten = true)
                    }
                }
            }
        }
    }
}
