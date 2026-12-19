package com.example.engine

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

data class GlbVec3(val x: Float, val y: Float, val z: Float)

data class GlbMaterialInfo(
    val name: String,
    val baseColor: FloatArray, // r, g, b, a
    val metallic: Float,
    val roughness: Float,
    val emissive: Float,
    val isBlendAlpha: Boolean,
    val baseTexIndex: Int,
    val ormTexIndex: Int,
    val normalTexIndex: Int
)

data class GlbPrimitiveData(
    val materialIndex: Int,
    val packedVertices: FloatArray, // 15 floats per vertex: pos(3), nrm(3), col(4), mat(3), uv(2)
    val indices: IntArray,
    val vertexCount: Int
)

data class GlbNodeData(
    val name: String,
    val translation: GlbVec3,
    val scale: GlbVec3,
    val primitives: List<GlbPrimitiveData>
)

data class ParsedGlbModel(
    val nodes: List<GlbNodeData>,
    val materials: List<GlbMaterialInfo>,
    val images: List<ByteArray>,
    val minBounds: GlbVec3,
    val maxBounds: GlbVec3
) {
    fun findNode(name: String): GlbNodeData? = nodes.firstOrNull { it.name == name }

    fun totalTriangleCount(): Int = nodes.sumOf { n -> n.primitives.sumOf { it.indices.size / 3 } }
}

object GlbParser {
    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any>>(mapType)

    fun parse(inputStream: InputStream): ParsedGlbModel {
        val bytes = inputStream.readBytes()
        return parse(bytes)
    }

    @Suppress("UNCHECKED_CAST")
    fun parse(bytes: ByteArray): ParsedGlbModel {
        require(bytes.size >= 20) { "GLB file too small: ${bytes.size} bytes" }
        val header = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        val magic = header.getInt()
        val version = header.getInt()
        header.getInt() // totalLength
        require(magic == 0x46546C67) { "Invalid GLB magic: 0x${magic.toString(16)}" }
        require(version == 2) { "Unsupported GLB version: $version" }

        var pos = 12
        var jsonChunk: ByteArray? = null
        var binChunk: ByteArray? = null
        while (pos + 8 <= bytes.size) {
            val ch = ByteBuffer.wrap(bytes, pos, 8).order(ByteOrder.LITTLE_ENDIAN)
            val chunkLen = ch.getInt()
            val chunkType = ch.getInt()
            val start = pos + 8
            val end = (start + chunkLen).coerceAtMost(bytes.size)
            when (chunkType) {
                0x4E4F534A -> jsonChunk = bytes.copyOfRange(start, end)
                0x004E4942 -> binChunk = bytes.copyOfRange(start, end)
            }
            pos = end
        }
        val jsonBytes = requireNotNull(jsonChunk) { "Missing JSON chunk in GLB" }
        val bin = binChunk ?: ByteArray(0)
        val root = requireNotNull(mapAdapter.fromJson(String(jsonBytes, Charsets.UTF_8))) { "Invalid glTF JSON" }

        val bufferViews = (root["bufferViews"] as? List<Map<String, Any>>).orEmpty()
        val accessors = (root["accessors"] as? List<Map<String, Any>>).orEmpty()
        val textures = (root["textures"] as? List<Map<String, Any>>).orEmpty()
        val rawImages = (root["images"] as? List<Map<String, Any>>).orEmpty()
        val rawMaterials = (root["materials"] as? List<Map<String, Any>>).orEmpty()
        val rawMeshes = (root["meshes"] as? List<Map<String, Any>>).orEmpty()
        val rawNodes = (root["nodes"] as? List<Map<String, Any>>).orEmpty()

        val imageBytesList = rawImages.map { img ->
            val bvIdx = (img["bufferView"] as? Number)?.toInt() ?: -1
            if (bvIdx in bufferViews.indices) {
                val bv = bufferViews[bvIdx]
                val off = (bv["byteOffset"] as? Number)?.toInt() ?: 0
                val len = (bv["byteLength"] as? Number)?.toInt() ?: 0
                bin.copyOfRange(off, (off + len).coerceAtMost(bin.size))
            } else {
                ByteArray(0)
            }
        }

        fun texToImage(texObj: Any?): Int {
            val m = texObj as? Map<String, Any> ?: return -1
            val tIdx = (m["index"] as? Number)?.toInt() ?: return -1
            if (tIdx !in textures.indices) return -1
            return (textures[tIdx]["source"] as? Number)?.toInt() ?: -1
        }

        val materials = rawMaterials.map { m ->
            val pbr = m["pbrMetallicRoughness"] as? Map<String, Any>
            val bcList = pbr?.get("baseColorFactor") as? List<Number>
            val baseColor = if (bcList != null && bcList.size >= 3) {
                floatArrayOf(
                    bcList[0].toFloat(),
                    bcList[1].toFloat(),
                    bcList[2].toFloat(),
                    if (bcList.size >= 4) bcList[3].toFloat() else 1f
                )
            } else {
                floatArrayOf(1f, 1f, 1f, 1f)
            }
            val metallic = (pbr?.get("metallicFactor") as? Number)?.toFloat() ?: 0.25f
            val roughness = (pbr?.get("roughnessFactor") as? Number)?.toFloat() ?: 0.45f
            val emList = m["emissiveFactor"] as? List<Number>
            val emissive = if (emList != null && emList.isNotEmpty()) emList.maxOf { it.toFloat() } else 0f
            val alphaMode = m["alphaMode"] as? String
            GlbMaterialInfo(
                name = (m["name"] as? String).orEmpty(),
                baseColor = baseColor,
                metallic = metallic,
                roughness = roughness,
                emissive = emissive,
                isBlendAlpha = alphaMode == "BLEND" || baseColor[3] < 0.99f,
                baseTexIndex = texToImage(pbr?.get("baseColorTexture")),
                ormTexIndex = texToImage(pbr?.get("metallicRoughnessTexture")),
                normalTexIndex = texToImage(m["normalTexture"])
            )
        }

        val binBuf = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)

