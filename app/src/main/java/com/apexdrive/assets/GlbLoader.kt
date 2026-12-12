package com.apexdrive.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30.*
import android.opengl.GLUtils
import com.apexdrive.render.Mat4
import com.apexdrive.render.Mesh
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One triangle primitive from a GLB file, with its world transform baked in node space. */
class GlbPrimitive(
    val mesh: Mesh,
    val albedo: FloatArray,
    val albedoTex: Int,
    val world: FloatArray,
    val nodeName: String?
)

class GlbModel(val primitives: List<GlbPrimitive>)

/**
 * GLB 2.0 loader.
 * Reads POSITION, NORMAL, TEXCOORD_0 and indices; walks the node hierarchy (matrix or TRS);
 * takes base colour from pbrMetallicRoughness or KHR_materials_pbrSpecularGlossiness diffuse;
 * uploads embedded PNG/JPEG textures. Missing NORMAL defaults to up, missing UV to 0.
 * Sparse accessors and external image URIs are not supported.
 * Must run on the GL thread (creates Mesh and textures). Returns null if the asset is absent.
 */
object GlbLoader {
    private const val MAGIC = 0x46546C67
    private const val CHUNK_JSON = 0x4E4F534A
    private const val CHUNK_BIN = 0x004E4942

    fun load(context: Context, path: String): GlbModel? {
        val bytes = try {
            context.assets.open(path).use { it.readBytes() }
        } catch (e: java.io.IOException) {
            return null
        }
        return Parser(bytes).parse()
    }

    private class Parser(private val data: ByteArray) {
        private val header = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        private lateinit var json: JSONObject
        private var bin = ByteArray(0)
        private var binBuf: ByteBuffer = ByteBuffer.allocate(0)
        private val textureCache = HashMap<Int, Int>()
        private val meshCache = HashMap<String, Mesh>()

        fun parse(): GlbModel {
            require(data.size >= 12 && header.getInt(0) == MAGIC) { "Not a GLB file" }
            require(header.getInt(4) == 2) { "Only glTF 2.0 is supported" }
            var off = 12
            while (off + 8 <= data.size) {
                val len = header.getInt(off)
                val type = header.getInt(off + 4)
                val body = data.copyOfRange(off + 8, off + 8 + len)
                when (type) {
                    CHUNK_JSON -> json = JSONObject(String(body, Charsets.UTF_8))
                    CHUNK_BIN -> {
                        bin = body
                        binBuf = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
                    }
                }
                off += 8 + len
            }
            require(::json.isInitialized) { "GLB has no JSON chunk" }

            val nodes = json.optJSONArray("nodes") ?: JSONArray()
            val scenes = json.optJSONArray("scenes")
            val roots = if (scenes != null && scenes.length() > 0) {
                scenes.getJSONObject(json.optInt("scene", 0)).optJSONArray("nodes") ?: JSONArray()
            } else {
                JSONArray().also { a -> for (i in 0 until nodes.length()) a.put(i) }
            }
            val out = ArrayList<GlbPrimitive>()
            traverse(roots, Mat4.identity(), out)
            return GlbModel(out)
        }

        private fun traverse(nodeIdx: JSONArray, parentWorld: FloatArray, out: MutableList<GlbPrimitive>) {
            val nodes = json.getJSONArray("nodes")
            for (k in 0 until nodeIdx.length()) {
                val nodeI = nodeIdx.getInt(k)
                val node = nodes.getJSONObject(nodeI)
                val world = Mat4.multiply(parentWorld, localMatrix(node))
                val name = node.optString("name", "").ifEmpty { null }
                if (node.has("mesh")) {
                    val meshIdx = node.getInt("mesh")
                    val primList = json.getJSONArray("meshes").getJSONObject(meshIdx).getJSONArray("primitives")
                    for (p in 0 until primList.length()) {
                        val prim = primList.getJSONObject(p)
                        if (prim.optInt("mode", 4) != 4) continue   // triangles only
                        val gpuMesh = meshFor(meshIdx, p, prim)
                        val (albedo, tex) = material(prim.optInt("material", -1))
                        out.add(GlbPrimitive(gpuMesh, albedo, tex, world, name))
                    }
                }
                node.optJSONArray("children")?.let { traverse(it, world, out) }
            }
        }

