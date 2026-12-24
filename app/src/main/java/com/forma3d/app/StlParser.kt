package com.forma3d.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class MeshData(val vertices: FloatArray, val triangleCount: Int)

object StlParser {
    fun parse(bytes: ByteArray): MeshData {
        require(bytes.size >= 15) { "Файл слишком маленький" }
        if (bytes.size >= 84) {
            val count = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (count >= 0 && 84L + count.toLong() * 50L == bytes.size.toLong()) return binary(bytes, count)
        }
        return ascii(bytes)
    }

    private fun binary(bytes: ByteArray, count: Int): MeshData {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply { position(84) }
        val out = FloatArray(count * 18 * 3)
        var p = 0
        repeat(count) {
            b.position(b.position() + 12)
            val a = floatArrayOf(b.float, b.float, b.float)
            val c = floatArrayOf(b.float, b.float, b.float)
            val d = floatArrayOf(b.float, b.float, b.float)
            b.short
            p = triangle(out, p, a, c, d)
        }
        return MeshData(out.copyOf(p), count)
    }

    private fun ascii(bytes: ByteArray): MeshData {
        val regex = Regex("vertex\\s+([-+0-9.eE]+)\\s+([-+0-9.eE]+)\\s+([-+0-9.eE]+)", RegexOption.IGNORE_CASE)
        val pts = regex.findAll(bytes.toString(Charsets.US_ASCII)).map {
            floatArrayOf(it.groupValues[1].toFloat(), it.groupValues[2].toFloat(), it.groupValues[3].toFloat())
        }.toList()
        require(pts.isNotEmpty() && pts.size % 3 == 0) { "Не удалось распознать STL" }
        val out = FloatArray(pts.size * 6)
        var p = 0
        for (i in pts.indices step 3) p = triangle(out, p, pts[i], pts[i+1], pts[i+2])
        return MeshData(out.copyOf(p), pts.size / 3)
    }

    private fun triangle(out: FloatArray, start: Int, a: FloatArray, b: FloatArray, c: FloatArray): Int {
        val ux=b[0]-a[0]; val uy=b[1]-a[1]; val uz=b[2]-a[2]
        val vx=c[0]-a[0]; val vy=c[1]-a[1]; val vz=c[2]-a[2]
        var nx=uy*vz-uz*vy; var ny=uz*vx-ux*vz; var nz=ux*vy-uy*vx
        val len=sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(1e-12f)
        nx/=len; ny/=len; nz/=len
        var p=start
        for (v in arrayOf(a,b,c)) {
            out[p++]=v[0]; out[p++]=v[1]; out[p++]=v[2]
            out[p++]=nx; out[p++]=ny; out[p++]=nz
        }
        return p
    }
}
