package com.sairansorosie.form.ui.details

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.MeasurementSystem
import com.sairansorosie.form.domain.session.ResultField
import com.sairansorosie.form.domain.session.ResultMetric
import com.sairansorosie.form.domain.session.WorkoutResultFormatter
import com.sairansorosie.form.domain.session.WorkoutResults
import com.sairansorosie.form.domain.session.effortLabels
import com.sairansorosie.form.domain.session.satisfactionLabels
import com.thelightphone.sdk.ui.*

/** Sparse read-only actual results, separate from the frozen prescription. */
@Composable
internal fun WorkoutResultsContent(results: WorkoutResults, activity: ActivityType) {
    val system = MeasurementSystem.IMPERIAL
    val metrics = WorkoutResultFormatter.metrics(results, activity, system).filterNot {
        it.label == ResultField.EFFORT.label || it.label == ResultField.SATISFACTION.label
    }
    val effort = results.effort?.takeIf { it in 1..5 }
    val satisfaction = results.satisfaction?.takeIf { it in 1..5 }
    val notes = WorkoutResultFormatter.value(ResultField.NOTES, results, activity, system)
    if (metrics.isEmpty() && notes == null && effort == null && satisfaction == null) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.75f.gridUnitsAsDp())) {
        if (metrics.isNotEmpty()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 280.dp
                Column(verticalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                    if (stacked) {
                        metrics.forEach { Metric(it, Modifier.fillMaxWidth()) }
                    } else {
                        metrics.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                                pair.forEach { Metric(it, Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        if (effort != null || satisfaction != null) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 280.dp
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(0.75f.gridUnitsAsDp())) {
                        effort?.let { RatingSummary(ResultField.EFFORT, it, Modifier.fillMaxWidth()) }
                        satisfaction?.let { RatingSummary(ResultField.SATISFACTION, it, Modifier.fillMaxWidth()) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                        effort?.let { RatingSummary(ResultField.EFFORT, it, Modifier.weight(1f)) }
                        satisfaction?.let { RatingSummary(ResultField.SATISFACTION, it, Modifier.weight(1f)) }
                        if (effort == null || satisfaction == null) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        notes?.let {
            Column(verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
                LightText("Notes", LightTextVariant.Detail, lighten = true)
                LightText(it, LightTextVariant.Paragraph)
            }
        }
    }
}

@Composable
private fun Metric(metric: ResultMetric, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
        LightText(if (metric.label == ResultField.HEART_RATE.label) "Avg. HR" else metric.label, LightTextVariant.Detail, lighten = true)
        LightText(metric.value, LightTextVariant.Copy)
    }
}

/** A cumulative intensity ladder and a positional sentiment scale share the same footprint.
 * Text carries the accessible meaning; the Canvas is decorative.
 */
@Composable
private fun RatingSummary(field: ResultField, value: Int, modifier: Modifier) {
    val effort = field == ResultField.EFFORT
    val label = (if (effort) effortLabels else satisfactionLabels)[value - 1]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
        LightText(field.label, LightTextVariant.Detail, lighten = true)
        RatingGraphic(field, value, Modifier.widthIn(max = 100.dp).fillMaxWidth().height(24.dp))
        LightText(label, LightTextVariant.Paragraph)
    }
}
