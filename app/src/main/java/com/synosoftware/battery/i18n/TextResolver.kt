package com.synosoftware.battery.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.synosoftware.battery.data.preferences.AppLanguage
import java.util.Locale

@Composable
fun T(@StringRes resId: Int, vararg args: Any): String = stringResource(resId, *args)

fun Context.T(@StringRes resId: Int, vararg args: Any): String = getString(resId, *args)

fun Context.withLanguage(language: AppLanguage): Context {
    val locale = Locale.forLanguageTag(language.tag)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}

/**
 * Shows [content] in the language of [localized]. Compose gives a menu and a sheet the context
 * of the activity again, because each is a window of its own, so their content needs this too.
 *
 * A composable also finds the activity, and the owner of its permission requests and save
 * dialogs, through its context. The localized context leads to neither, so both are handed on.
 */
@Composable
fun Localized(localized: Context, content: @Composable () -> Unit) {
    val activity = LocalActivity.current
    val resultRegistryOwner = LocalActivityResultRegistryOwner.current
    CompositionLocalProvider(
        *listOfNotNull(
            LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration,
            LocalActivity provides activity,
            resultRegistryOwner?.let { LocalActivityResultRegistryOwner provides it },
        ).toTypedArray(),
        content = content,
    )
}

@Composable
fun UiText.asString(): String = LocalContext.current.resolveText(this)

fun Context.resolveText(text: UiText): String {
    val args = text.args.map { arg -> if (arg is UiText) resolveText(arg) else arg }
    return getString(text.resId, *args.toTypedArray())
}

/** The language the interface is shown in, which the user picks in the app. */
val Context.appLocale: Locale
    get() = resources.configuration.locales[0]
