package com.tomcat927.thanox.pro.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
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

    @Test(timeout = 1_000L)
    fun ifDialectParserTerminatesOnQuotedText() {
        val raw = """
            [{"name":"数据和wifi",
              "condition":"if( wifiStateChanged == true && wifiState.ssid == null && data.isDataEnabled() == false) { ui.showShortToast(\"打开数据流量\") + data.setDataEnabled(true) } else if ( wifiStateChanged == true && wifiState.enabled == true && wifiState.ssid != null && data.isDataEnabled()== true) { ui.showShortToast(\"关闭数据流量\") + data.setDataEnabled(false) }",
              "actions":[""]}]
        """.trimIndent()
        assertTrue(SceneJson.parse(raw).first().branches.isEmpty())
    }

    @Test(timeout = 1_000L)
    fun autoGameModeIfDialectIsParsed() {
        val raw = """
            [{"name":"auto gamemode",
              "condition":"if(frontPkgChanged == true && globalVarOf\$games.contains(to)){audio.setRingerMode(int RINGER_MODE = 0);} else if(frontPkgChanged == true && globalVarOf\$games.contains(from)){audio.setRingerMode(int RINGER_MODE = 2);}",
              "actions":[""]}]
        """.trimIndent()
        val branches = SceneJson.parse(raw).first().branches
        assertEquals(2, branches.size)
        assertEquals("audio.setRingerMode(int RINGER_MODE = 0)", branches[0].actions.first())
        assertEquals("audio.setRingerMode(int RINGER_MODE = 2)", branches[1].actions.first())
    }
}
