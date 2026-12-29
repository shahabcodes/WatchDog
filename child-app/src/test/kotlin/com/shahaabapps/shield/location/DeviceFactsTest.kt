package com.shahaabapps.shield.location

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceFactsTest {

    private fun boot(setting: Int, permission: Boolean = true, declared: Boolean? = true) =
        DeviceFacts.bootStart(setting, permission) { declared }

    @Test
    fun `left as shipped, the answer is what the manifest says`() {
        assertEquals(true, boot(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, declared = true))
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, declared = false))
    }

    @Test
    fun `left as shipped and unreadable is unknown, not off`() {
        assertNull(boot(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, declared = null))
    }

    @Test
    fun `switched on is on, whatever the manifest says`() {
        assertEquals(true, boot(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, declared = false))
    }

    @Test
    fun `switched off in any way is off`() {
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_DISABLED))
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER))
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED))
    }

    @Test
    fun `without the permission to hear the restart it is off`() {
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, permission = false))
        assertEquals(false, boot(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, permission = false))
    }

    @Test
    fun `a state this build does not know is unknown`() {
        assertNull(boot(UNKNOWN_STATE))
    }

    private companion object {
        const val UNKNOWN_STATE = 99
    }
}
