package com.sairansorosie.form.domain.session

internal fun elevationMillimeters(amount: Int, feet: Boolean): Long {
    require(amount in 0..99999)
    return if (feet) (amount * 3048L + 5) / 10 else amount * 1000L
}


enum class ElevationUnit(val label: String, val mmPerUnit: Double) {
    FEET("ft", 304.8), METERS("m", 1000.0)
}

internal data class ElevationSelection(val millimeters: Long?, val unit: ElevationUnit?)
