package com.apexdrive.render

import android.opengl.GLES30.*

/** Linked GLES 3.0 shader program with cached uniform locations. */
class Program(vertexSrc: String, fragmentSrc: String) {
    val id: Int
    private val locs = HashMap<String, Int>()

    init {
        val vs = compile(GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GL_FRAGMENT_SHADER, fragmentSrc)
        id = glCreateProgram()
        glAttachShader(id, vs)
        glAttachShader(id, fs)
        glLinkProgram(id)
        val status = IntArray(1)
        glGetProgramiv(id, GL_LINK_STATUS, status, 0)
        if (status[0] == 0) throw IllegalStateException("Program link failed: " + glGetProgramInfoLog(id))
        glDeleteShader(vs)
        glDeleteShader(fs)
    }

    fun use() = glUseProgram(id)

    fun u(name: String): Int = locs.getOrPut(name) { glGetUniformLocation(id, name) }

    private fun compile(type: Int, src: String): Int {
        val s = glCreateShader(type)
        glShaderSource(s, src)
        glCompileShader(s)
        val st = IntArray(1)
        glGetShaderiv(s, GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) throw IllegalStateException("Shader compile failed: " + glGetShaderInfoLog(s))
        return s
    }
}
