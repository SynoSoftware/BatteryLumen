package com.synosoftware.battery.data

/** Reads an enum saved by its name. A missing or unknown name gives [default]. */
internal inline fun <reified E : Enum<E>> String?.toEnumOr(default: E): E {
    return enumValues<E>().firstOrNull { it.name == this } ?: default
}
