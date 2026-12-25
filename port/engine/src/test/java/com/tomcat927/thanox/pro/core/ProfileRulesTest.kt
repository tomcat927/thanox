package com.tomcat927.thanox.pro.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRulesTest {
    @Test
    fun officialPackageNameIsNotTreatedAsThanosApi() {
        val raw = """
            [{"name":"Thanox保活","condition":"pkgKilled == true && (pkgName == "github.tornaco.android.thanos" || pkgName == "github.tornaco.android.thanos.pro")",
              "actions":["activity.launchProcessForPackage("github.tornaco.android.thanos")"]}]
        """.trimIndent()
        assertFalse(ProfileRules.hasUnsupportedApi(raw))
    }

    @Test
    fun thanosAndHighRiskApisAreRejected() {
        assertTrue(ProfileRules.hasUnsupportedApi("thanos.profileManager.publishStringFact(1, \"btClose\", n)"))
        assertTrue(ProfileRules.hasUnsupportedApi("su.exe(\"echo 1 > /sys/devices/system/cpu/cpu0/online\")"))
        assertTrue(ProfileRules.hasUnsupportedApi("sh.exe(\"settings put secure location_mode 3\")"))
    }
}
