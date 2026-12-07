package io.github.mstfmert.securenotes.ui

import android.Manifest
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.ui.share.nearbyPermissions
import org.junit.Test

class NearbyPermissionsTest {
    @Test
    fun `Android 8 to 11 needs location only`() {
        assertThat(nearbyPermissions(26)).containsExactly(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    @Test
    fun `Android 12 needs Bluetooth permissions and location`() {
        assertThat(nearbyPermissions(31)).containsExactly(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    }

    @Test
    fun `Android 13 and later use nearby Wi-Fi instead of location`() {
        val permissions = nearbyPermissions(33)
        assertThat(permissions).contains(Manifest.permission.NEARBY_WIFI_DEVICES)
        assertThat(permissions).doesNotContain(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