        private fun localMatrix(node: JSONObject): FloatArray {
            node.optJSONArray("matrix")?.let { arr ->
                return FloatArray(16) { arr.getDouble(it).toFloat() }
            }
            val t = node.optJSONArray("translation")
            val r = node.optJSONArray("rotation")
            val s = node.optJSONArray("scale")
            val tx = arr(t, 0, 0f); val ty = arr(t, 1, 0f); val tz = arr(t, 2, 0f)
            val qx = arr(r, 0, 0f); val qy = arr(r, 1, 0f); val qz = arr(r, 2, 0f); val qw = arr(r, 3, 1f)
            val sx = arr(s, 0, 1f); val sy = arr(s, 1, 1f); val sz = arr(s, 2, 1f)
            val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
            val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
            val wx = qw * qx; val wy = qw * qy; val wz = qw * qz
            // T * R * S: scale folded into the rotation columns.
            val m = FloatArray(16)
            m[0] = (1f - 2f * (yy + zz)) * sx; m[1] = 2f * (xy + wz) * sx; m[2] = 2f * (xz - wy) * sx
            m[4] = 2f * (xy - wz) * sy; m[5] = (1f - 2f * (xx + zz)) * sy; m[6] = 2f * (yz + wx) * sy
            m[8] = 2f * (xz + wy) * sz; m[9] = 2f * (yz - wx) * sz; m[10] = (1f - 2f * (xx + yy)) * sz
            m[12] = tx; m[13] = ty; m[14] = tz; m[15] = 1f
            return m
        }

        private fun arr(a: JSONArray?, i: Int, def: Float): Float =
            if (a != null && i < a.length()) a.getDouble(i).toFloat() else def

        private fun material(idx: Int): Pair<FloatArray, Int> {
            if (idx < 0) return Pair(floatArrayOf(0.8f, 0.8f, 0.8f), 0)
            val mat = json.getJSONArray("materials").getJSONObject(idx)
            val spec = mat.optJSONObject("extensions")?.optJSONObject("KHR_materials_pbrSpecularGlossiness")
            val mr = mat.optJSONObject("pbrMetallicRoughness")
            val factor = spec?.optJSONArray("diffuseFactor") ?: mr?.optJSONArray("baseColorFactor")
            val texRef = spec?.optJSONObject("diffuseTexture") ?: mr?.optJSONObject("baseColorTexture")
            val albedo = FloatArray(3) { i -> (factor?.optDouble(i, 1.0) ?: 1.0).toFloat() }
            val tex = texRef?.let { textureId(it.getInt("index")) } ?: 0
            return Pair(albedo, tex)
        }

        private fun textureId(texIdx: Int): Int {
            textureCache[texIdx]?.let { return it }
            val tex = json.getJSONArray("textures").getJSONObject(texIdx)
            val img = json.getJSONArray("images").getJSONObject(tex.getInt("source"))
            if (!img.has("bufferView")) return 0
            val bytes = bufferViewBytes(img.getInt("bufferView"))
            val bmp: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return 0
            val id = uploadTexture(bmp)
            textureCache[texIdx] = id
            return id
        }

        private fun uploadTexture(bmp: Bitmap): Int {
            val t = IntArray(1)
            glGenTextures(1, t, 0)
            glBindTexture(GL_TEXTURE_2D, t[0])
            GLUtils.texImage2D(GL_TEXTURE_2D, 0, bmp, 0)
            glGenerateMipmap(GL_TEXTURE_2D)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT)
            bmp.recycle()
            return t[0]
        }

        private fun bufferViewBytes(bvIdx: Int): ByteArray {
            val bv = json.getJSONArray("bufferViews").getJSONObject(bvIdx)
            val off = bv.optInt("byteOffset", 0)
            val len = bv.getInt("byteLength")
            return bin.copyOfRange(off, off + len)
        }

