package com.synosoftware.battery.i18n

import androidx.annotation.StringRes

/** A string resource with its arguments, resolved when it is shown. An argument is text, a number or another [UiText]. */
data class UiText(
    @StringRes val resId: Int,
    val args: List<Any> = emptyList(),
)

fun TR(
    @StringRes resId: Int,
    vararg args: Any?,
): UiText {
    return UiText(
        resId = resId,
        args = args.map { value ->
            when (value) {
                // A number stays one, so the text can group its digits as the language does.
                is UiText, is Number -> value
                else -> value?.toString().orEmpty()
            }
        },
    )
}
