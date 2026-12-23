package com.poseit.app.review

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.poseit.app.PoseitApp
import com.poseit.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** "Nothing leaves your phone": what the merged manifest asks for, libraries included, and what Android may back up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrivacyTest {

    private val app: PoseitApp get() = ApplicationProvider.getApplicationContext()

    @Test
    fun theAppCantGoOnline() {
        val parts = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
        val info = app.packageManager.getPackageInfo(app.packageName, parts)
        val asked = info.requestedPermissions.orEmpty().toSet()
        assertTrue("this is the app's own manifest", "android.permission.CAMERA" in asked)
        assertEquals(emptySet<String>(), asked intersect setOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE"))

        val running = (info.services.orEmpty().toList() + info.receivers.orEmpty() + info.providers.orEmpty()).map { it.name }
        assertEquals(emptyList<String>(), running.filter { "datatransport" in it })
    }

    @Test
    fun photosBehindOwnPosesStayOutOfTheCloud() {
        val android12 = rules(R.xml.data_extraction_rules)
        assertEquals(setOf("custom_poses.json", "datastore/"), android12.filter { it.section == "cloud-backup" }.paths())
        assertEquals(setOf("custom_poses.json", "datastore/", "refs/"), android12.filter { it.section == "device-transfer" }.paths())

        val before = rules(R.xml.backup_rules)
        assertEquals(setOf("custom_poses.json", "datastore/", "refs/"), before.paths())
        assertEquals("deviceToDeviceTransfer", before.single { it.path == "refs/" }.onlyFor)
    }

    @Test
    @Config(sdk = [26])
    fun android8CantTellACopyFromTheCloud_soPhotosStayOutOfBoth() {
        assertEquals(setOf("custom_poses.json", "datastore/"), rules(R.xml.backup_rules).paths())
    }

    private data class Rule(val section: String, val path: String, val onlyFor: String?)

    private fun List<Rule>.paths() = map { it.path }.toSet()

    private fun rules(resource: Int): List<Rule> {
        val xml = app.resources.getXml(resource)
        val found = mutableListOf<Rule>()
        var section = ""
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG) continue
            if (xml.name == "include") {
                assertEquals("file", xml.getAttributeValue(null, "domain"))
                found += Rule(section, xml.getAttributeValue(null, "path"), xml.getAttributeValue(null, "requireFlags"))
            } else {
                section = xml.name
            }
        }
        return found
    }
}
