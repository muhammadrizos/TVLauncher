package uz.tvlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenStoreTest {
    @Test fun `parse null and blank gives empty set`() {
        assertTrue(HiddenStore.parse(null).isEmpty())
        assertTrue(HiddenStore.parse("").isEmpty())
        assertTrue(HiddenStore.parse(" , ,").isEmpty())
    }
    @Test fun `parse splits trims and dedupes`() {
        assertEquals(setOf("a", "b", "c"), HiddenStore.parse("a, b ,,c,a").toSet())
    }
    @Test fun `serialize parse roundtrip keeps order`() {
        val set = LinkedHashSet(listOf("x", "y", "z"))
        assertEquals(set, HiddenStore.parse(HiddenStore.serialize(set)))
    }
    @Test fun `toggle returns new state`() {
        val set = mutableSetOf<String>()
        assertTrue(HiddenStore.toggle(set, "p1"))
        assertTrue("p1" in set)
        assertFalse(HiddenStore.toggle(set, "p1"))
        assertFalse("p1" in set)
    }
}

class FeaturedStoreTest {
    @Test fun `add dedupes and keeps order`() {
        val list = mutableListOf<String>()
        assertTrue(FeaturedStore.add(list, "a"))
        assertTrue(FeaturedStore.add(list, "b"))
        assertFalse(FeaturedStore.add(list, "a"))
        assertEquals(listOf("a", "b"), list)
    }
    @Test fun `remove reports whether removed`() {
        val list = mutableListOf("a", "b")
        assertTrue(FeaturedStore.remove(list, "a"))
        assertFalse(FeaturedStore.remove(list, "a"))
        assertEquals(listOf("b"), list)
    }
    @Test fun `move clamps at edges`() {
        val list = mutableListOf("a", "b", "c")
        assertTrue(FeaturedStore.move(list, "c", -5))
        assertEquals(listOf("c", "a", "b"), list)
        assertTrue(FeaturedStore.move(list, "c", 5))
        assertEquals(listOf("a", "b", "c"), list)
        assertFalse(FeaturedStore.move(list, "zzz", 1))
    }
    @Test fun `parse raw string`() {
        assertEquals(listOf("p1", "p2"), FeaturedStore.parse("p1,p2"))
        assertTrue(FeaturedStore.parse(null).isEmpty())
    }
}

class ProtectedAppsDebloatTest {
    @Test fun `critical packages are protected`() {
        for (p in listOf("android", "com.android.systemui", "com.android.settings", "com.android.vending", "uz.tvlauncher")) {
            assertTrue("must be protected: $p", ProtectedApps.isProtected(p))
        }
    }
    @Test fun `launcher packages are protected`() {
        assertTrue(ProtectedApps.isProtected("com.google.android.tvlauncher"))
        assertTrue(ProtectedApps.isProtected("com.google.android.apps.tv.launcherx"))
        assertTrue(ProtectedApps.isProtected("com.android.launcher3"))
    }
    @Test fun `normal bloat is not protected`() {
        assertFalse(ProtectedApps.isProtected("com.google.android.videos"))
        assertFalse(ProtectedApps.isProtected("com.amazon.appmanager"))
    }
    @Test fun `candidates exclude protected packages`() {
        val c = Debloat.candidates(
            listOf("com.google.android.videos", "com.android.systemui", "com.some.demo.game", "com.android.launcher3")
        )
        assertTrue(c.contains("com.google.android.videos"))
        assertTrue(c.contains("com.some.demo.game"))
        assertFalse(c.contains("com.android.systemui"))
        assertFalse(c.contains("com.android.launcher3"))
    }
    @Test fun `commands are reversible`() {
        assertEquals("adb shell pm uninstall -k --user 0 com.x.y", Debloat.uninstallCommand("com.x.y"))
        assertEquals("adb shell pm install-existing com.x.y", Debloat.restoreCommand("com.x.y"))
    }
}