package com.apexdrive.render

import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Static mesh on the GPU. Interleaved vertex layout: position(3), normal(3), uv(2) = 8 floats.
 * Must be created on the GL thread.
 */
class Mesh(vertices: FloatArray, indices: IntArray) {
    private val vao = IntArray(1)
    private val vbo = IntArray(1)
    private val ibo = IntArray(1)
    private val indexCount = indices.size

    init {
        glGenVertexArrays(1, vao, 0)
        glBindVertexArray(vao[0])

        glGenBuffers(1, vbo, 0)
        glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
        val vb = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(vertices).position(0)
        glBufferData(GL_ARRAY_BUFFER, vertices.size * 4, vb, GL_STATIC_DRAW)

        glGenBuffers(1, ibo, 0)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo[0])
        val ib = ByteBuffer.allocateDirect(indices.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        ib.put(indices).position(0)
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, ib, GL_STATIC_DRAW)

        val stride = 8 * 4
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 12)
        glEnableVertexAttribArray(2)
        glVertexAttribPointer(2, 2, GL_FLOAT, false, stride, 24)

        glBindVertexArray(0)
    }

    fun draw() {
        glBindVertexArray(vao[0])
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0)
    }
}
