package com.skystone1000.offstream

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val REPOSITORY = "https://github.com/skystone1000/Android-Offstream/blob/main/"

class PrivacyPolicyTest {
    /** The address is the file's page on GitHub, so the file can't be moved or renamed. Tests run in `Offstream/app`. */
    private val policy = File("../..", PRIVACY_POLICY_URL.removePrefix(REPOSITORY))

    @Test fun theLink_leadsToThePolicy() {
        assertTrue(PRIVACY_POLICY_URL, PRIVACY_POLICY_URL.startsWith(REPOSITORY))
        assertEquals("# Privacy policy of Offstream", policy.readLines().first())
    }

    @Test fun thePolicy_hasNoPlaceholders() =
        assertEquals(emptyList<String>(), Regex("\\[[A-Z ]+]").findAll(policy.readText()).map { it.value }.toList())

    @Test fun withoutABrowser_aMessageSaysSo() {
        val phone = object : ContextWrapper(null) {
            override fun startActivity(intent: Intent) = throw ActivityNotFoundException()
        }
        val messages = mutableListOf<String>()
        phone.openPage(PRIVACY_POLICY_URL, messages::add)
        assertEquals(listOf("No app can open this page"), messages)
    }
}
