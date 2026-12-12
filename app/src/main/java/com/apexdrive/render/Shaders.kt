package com.apexdrive.render

/** GLSL ES 3.00 sources. */
object Shaders {

    /** Shared by sky and lit shaders: sky gradient, sun disc, tonemap. */
    private val COMMON = """
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyHorizon;
uniform vec3 uSkyZenith;
uniform float uExposure;

vec3 skyColor(vec3 d) {
    float t = clamp(d.y, 0.0, 1.0);
    vec3 c = mix(uSkyHorizon, uSkyZenith, pow(t, 0.45));
    float sd = max(dot(d, uSunDir), 0.0);
    c += uSunColor * (pow(sd, 512.0) * 6.0 + pow(sd, 16.0) * 0.12);
    return c;
}

vec3 aces(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

vec3 finish(vec3 c) {
    return pow(aces(c * uExposure), vec3(1.0 / 2.2));
}
""".trimIndent()

    val LIT_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightVP;
out vec3 vWorld;
out vec3 vNormal;
out vec2 vUv;
out vec4 vLightPos;
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vWorld = w.xyz;
    vNormal = mat3(uModel) * aNormal;
    vUv = aUv;
    vLightPos = uLightVP * w;
    gl_Position = uViewProj * w;
}
""".trimIndent()

    val LIT_FS = """#version 300 es
precision highp float;
in vec3 vWorld;
in vec3 vNormal;
in vec2 vUv;
in vec4 vLightPos;
uniform vec3 uAlbedo;
uniform float uReflect;
uniform int uHasTex;
uniform sampler2D uAlbedoTex;
uniform sampler2DShadow uShadow;
uniform float uShadowTexel;
uniform vec3 uCamPos;
uniform float uFogDensity;
out vec4 fragColor;
""".trimIndent() + "\n" + COMMON + """

float shadowTerm() {
    vec3 p = vLightPos.xyz / vLightPos.w * 0.5 + 0.5;
    if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0 || p.z > 1.0) return 1.0;
    float s = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            s += texture(uShadow, vec3(p.xy + vec2(float(x), float(y)) * uShadowTexel, p.z - 0.0008));
        }
    }
    return s / 9.0;
}

void main() {
    vec3 alb = uAlbedo;
    // Albedo textures are sRGB-encoded: decode to linear before lighting.
    if (uHasTex == 1) alb *= pow(texture(uAlbedoTex, vUv).rgb, vec3(2.2));
    vec3 n = normalize(vNormal);
    vec3 v = normalize(uCamPos - vWorld);
    float ndl = max(dot(n, uSunDir), 0.0);
    float sh = shadowTerm();
    vec3 ambient = mix(uSkyZenith, uSkyHorizon, 0.5) * 0.35;
    vec3 col = alb * (ambient + uSunColor * ndl * sh);
    // Fake environment reflection (glass and body), Fresnel-weighted.
    float fres = 0.04 + 0.96 * pow(1.0 - max(dot(n, v), 0.0), 5.0);
    col += skyColor(reflect(-v, n)) * uReflect * fres;
    // Exponential-squared distance fog blending into the horizon colour.
    float dist = length(uCamPos - vWorld);
    float fog = exp(-pow(dist * uFogDensity, 2.0));
    col = mix(uSkyHorizon, col, fog);
    fragColor = vec4(finish(col), 1.0);
}
""".trimIndent()

    val SHADOW_VS = """#version 300 es
layout(location = 0) in vec3 aPos;
uniform mat4 uModel;
uniform mat4 uLightVP;
void main() {
    gl_Position = uLightVP * uModel * vec4(aPos, 1.0);
}
""".trimIndent()

    val SHADOW_FS = """#version 300 es
precision highp float;
void main() {}
""".trimIndent()

    /** Fullscreen triangle; ray built from camera basis. */
    val SKY_VS = """#version 300 es
out vec2 vNdc;
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)) * 2.0 - 1.0;
    vNdc = p;
    gl_Position = vec4(p, 0.99999, 1.0);
}
""".trimIndent()

    val SKY_FS = """#version 300 es
precision highp float;
in vec2 vNdc;
uniform vec3 uForward;
uniform vec3 uRight;
uniform vec3 uUp;
uniform float uTanHalf;
uniform float uAspect;
out vec4 fragColor;
""".trimIndent() + "\n" + COMMON + """

void main() {
    vec3 d = normalize(uForward + uRight * (vNdc.x * uAspect * uTanHalf) + uUp * (vNdc.y * uTanHalf));
    fragColor = vec4(finish(skyColor(d)), 1.0);
}
""".trimIndent()
}