        fun readFloatVec(accIdx: Int, comps: Int): FloatArray {
            val acc = accessors[accIdx]
            val bv = bufferViews[(acc["bufferView"] as Number).toInt()]
            val off = ((bv["byteOffset"] as? Number)?.toInt() ?: 0) + ((acc["byteOffset"] as? Number)?.toInt() ?: 0)
            val count = (acc["count"] as Number).toInt()
            val ctype = (acc["componentType"] as Number).toInt()
            val compSize = when (ctype) { 5120, 5121 -> 1; 5122, 5123 -> 2; else -> 4 }
            val stride = (bv["byteStride"] as? Number)?.toInt() ?: (comps * compSize)
            val normalized = acc["normalized"] as? Boolean ?: false
            val out = FloatArray(count * comps)
            for (i in 0 until count) {
                val base = off + i * stride
                for (c in 0 until comps) {
                    val p = base + c * compSize
                    out[i * comps + c] = when (ctype) {
                        5126 -> binBuf.getFloat(p)
                        5123 -> {
                            val v = binBuf.getShort(p).toInt() and 0xFFFF
                            if (normalized) v / 65535f else v.toFloat()
                        }
                        5121 -> {
                            val v = binBuf.get(p).toInt() and 0xFF
                            if (normalized) v / 255f else v.toFloat()
                        }
                        5122 -> {
                            val v = binBuf.getShort(p).toInt()
                            if (normalized) (v / 32767f).coerceAtLeast(-1f) else v.toFloat()
                        }
                        5120 -> {
                            val v = binBuf.get(p).toInt()
                            if (normalized) (v / 127f).coerceAtLeast(-1f) else v.toFloat()
                        }
                        else -> binBuf.getFloat(p)
                    }
                }
            }
            return out
        }

        fun readIndices(accIdx: Int, fallbackVertCount: Int): IntArray {
            if (accIdx < 0) return IntArray(fallbackVertCount) { it }
            val acc = accessors[accIdx]
            val bv = bufferViews[(acc["bufferView"] as Number).toInt()]
            val off = ((bv["byteOffset"] as? Number)?.toInt() ?: 0) + ((acc["byteOffset"] as? Number)?.toInt() ?: 0)
            val count = (acc["count"] as Number).toInt()
            val ctype = (acc["componentType"] as Number).toInt()
            val out = IntArray(count)
            for (i in 0 until count) {
                out[i] = when (ctype) {
                    5121 -> binBuf.get(off + i).toInt() and 0xFF
                    5123 -> binBuf.getShort(off + i * 2).toInt() and 0xFFFF
                    5125 -> binBuf.getInt(off + i * 4)
                    else -> binBuf.getShort(off + i * 2).toInt() and 0xFFFF
                }
            }
            return out
        }

