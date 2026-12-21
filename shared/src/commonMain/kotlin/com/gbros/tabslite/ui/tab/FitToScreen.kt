package com.gbros.tabslite.ui.tab

/** How close to the largest fitting size [largestFittingFontSize] gets, in sp */
private const val FIT_PRECISION_SP = 0.25f

/**
 * The largest text size from [min] to [max] at which [fits] holds, given that text which fits still fits
 * when smaller; [min] when nothing fits
 */
fun largestFittingFontSize(min: Float, max: Float, fits: (fontSizeSp: Float) -> Boolean): Float {
    if (max <= min) return min
    if (fits(max)) return max
    var fitting = min
    var tooBig = max
    while (tooBig - fitting > FIT_PRECISION_SP) {
        val middle = (fitting + tooBig) / 2
        if (fits(middle)) fitting = middle else tooBig = middle
    }
    return fitting
}
