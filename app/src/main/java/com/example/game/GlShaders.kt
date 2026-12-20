package com.example.game

import android.opengl.GLES20

object GlShaders {
    // Vertex shader supporting position (3), normal (3), color (4), and emissive hint (1)
    private const val LIT_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        attribute float aEmissive;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;
        varying float vEmissive;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vColor = aColor;
            vEmissive = aEmissive;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    // Blinn-Phong + Fresnel rim lighting + wet-specular reflection + atmospheric fog
    private const val LIT_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec3 uCamPos;
        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uTime;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;
        varying float vEmissive;

        void main() {
            vec3 n = normalize(vNormal);
            vec3 v = normalize(uCamPos - vWorldPos);
            vec3 l = normalize(uLightDir);

            // Half-vector specular for glossy wet asphalt & metallic car clearcoat
            vec3 h = normalize(l + v);
            float diff = max(dot(n, l), 0.0);
            float hemi = 0.5 + 0.5 * n.y;
            float diffBack = max(dot(n, normalize(vec3(-l.x, 0.45, -l.z))), 0.0) * 0.38;
            bool isCarPaint = (vEmissive < -0.5);
            float specPow = isCarPaint ? 72.0 : (vEmissive < -0.1 ? 30.0 : 24.0);
            float spec = pow(max(dot(n, h), 0.0), specPow);
            float rim = pow(1.0 - max(dot(n, v), 0.0), isCarPaint ? 2.4 : 3.2);

            vec3 base = vColor.rgb;
            vec3 lit;
            if (vEmissive > 0.5) {
                float pulse = 0.90 + 0.10 * sin(uTime * 6.0);
                lit = base * (1.20 * pulse);
            } else {
                float specMult = isCarPaint ? 1.05 : (vEmissive < -0.1 ? 0.55 : 0.30);
                vec3 skyTint = uAmbientColor * (0.78 + 0.42 * hemi);
                lit = base * (skyTint + uLightColor * diff + uLightColor * diffBack * 0.6)
                    + uLightColor * spec * specMult
                    + mix(uFogColor, vec3(0.45, 0.85, 1.0), 0.5) * rim * (isCarPaint ? 0.55 : 0.14);
            }

            // Distance exponential fog for cinematic atmospheric depth
            float dist = length(uCamPos - vWorldPos);
            float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.40)), 0.0, 1.0);
            vec3 finalRgb = mix(lit, uFogColor, fogFactor);
            gl_FragColor = vec4(finalRgb, vColor.a);
        }
    """

    // Sky dome gradient shader
    private const val SKY_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPosition);
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val SKY_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec3 uZenithColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uGlowColor;
        varying vec3 vDir;
        void main() {
            float h = clamp(vDir.y * 1.4, 0.0, 1.0);
            vec3 col = mix(uHorizonColor, uZenithColor, pow(h, 0.65));
            float sunBand = pow(max(1.0 - abs(vDir.y - 0.06) * 4.5, 0.0), 3.0);
            float dirGlow = pow(max(dot(normalize(vec3(vDir.x, 0.0, vDir.z)), normalize(vec3(0.35, 0.0, 0.94))), 0.0), 5.0);
            col += uGlowColor * sunBand * (0.28 + 0.55 * dirGlow);
            gl_FragColor = vec4(col, 1.0);
        }
    """

    fun createLitProgram(): Int = linkProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
    fun createSkyProgram(): Int = linkProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)

    private fun linkProgram(vs: String, fs: String): Int {
        val vShader = compile(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vShader)
        GLES20.glAttachShader(program, fShader)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compile(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }
}