        var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

        val nodes = rawNodes.map { node ->
            val name = (node["name"] as? String).orEmpty()
            val tList = node["translation"] as? List<Number>
            val trans = if (tList != null && tList.size >= 3) {
                GlbVec3(tList[0].toFloat(), tList[1].toFloat(), tList[2].toFloat())
            } else GlbVec3(0f, 0f, 0f)
            val sList = node["scale"] as? List<Number>
            val scale = if (sList != null && sList.size >= 3) {
                GlbVec3(sList[0].toFloat(), sList[1].toFloat(), sList[2].toFloat())
            } else GlbVec3(1f, 1f, 1f)

            val meshIdx = (node["mesh"] as? Number)?.toInt()
            val primList = if (meshIdx != null && meshIdx in rawMeshes.indices) {
                val rawPrims = (rawMeshes[meshIdx]["primitives"] as? List<Map<String, Any>>).orEmpty()
                rawPrims.mapNotNull { prim ->
                    val attrs = prim["attributes"] as? Map<String, Any> ?: return@mapNotNull null
                    val posIdx = (attrs["POSITION"] as? Number)?.toInt() ?: return@mapNotNull null
                    val nrmIdx = (attrs["NORMAL"] as? Number)?.toInt() ?: -1
                    val uvIdx = (attrs["TEXCOORD_0"] as? Number)?.toInt() ?: -1
                    val indIdx = (prim["indices"] as? Number)?.toInt() ?: -1
                    val matIdx = (prim["material"] as? Number)?.toInt() ?: 0

                    val posArr = readFloatVec(posIdx, 3)
                    val vCount = posArr.size / 3
                    val nrmArr = if (nrmIdx >= 0) readFloatVec(nrmIdx, 3) else FloatArray(vCount * 3) { if (it % 3 == 1) 1f else 0f }
                    val uvArr = if (uvIdx >= 0) readFloatVec(uvIdx, 2) else FloatArray(vCount * 2)
                    val indArr = readIndices(indIdx, vCount)

                    val mat = materials.getOrNull(matIdx)
                    val r = mat?.baseColor?.get(0) ?: 1f
                    val g = mat?.baseColor?.get(1) ?: 1f
                    val b = mat?.baseColor?.get(2) ?: 1f
                    val a = mat?.baseColor?.get(3) ?: 1f
                    val met = mat?.metallic ?: 0.25f
                    val rgh = mat?.roughness ?: 0.45f
                    val em = mat?.emissive ?: 0f

                    val packed = FloatArray(vCount * 15)
                    for (v in 0 until vCount) {
                        val px = posArr[v * 3]; val py = posArr[v * 3 + 1]; val pz = posArr[v * 3 + 2]
                        val wx = px * scale.x + trans.x
                        val wy = py * scale.y + trans.y
                        val wz = pz * scale.z + trans.z
                        minX = min(minX, wx); minY = min(minY, wy); minZ = min(minZ, wz)
                        maxX = max(maxX, wx); maxY = max(maxY, wy); maxZ = max(maxZ, wz)

                        val o = v * 15
                        packed[o] = px; packed[o + 1] = py; packed[o + 2] = pz
                        packed[o + 3] = nrmArr[v * 3]; packed[o + 4] = nrmArr[v * 3 + 1]; packed[o + 5] = nrmArr[v * 3 + 2]
                        packed[o + 6] = r; packed[o + 7] = g; packed[o + 8] = b; packed[o + 9] = a
                        packed[o + 10] = met; packed[o + 11] = rgh; packed[o + 12] = em
                        packed[o + 13] = uvArr[v * 2]; packed[o + 14] = uvArr[v * 2 + 1]
                    }
                    GlbPrimitiveData(matIdx, packed, indArr, vCount)
                }
            } else emptyList()

            GlbNodeData(name = name, translation = trans, scale = scale, primitives = primList)
        }

        if (minX.isInfinite()) {
            minX = 0f; minY = 0f; minZ = 0f; maxX = 0f; maxY = 0f; maxZ = 0f
        }

        return ParsedGlbModel(
            nodes = nodes,
            materials = materials,
            images = imageBytesList,
            minBounds = GlbVec3(minX, minY, minZ),
            maxBounds = GlbVec3(maxX, maxY, maxZ)
        )
    }
}
