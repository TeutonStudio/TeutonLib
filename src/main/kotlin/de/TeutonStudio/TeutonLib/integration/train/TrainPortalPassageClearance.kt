package de.TeutonStudio.TeutonLib.integration.train

import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/** Release an abandoned approach only after the entire oriented plot is on its source side. */
object TrainPortalPassageClearance {
    fun sourceSide(center: Vec3, halfX: Vec3, halfY: Vec3, halfZ: Vec3, origin: Vec3, normal: Vec3): Boolean {
        if (listOf(center, halfX, halfY, halfZ, origin, normal).any { !it.x.isFinite() || !it.y.isFinite() || !it.z.isFinite() } ||
            normal.lengthSqr() < 1e-12) return false
        val radius = abs(normal.dot(halfX)) + abs(normal.dot(halfY)) + abs(normal.dot(halfZ))
        return normal.dot(center.subtract(origin)) - radius > 0.02
    }
}
