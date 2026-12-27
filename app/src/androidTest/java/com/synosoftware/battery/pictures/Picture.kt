package com.synosoftware.battery.pictures

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/** Saves the whole display, system bars included, in the folder that `.github/pictures.sh` collects. */
internal fun takePicture(name: String) {
    runShell("screencap -p /data/local/tmp/pictures/$name.png")
}

internal fun runShell(command: String) {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    // The output ends when the command does.
    ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
}
