package com.example.cube

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scalar: Float) = Vec3(x * scalar, y * scalar, z * scalar)

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else this
    }

    fun rotateAroundAxis(axis: Vec3, angleRad: Float): Vec3 {
        val u = axis.normalized()
        val c = cos(angleRad)
        val s = sin(angleRad)
        val dot = u.dot(this)
        val cross = u.cross(this)
        return Vec3(
            x * c + cross.x * s + u.x * dot * (1f - c),
            y * c + cross.y * s + u.y * dot * (1f - c),
            z * c + cross.z * s + u.z * dot * (1f - c)
        )
    }
}

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float) = Vec2(x * scalar, y * scalar)
    fun dot(other: Vec2): Float = x * other.x + y * other.y
    fun length(): Float = sqrt(x * x + y * y)
    fun normalized(): Vec2 {
        val len = length()
        return if (len > 1e-6f) Vec2(x / len, y / len) else this
    }
}

/**
 * Unit quaternion representing 3D camera/cube view rotation.
 * Stored cleanly so arbitrary 360-degree view rotation never suffers gimbal lock.
 */
data class Quat(val w: Float, val x: Float, val y: Float, val z: Float) {
    fun normalized(): Quat {
        val len = sqrt(w * w + x * x + y * y + z * z)
        return if (len > 1e-6f) Quat(w / len, x / len, y / len, z / len) else IDENTITY
    }

    operator fun times(o: Quat): Quat = Quat(
        w * o.w - x * o.x - y * o.y - z * o.z,
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w
    )

    fun rotate(v: Vec3): Vec3 {
        val qv = Vec3(x, y, z)
        val t = qv.cross(v) * 2f
        return v + (t * w) + qv.cross(t)
    }

    fun inverse(): Quat = Quat(w, -x, -y, -z)

    companion object {
        val IDENTITY = Quat(1f, 0f, 0f, 0f)

        fun fromAxisAngle(axis: Vec3, angleRad: Float): Quat {
            val u = axis.normalized()
            val half = angleRad * 0.5f
            val s = sin(half)
            return Quat(cos(half), u.x * s, u.y * s, u.z * s).normalized()
        }

        /**
         * Default isometric-friendly 3/4 speedcubing viewing angle showing Top (White),
         * Front (Green), and Right (Red) clearly.
         */
        val DEFAULT_VIEW: Quat = (
            fromAxisAngle(Vec3(1f, 0f, 0f), 0.46f) *
                fromAxisAngle(Vec3(0f, 1f, 0f), -0.62f)
            ).normalized()
    }
}

data class ProjectedPoint(val screen: Vec2, val depth: Float)

fun projectPoint(
    worldPoint: Vec3,
    viewRotation: Quat,
    centerX: Float,
    centerY: Float,
    scale: Float,
    cameraDistance: Float = 8.2f
): ProjectedPoint {
    val cam = viewRotation.rotate(worldPoint)
    val zFromCam = cameraDistance - cam.z
    val perspective = cameraDistance / zFromCam.coerceAtLeast(1.5f)
    // Screen Y points downward while 3D +Y points upward
    val sx = centerX + cam.x * scale * perspective
    val sy = centerY - cam.y * scale * perspective
    return ProjectedPoint(Vec2(sx, sy), cam.z)
}

/**
 * Point-in-convex-quad hit test in 2D screen space using signed cross products.
 */
fun isPointInQuad(p: Vec2, a: Vec2, b: Vec2, c: Vec2, d: Vec2): Boolean {
    fun cross2(o: Vec2, p1: Vec2, p2: Vec2): Float =
        (p1.x - o.x) * (p2.y - o.y) - (p1.y - o.y) * (p2.x - o.x)

    val c1 = cross2(a, b, p)
    val c2 = cross2(b, c, p)
    val c3 = cross2(c, d, p)
    val c4 = cross2(d, a, p)
    val hasPos = c1 > 0f || c2 > 0f || c3 > 0f || c4 > 0f
    val hasNeg = c1 < 0f || c2 < 0f || c3 < 0f || c4 < 0f
    return !(hasPos && hasNeg) && (abs(c1) + abs(c2) + abs(c3) + abs(c4) > 1e-4f)
}
