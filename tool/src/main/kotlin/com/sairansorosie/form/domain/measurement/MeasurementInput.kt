package com.sairansorosie.form.domain.measurement

import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.MeasurementSystem
import java.math.BigDecimal
import java.math.RoundingMode

/** Input precision proposal for M1.02 review; stored quantities are never rounded on display alone. */
object MeasurementInput {
    fun duration(hours: String, minutes: String, seconds: String, manual: Boolean): Long? {
        if (listOf(hours, minutes, seconds).all { it.isBlank() }) return null
        fun part(value: String): Long {
            if (value.isBlank()) return 0
            require(value.all { it in '0'..'9' }) { "Enter whole numbers" }
            return value.toLongOrNull() ?: throw IllegalArgumentException("Duration is too large")
        }
        val h = part(hours)
        val m = part(minutes)
        val s = part(seconds)
        require(m <= 59 && s <= 59) { "Minutes and seconds must be 0–59" }
        val result = Math.addExact(Math.addExact(Math.multiplyExact(h, 3600L), m * 60L), s)
        require(!manual || result > 0) { "Enter a positive duration or use automatic" }
        return result
    }

    fun distanceUnit(activity: ActivityType, system: MeasurementSystem): String = when {
        activity == ActivityType.SWIMMING && system == MeasurementSystem.IMPERIAL -> "yd"
        activity == ActivityType.SWIMMING -> "m"
        system == MeasurementSystem.IMPERIAL -> "mi"
        else -> "km"
    }

    private fun factor(activity: ActivityType, system: MeasurementSystem): BigDecimal =
        BigDecimal(when (distanceUnit(activity, system)) {
            "yd" -> "914.4"
            "m" -> "1000"
            "mi" -> "1609344"
            else -> "1000000"
        })

    fun distance(text: String, activity: ActivityType, system: MeasurementSystem, manual: Boolean): Long? {
        if (text.isBlank()) return null
        require(text.matches(Regex("(?:[0-9]+(?:\\.[0-9]{0,2})?|\\.[0-9]{1,2})"))) {
            "Enter a distance with up to two decimal places"
        }
        val amount = BigDecimal(text)
        require(!manual || amount.signum() > 0) { "Enter a positive distance or use automatic" }
        val result = amount.multiply(factor(activity, system)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        require(amount.signum() == 0 || result > 0) { "Distance is too small" }
        return result
    }

    fun distanceText(mm: Long?, activity: ActivityType, system: MeasurementSystem): String =
        mm?.let { BigDecimal.valueOf(it).divide(factor(activity, system), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString() } ?: ""
}