        private fun meshFor(meshIdx: Int, primIdx: Int, prim: JSONObject): Mesh {
            val key = "$meshIdx:$primIdx"
            meshCache[key]?.let { return it }
            val attrs = prim.getJSONObject("attributes")
            val pos = readFloats(attrs.getInt("POSITION"))
            val n = pos.size / 3
            val nrm = if (attrs.has("NORMAL")) readFloats(attrs.getInt("NORMAL")) else null
            val uv = if (attrs.has("TEXCOORD_0")) readFloats(attrs.getInt("TEXCOORD_0")) else null
            val indices = if (prim.has("indices")) readIndices(prim.getInt("indices")) else IntArray(n) { it }

            val v = FloatArray(n * 8)
            for (i in 0 until n) {
                v[i * 8] = pos[i * 3]
                v[i * 8 + 1] = pos[i * 3 + 1]
                v[i * 8 + 2] = pos[i * 3 + 2]
                if (nrm != null) {
                    v[i * 8 + 3] = nrm[i * 3]; v[i * 8 + 4] = nrm[i * 3 + 1]; v[i * 8 + 5] = nrm[i * 3 + 2]
                } else {
                    v[i * 8 + 4] = 1f
                }
                if (uv != null) {
                    v[i * 8 + 6] = uv[i * 2]; v[i * 8 + 7] = uv[i * 2 + 1]
                }
            }
            val mesh = Mesh(v, indices)
            meshCache[key] = mesh
            return mesh
        }

        private class Acc(val count: Int, val comps: Int, val ctype: Int, val normalized: Boolean, val view: Int, val offset: Int)

        private fun acc(idx: Int): Acc {
            val a = json.getJSONArray("accessors").getJSONObject(idx)
            val comps = when (a.getString("type")) {
                "SCALAR" -> 1
                "VEC2" -> 2
                "VEC3" -> 3
                "VEC4" -> 4
                "MAT4" -> 16
                else -> 1
            }
            return Acc(
                a.getInt("count"), comps, a.getInt("componentType"),
                a.optBoolean("normalized", false), a.optInt("bufferView", -1), a.optInt("byteOffset", 0)
            )
        }

        private fun csize(ctype: Int): Int = when (ctype) {
            5120, 5121 -> 1
            5122, 5123 -> 2
            else -> 4
        }

        private fun readFloats(idx: Int): FloatArray {
            val a = acc(idx)
            val out = FloatArray(a.count * a.comps)
            if (a.view < 0) return out
            val bv = json.getJSONArray("bufferViews").getJSONObject(a.view)
            val base = bv.optInt("byteOffset", 0) + a.offset
            val cs = csize(a.ctype)
            val stride = bv.optInt("byteStride", a.comps * cs)
            for (i in 0 until a.count) for (c in 0 until a.comps) {
                out[i * a.comps + c] = readComponent(base + i * stride + c * cs, a.ctype, a.normalized)
            }
            return out
        }

        private fun readComponent(p: Int, ctype: Int, normalized: Boolean): Float = when (ctype) {
            5126 -> binBuf.getFloat(p)
            5120 -> binBuf.get(p).toFloat().let { if (normalized) maxOf(it / 127f, -1f) else it }
            5121 -> (binBuf.get(p).toInt() and 0xFF).toFloat().let { if (normalized) it / 255f else it }
            5122 -> binBuf.getShort(p).toFloat().let { if (normalized) maxOf(it / 32767f, -1f) else it }
            5123 -> (binBuf.getShort(p).toInt() and 0xFFFF).toFloat().let { if (normalized) it / 65535f else it }
            5125 -> (binBuf.getInt(p).toLong() and 0xFFFFFFFFL).toFloat()
            else -> 0f
        }

        private fun readIndices(idx: Int): IntArray {
            val a = acc(idx)
            val out = IntArray(a.count)
            if (a.view < 0) return out
            val bv = json.getJSONArray("bufferViews").getJSONObject(a.view)
            val base = bv.optInt("byteOffset", 0) + a.offset
            val cs = csize(a.ctype)
            for (i in 0 until a.count) {
                val p = base + i * cs
                out[i] = when (a.ctype) {
                    5121 -> binBuf.get(p).toInt() and 0xFF
                    5123 -> binBuf.getShort(p).toInt() and 0xFFFF
                    else -> binBuf.getInt(p)
                }
            }
            return out
        }
    }
}
