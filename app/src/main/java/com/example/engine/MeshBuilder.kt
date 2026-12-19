package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    val vaoId: Int,
    val vboId: Int,
    val eboId: Int,
    val indexCount: Int
) {
    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun dispose() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vboId, eboId), 0)
    }
}

data class RawMeshData(
    val vertices: FloatArray,
    val indices: IntArray
)

class MeshBuilder {
    // Stride = 15 floats per vertex: pos(3), normal(3), color(4), material(3: metallic, roughness, emissive), uv(2)
    private val vertices = ArrayList<Float>(4096)
    private val indices = ArrayList<Int>(2048)

    fun vertexCount(): Int = vertices.size / 15

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        metallic: Float = 0.1f, roughness: Float = 0.6f, emissive: Float = 0f,
        u: Float = 0f, v: Float = 0f
    ): Int {
        val idx = vertexCount()
        vertices.add(x); vertices.add(y); vertices.add(z)
        vertices.add(nx); vertices.add(ny); vertices.add(nz)
        vertices.add(r); vertices.add(g); vertices.add(b); vertices.add(a)
        vertices.add(metallic); vertices.add(roughness); vertices.add(emissive)
        vertices.add(u); vertices.add(v)
        return idx
    }

    fun addTriangle(i0: Int, i1: Int, i2: Int) {
        indices.add(i0); indices.add(i1); indices.add(i2)
    }

    fun addQuad(
        p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
        r: Float, g: Float, b: Float, a: Float = 1f,
        metallic: Float = 0.1f, roughness: Float = 0.6f, emissive: Float = 0f,
        customNormal: Vec3? = null
    ) {
        val n = customNormal ?: (p1 - p0).cross(p2 - p0).normalized()
        val i0 = addVertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, r, g, b, a, metallic, roughness, emissive)
        val i1 = addVertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, r, g, b, a, metallic, roughness, emissive)
        val i2 = addVertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, r, g, b, a, metallic, roughness, emissive)
        val i3 = addVertex(p3.x, p3.y, p3.z, n.x, n.y, n.z, r, g, b, a, metallic, roughness, emissive)
        addTriangle(i0, i1, i2)
        addTriangle(i0, i2, i3)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        metallic: Float = 0.1f, roughness: Float = 0.6f, emissive: Float = 0f
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val p000 = Vec3(cx - hx, cy - hy, cz - hz)
        val p100 = Vec3(cx + hx, cy - hy, cz - hz)
        val p110 = Vec3(cx + hx, cy + hy, cz - hz)
        val p010 = Vec3(cx - hx, cy + hy, cz - hz)
        val p001 = Vec3(cx - hx, cy - hy, cz + hz)
        val p101 = Vec3(cx + hx, cy - hy, cz + hz)
        val p111 = Vec3(cx + hx, cy + hy, cz + hz)
        val p011 = Vec3(cx - hx, cy + hy, cz + hz)
        // Front (+Z), Back (-Z), Right (+X), Left (-X), Top (+Y), Bottom (-Y)
        addQuad(p001, p101, p111, p011, r, g, b, a, metallic, roughness, emissive, Vec3(0f, 0f, 1f))
        addQuad(p100, p000, p010, p110, r, g, b, a, metallic, roughness, emissive, Vec3(0f, 0f, -1f))
        addQuad(p101, p100, p110, p111, r, g, b, a, metallic, roughness, emissive, Vec3(1f, 0f, 0f))
        addQuad(p000, p001, p011, p010, r, g, b, a, metallic, roughness, emissive, Vec3(-1f, 0f, 0f))
        addQuad(p011, p111, p110, p010, r, g, b, a, metallic, roughness, emissive, Vec3(0f, 1f, 0f))
        addQuad(p000, p100, p101, p001, r, g, b, a, metallic, roughness, emissive, Vec3(0f, -1f, 0f))
    }

    // Tapered / sloped prism for aerodynamic car hoods, cabins, and roofs
    fun addSlopedBox(
        zStart: Float, zEnd: Float,
        yBotStart: Float, yBotEnd: Float,
        yTopStart: Float, yTopEnd: Float,
        wBotStart: Float, wBotEnd: Float,
        wTopStart: Float, wTopEnd: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        metallic: Float = 0.6f, roughness: Float = 0.2f, emissive: Float = 0f
    ) {
        val bsL = Vec3(-wBotStart * 0.5f, yBotStart, zStart)
        val bsR = Vec3(wBotStart * 0.5f, yBotStart, zStart)
        val tsL = Vec3(-wTopStart * 0.5f, yTopStart, zStart)
        val tsR = Vec3(wTopStart * 0.5f, yTopStart, zStart)

        val beL = Vec3(-wBotEnd * 0.5f, yBotEnd, zEnd)
        val beR = Vec3(wBotEnd * 0.5f, yBotEnd, zEnd)
        val teL = Vec3(-wTopEnd * 0.5f, yTopEnd, zEnd)
        val teR = Vec3(wTopEnd * 0.5f, yTopEnd, zEnd)

        addQuad(bsL, bsR, tsR, tsL, r, g, b, a, metallic, roughness, emissive) // start cap (-Z / +Z depending)
        addQuad(beR, beL, teL, teR, r, g, b, a, metallic, roughness, emissive) // end cap
        addQuad(tsL, tsR, teR, teL, r, g, b, a, metallic, roughness, emissive) // top
        addQuad(bsR, bsL, beL, beR, r, g, b, a, metallic, roughness, emissive) // bottom
        addQuad(bsR, beR, teR, tsR, r, g, b, a, metallic, roughness, emissive) // right
        addQuad(beL, bsL, tsL, teL, r, g, b, a, metallic, roughness, emissive) // left
    }

    fun addCylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        r: Float, g: Float, b: Float,
        metallic: Float = 0.2f, roughness: Float = 0.7f
    ) {
        val hx = width * 0.5f
        val leftCenter = addVertex(cx - hx, cy, cz, -1f, 0f, 0f, r, g, b, 1f, metallic, roughness, 0f)
        val rightCenter = addVertex(cx + hx, cy, cz, 1f, 0f, 0f, r, g, b, 1f, metallic, roughness, 0f)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val ny0 = cos(a0); val nz0 = sin(a0)
            val ny1 = cos(a1); val nz1 = sin(a1)
            val y0 = cy + ny0 * radius; val z0 = cz + nz0 * radius
            val y1 = cy + ny1 * radius; val z1 = cz + nz1 * radius

            val l0 = addVertex(cx - hx, y0, z0, 0f, ny0, nz0, r, g, b, 1f, metallic, roughness, 0f)
            val l1 = addVertex(cx - hx, y1, z1, 0f, ny1, nz1, r, g, b, 1f, metallic, roughness, 0f)
            val r0 = addVertex(cx + hx, y0, z0, 0f, ny0, nz0, r, g, b, 1f, metallic, roughness, 0f)
            val r1 = addVertex(cx + hx, y1, z1, 0f, ny1, nz1, r, g, b, 1f, metallic, roughness, 0f)

            addTriangle(l0, r0, r1)
            addTriangle(l0, r1, l1)

            val cl0 = addVertex(cx - hx, y0, z0, -1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, metallic, roughness, 0f)
            val cl1 = addVertex(cx - hx, y1, z1, -1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, metallic, roughness, 0f)
            addTriangle(leftCenter, cl1, cl0)

            val cr0 = addVertex(cx + hx, y0, z0, 1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, metallic, roughness, 0f)
            val cr1 = addVertex(cx + hx, y1, z1, 1f, 0f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 1f, metallic, roughness, 0f)
            addTriangle(rightCenter, cr0, cr1)
        }
    }

    fun addCylinderY(
        cx: Float, cy: Float, cz: Float,
        radiusBot: Float, radiusTop: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float,
        metallic: Float = 0.05f, roughness: Float = 0.75f, emissive: Float = 0f
    ) {
        val topCenter = addVertex(cx, cy + height, cz, 0f, 1f, 0f, r, g, b, 1f, metallic, roughness, emissive)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val nx0 = cos(a0); val nz0 = sin(a0)
            val nx1 = cos(a1); val nz1 = sin(a1)
            val b0 = addVertex(cx + nx0 * radiusBot, cy, cz + nz0 * radiusBot, nx0, 0.3f, nz0, r, g, b, 1f, metallic, roughness, emissive)
            val b1 = addVertex(cx + nx1 * radiusBot, cy, cz + nz1 * radiusBot, nx1, 0.3f, nz1, r, g, b, 1f, metallic, roughness, emissive)
            val t0 = addVertex(cx + nx0 * radiusTop, cy + height, cz + nz0 * radiusTop, nx0, 0.3f, nz0, r, g, b, 1f, metallic, roughness, emissive)
            val t1 = addVertex(cx + nx1 * radiusTop, cy + height, cz + nz1 * radiusTop, nx1, 0.3f, nz1, r, g, b, 1f, metallic, roughness, emissive)
            addTriangle(b0, b1, t1)
            addTriangle(b0, t1, t0)
            if (radiusTop > 0.01f) {
                addTriangle(topCenter, t0, t1)
            }
        }
    }

    fun buildRawData(): RawMeshData {
        return RawMeshData(vertices.toFloatArray(), indices.toIntArray())
    }

    fun buildGlMesh(): GlMesh {
        val raw = buildRawData()
        return uploadPackedMesh(raw.vertices, raw.indices)
    }

    companion object {
        fun uploadPackedMesh(vArr: FloatArray, iArr: IntArray): GlMesh {
            val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vArr.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    put(vArr)
                    position(0)
                }
            val iBuf: IntBuffer = ByteBuffer.allocateDirect(iArr.size * 4)
                .order(ByteOrder.nativeOrder()).asIntBuffer().apply {
                    put(iArr)
                    position(0)
                }

            val vaos = IntArray(1)
            val bufs = IntArray(2)
            GLES30.glGenVertexArrays(1, vaos, 0)
            GLES30.glGenBuffers(2, bufs, 0)
            val vao = vaos[0]; val vbo = bufs[0]; val ebo = bufs[1]

            GLES30.glBindVertexArray(vao)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vArr.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iArr.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

            val stride = 15 * 4
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 6 * 4)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 10 * 4)
            GLES30.glEnableVertexAttribArray(4)
            GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, stride, 13 * 4)

            GLES30.glBindVertexArray(0)
            return GlMesh(vao, vbo, ebo, iArr.size)
        }
    }
}
