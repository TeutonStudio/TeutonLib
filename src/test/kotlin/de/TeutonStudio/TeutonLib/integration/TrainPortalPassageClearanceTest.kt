package de.TeutonStudio.TeutonLib.integration

import de.TeutonStudio.TeutonLib.integration.train.TrainPortalPassageClearance
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrainPortalPassageClearanceTest {
    private val x = Vec3(1.0, 0.0, 0.0)
    private val y = Vec3(0.0, 1.0, 0.0)
    private val z = Vec3(0.0, 0.0, 1.0)

    @Test fun `cleared nine-block wagon releases a stale return approach before the next close portal`() {
        val origin = Vec3(326.0, 125.0, 0.5)
        assertTrue(TrainPortalPassageClearance.sourceSide(origin.add(6.5, 0.0, 0.0),
            x.scale(4.5), y, z, origin, x))
        assertFalse(TrainPortalPassageClearance.sourceSide(origin.add(2.0, 0.0, 0.0),
            x.scale(4.5), y, z, origin, x), "overhanging wagon must keep the approach")
        assertFalse(TrainPortalPassageClearance.sourceSide(origin.add(-8.0, 0.0, 0.0),
            x.scale(4.5), y, z, origin, x), "being beyond a portal is not an abandoned source-side approach")
    }

    @Test fun `contact skin and rotated extent keep active crossings protected`() {
        fun clear(distance: Double) = TrainPortalPassageClearance.sourceSide(z.scale(distance), z.scale(4.5), y, x, Vec3.ZERO, z)
        assertFalse(clear(4.5))
        assertFalse(clear(4.519))
        assertTrue(clear(4.521))
        assertFalse(TrainPortalPassageClearance.sourceSide(Vec3(Double.NaN, 0.0, 0.0), x, y, z, Vec3.ZERO, x))
        assertFalse(TrainPortalPassageClearance.sourceSide(x.scale(20.0), x, y, z, Vec3.ZERO, Vec3.ZERO))
    }
}
