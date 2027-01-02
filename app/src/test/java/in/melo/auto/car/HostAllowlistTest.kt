package `in`.melo.auto.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The car screens must accept the real Android Auto host (gearhead), not only GlassDrive. */
class HostAllowlistTest {
    @Test
    fun acceptsTheRealAndroidAutoHost() {
        // Google rotated gearhead's signing certificate; the library sample list only has the old one.
        assertEquals(
            listOf("1ca8dcc0bed3cbd872d2cb791200c0292ca9975768a82d676b8b424fb65b5295"),
            EXTRA_HOSTS["com.google.android.projection.gearhead"],
        )
    }

    @Test
    fun keepsGlassDrive() {
        assertEquals(
            listOf("7009194eec3fc88c8a15203cb23ab55d5db46042be99b50927f024b125964e6d"),
            EXTRA_HOSTS["app.glassdrive"],
        )
    }

    @Test
    fun digestsAreLowercaseHex() {
        // HostValidator compares SHA-256 digests as lowercase hex without colons.
        EXTRA_HOSTS.values.flatten().forEach { digest ->
            assertTrue(digest, digest.matches(Regex("[0-9a-f]{64}")))
        }
    }
}