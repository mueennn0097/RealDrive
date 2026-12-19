package com.example.engine

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scalar: Float) = Vec3(x * scalar, y * scalar, z * scalar)
    operator fun div(scalar: Float) = if (scalar != 0f) Vec3(x / scalar, y / scalar, z / scalar) else Vec3()

    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun lengthSq(): Float = x * x + y * y + z * z
    fun xzLength(): Float = sqrt(x * x + z * z)

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)

        fun lerp(a: Vec3, b: Vec3, t: Float): Vec3 {
            val c = t.coerceIn(0f, 1f)
            return Vec3(
                a.x + (b.x - a.x) * c,
                a.y + (b.y - a.y) * c,
                a.z + (b.z - a.z) * c
            )
        }
    }
}

object MathUtils {
    const val RAD_TO_DEG = (180.0 / PI).toFloat()
    const val DEG_TO_RAD = (PI / 180.0).toFloat()

    fun clamp(v: Float, min: Float, max: Float): Float = v.coerceIn(min, max)
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    fun lerpAngleRad(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
        if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
        return a + diff * t.coerceIn(0f, 1f)
    }

    fun normalizeAngleRad(angle: Float): Float {
        var a = angle % (2f * PI.toFloat())
        if (a > PI.toFloat()) a -= 2f * PI.toFloat()
        if (a < -PI.toFloat()) a += 2f * PI.toFloat()
        return a
    }

    fun angleDiffRad(target: Float, current: Float): Float = normalizeAngleRad(target - current)

    fun distXZ(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun headingFromVector(dx: Float, dz: Float): Float = atan2(dx, dz)

    fun forwardVector(yawRad: Float): Vec3 = Vec3(sin(yawRad), 0f, cos(yawRad))
    fun rightVector(yawRad: Float): Vec3 = Vec3(cos(yawRad), 0f, -sin(yawRad))

    fun setTransform(
        out: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        yawDeg: Float = 0f,
        pitchDeg: Float = 0f,
        rollDeg: Float = 0f,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f
    ) {
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, tx, ty, tz)
        if (yawDeg != 0f) Matrix.rotateM(out, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(out, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(out, 0, rollDeg, 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(out, 0, sx, sy, sz)
    }

    fun distanceToSegmentXZ(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Pair<Float, Float> {
        val vx = bx - ax
        val vz = bz - az
        val lenSq = vx * vx + vz * vz
        if (lenSq < 1e-5f) return distXZ(px, pz, ax, az) to 0f
        val t = (((px - ax) * vx + (pz - az) * vz) / lenSq).coerceIn(0f, 1f)
        val cx = ax + vx * t
        val cz = az + vz * t
        return distXZ(px, pz, cx, cz) to t
    }
}
