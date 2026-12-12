package com.apexdrive.render

import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import com.apexdrive.game.GameWorld
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.tan

/**
 * Frame pipeline: update world -> shadow depth pass -> sky -> lit scene.
 * Sun, sky and fog constants are linear HDR values; tonemapping is applied in the shaders.
 */
class GlRenderer(private val world: GameWorld) : GLSurfaceView.Renderer {

    companion object {
        const val SHADOW_SIZE = 2048
        val SUN_DIR: FloatArray = Vec3.normalize(floatArrayOf(0.452f, 0.723f, 0.522f))
        val SUN_COLOR = floatArrayOf(3.0f, 2.85f, 2.55f)
        val SKY_HORIZON = floatArrayOf(0.50f, 0.66f, 0.88f)
        val SKY_ZENITH = floatArrayOf(0.10f, 0.25f, 0.60f)
        const val EXPOSURE = 0.9f
        const val FOG_DENSITY = 0.0012f
        private val UP = floatArrayOf(0f, 1f, 0f)
    }

    private var width = 1
    private var height = 1
    private var lastNs = 0L

    private lateinit var lit: Program
    private lateinit var shadowProg: Program
    private lateinit var skyProg: Program
    private var emptyVao = 0
    private var shadowFbo = 0
    private var shadowTex = 0

    private val lightView = FloatArray(16)
    private val lightProj = FloatArray(16)
    private val lightVP = FloatArray(16)
    private val lightEye = FloatArray(3)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        lit = Program(Shaders.LIT_VS, Shaders.LIT_FS)
        shadowProg = Program(Shaders.SHADOW_VS, Shaders.SHADOW_FS)
        skyProg = Program(Shaders.SKY_VS, Shaders.SKY_FS)

        val vao = IntArray(1)
        glGenVertexArrays(1, vao, 0)
        emptyVao = vao[0]

        createShadowMap()
        world.createGpuResources()
    }

    private fun createShadowMap() {
        val tex = IntArray(1)
        glGenTextures(1, tex, 0)
        shadowTex = tex[0]
        glBindTexture(GL_TEXTURE_2D, shadowTex)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, SHADOW_SIZE, SHADOW_SIZE, 0,
            GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)

        val fb = IntArray(1)
        glGenFramebuffers(1, fb, 0)
        shadowFbo = fb[0]
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTex, 0)
        val status = glCheckFramebufferStatus(GL_FRAMEBUFFER)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        if (status != GL_FRAMEBUFFER_COMPLETE) throw IllegalStateException("Shadow FBO incomplete: $status")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w
        height = h
        glViewport(0, 0, w, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastNs == 0L) 0f else ((now - lastNs) / 1e9f).coerceAtMost(0.05f)
        lastNs = now
        world.update(dt)

        val cam = world.camera
        cam.updateMatrices(width.toFloat() / height.toFloat())

        // 1. Shadow depth pass, ortho frustum centred on the shadow centre.
        val c = world.shadowCenter
        for (i in 0..2) lightEye[i] = c[i] + SUN_DIR[i] * 120f
        Mat4.lookAt(lightEye, c, UP, lightView)
        Mat4.ortho(-90f, 90f, -90f, 90f, 1f, 300f, lightProj)
        Mat4.multiply(lightProj, lightView, lightVP)

        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo)
        glViewport(0, 0, SHADOW_SIZE, SHADOW_SIZE)
        glClear(GL_DEPTH_BUFFER_BIT)
        shadowProg.use()
        glUniformMatrix4fv(shadowProg.u("uLightVP"), 1, false, lightVP, 0)
        for (d in world.drawables) {
            glUniformMatrix4fv(shadowProg.u("uModel"), 1, false, d.model, 0)
            d.mesh.draw()
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, width, height)

        glClearColor(SKY_HORIZON[0], SKY_HORIZON[1], SKY_HORIZON[2], 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)

        // 2. Sky: fullscreen triangle at far depth, no depth writes.
        val tanHalf = tan(Math.toRadians(cam.fovDeg.toDouble()) / 2.0).toFloat()
        skyProg.use()
        glUniform3f(skyProg.u("uForward"), cam.forward[0], cam.forward[1], cam.forward[2])
        glUniform3f(skyProg.u("uRight"), cam.right[0], cam.right[1], cam.right[2])
        glUniform3f(skyProg.u("uUp"), cam.camUp[0], cam.camUp[1], cam.camUp[2])
        glUniform1f(skyProg.u("uTanHalf"), tanHalf)
        glUniform1f(skyProg.u("uAspect"), width.toFloat() / height.toFloat())
        setCommonLighting(skyProg)
        glDepthMask(false)
        glBindVertexArray(emptyVao)
        glDrawArrays(GL_TRIANGLES, 0, 3)
        glDepthMask(true)

        // 3. Lit scene.
        lit.use()
        setCommonLighting(lit)
        glUniformMatrix4fv(lit.u("uViewProj"), 1, false, cam.viewProj, 0)
        glUniformMatrix4fv(lit.u("uLightVP"), 1, false, lightVP, 0)
        glUniform3f(lit.u("uCamPos"), cam.eye[0], cam.eye[1], cam.eye[2])
        glUniform1f(lit.u("uFogDensity"), FOG_DENSITY)
        glUniform1f(lit.u("uShadowTexel"), 1f / SHADOW_SIZE)
        glActiveTexture(GL_TEXTURE1)
        glBindTexture(GL_TEXTURE_2D, shadowTex)
        glUniform1i(lit.u("uShadow"), 1)

        for (d in world.drawables) {
            glUniformMatrix4fv(lit.u("uModel"), 1, false, d.model, 0)
            glUniform3f(lit.u("uAlbedo"), d.albedo[0], d.albedo[1], d.albedo[2])
            glUniform1f(lit.u("uReflect"), d.reflect)
            glActiveTexture(GL_TEXTURE0)
            glBindTexture(GL_TEXTURE_2D, d.albedoTex)
            glUniform1i(lit.u("uHasTex"), if (d.albedoTex != 0) 1 else 0)
            glUniform1i(lit.u("uAlbedoTex"), 0)
            d.mesh.draw()
        }
    }

    private fun setCommonLighting(p: Program) {
        glUniform3f(p.u("uSunDir"), SUN_DIR[0], SUN_DIR[1], SUN_DIR[2])
        glUniform3f(p.u("uSunColor"), SUN_COLOR[0], SUN_COLOR[1], SUN_COLOR[2])
        glUniform3f(p.u("uSkyHorizon"), SKY_HORIZON[0], SKY_HORIZON[1], SKY_HORIZON[2])
        glUniform3f(p.u("uSkyZenith"), SKY_ZENITH[0], SKY_ZENITH[1], SKY_ZENITH[2])
        glUniform1f(p.u("uExposure"), EXPOSURE)
    }
}
