package io.github.mstfmert.securenotes.ui.share

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build

/**
 * Runtime permissions Nearby Connections needs on the current API level.
 * The newer permission constants are only returned when [sdkInt] is high enough.
 */
@SuppressLint("InlinedApi")
fun nearbyPermissions(sdkInt: Int = Build.VERSION.SDK_INT): List<String> = buildList {
    if (sdkInt >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        // Before Android 13, Wi-Fi and BLE scanning are gated behind location.
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
