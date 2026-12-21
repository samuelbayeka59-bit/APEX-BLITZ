package com.example.game

import android.opengl.GLES20

object GlShaders {
    // Vertex shader supporting position (3), normal (3), color (4), and material tag (1)
    // Material tags via aEmissive:
    //   > 0.5   : emissive light (headlights, taillights, streetlamps, beacons, power-ups)
    //  -0.55..-0.15 : wet asphalt road (procedural micro-grain + tire track sheen)
    //  -0.84..-0.56 : metallic automotive clearcoat paint (dual-lobe specular + Fresnel sky reflection)
    //  -0.98..-0.85 : glossy dark tinted glass
    //  -2.5..-1.5   : architectural skyscraper facade (procedural lit office window grid!)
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

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        void main() {
            vec3 n = normalize(vNormal);
            vec3 v = normalize(uCamPos - vWorldPos);
            vec3 l = normalize(uLightDir);
            vec3 h = normalize(l + v);
            vec3 r = reflect(-v, n);

            float diff = max(dot(n, l), 0.0);
            float hemi = 0.5 + 0.5 * n.y;
            float diffBack = max(dot(n, normalize(vec3(-l.x, 0.48, -l.z))), 0.0) * 0.36;
            float ndotv = max(dot(n, v), 0.0);

            vec3 base = vColor.rgb;
            vec3 lit;

            if (vEmissive > 0.5) {
                float pulse = 0.96 + 0.04 * sin(uTime * 4.5);
                lit = base * (1.30 * pulse);
            } else if (vEmissive < -1.5) {
                // Realistic architectural skyscraper glass facade with crisp lit/dark office window grid
                float isSide = 1.0 - abs(n.y);
                float horizCoord = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                vec2 cell = vec2(horizCoord * 0.34, vWorldPos.y * 0.30);
                vec2 id = floor(cell);
                vec2 gv = fract(cell);

                // Clean structural mullions between glass panes
                float pane = step(0.14, gv.x) * step(gv.x, 0.86) * step(0.20, gv.y) * step(gv.y, 0.84) * isSide;
                float rnd = hash21(id);
                float floorLit = step(0.54, rnd);
                float officeWarm = step(0.45, hash21(id + 17.3));
                vec3 warmCol = vec3(1.0, 0.83, 0.56);
                vec3 coolCol = vec3(0.70, 0.87, 1.0);
                vec3 winGlow = mix(coolCol, warmCol, officeWarm) * (0.55 + 0.45 * hash21(id + 3.1));

                float refH = clamp(r.y * 1.4 + 0.2, 0.0, 1.0);
                vec3 glassRefl = mix(uFogColor * 1.2, uAmbientColor * 1.45, refH);
                vec3 facadeBase = base * (uAmbientColor * (0.65 + 0.35 * hemi) + uLightColor * diff * 0.35) + glassRefl * 0.16;
                // Darken base near ground + add subtle glowing office windows
                float hFade = smoothstep(0.0, 18.0, vWorldPos.y);
                lit = mix(facadeBase, winGlow, pane * floorLit * (0.35 + 0.65 * hFade));
            } else {
                bool isGlass = (vEmissive < -0.85);
                bool isCarPaint = (vEmissive < -0.55 && !isGlass);
                bool isWetAsphalt = (!isCarPaint && !isGlass && vEmissive < -0.15);

                float refH = clamp(r.y * 1.25 + 0.15, 0.0, 1.0);
                vec3 envRefl = mix(
                    uFogColor * 0.55 + vec3(0.05, 0.06, 0.09),
                    uAmbientColor * 0.62 + uLightColor * 0.24,
                    refH
                );
                // Subtle overhead studio/street light highlight streak
                float streetBand = pow(max(sin(r.z * 3.14 + r.x * 1.8) * 0.5 + 0.5, 0.0), 8.0) * smoothstep(0.0, 0.6, r.y);
                envRefl += vec3(0.65, 0.70, 0.78) * streetBand * 0.14;
                envRefl = clamp(envRefl, 0.0, 0.65);

                vec3 skyTint = uAmbientColor * (0.68 + 0.44 * hemi);

                if (isGlass) {
                    float spec = pow(max(dot(n, h), 0.0), 180.0);
                    float fresnel = pow(1.0 - ndotv, 2.4);
                    lit = base * (0.38 + 0.35 * hemi + 0.25 * diff)
                        + envRefl * (0.18 + 0.42 * fresnel)
                        + uLightColor * spec * 1.05;
                } else if (isCarPaint) {
                    float specBroad = pow(max(dot(n, h), 0.0), 26.0);
                    float specTight = pow(max(dot(n, h), 0.0), 160.0);
                    float fresnel = pow(1.0 - ndotv, 3.2);
                    // Preserve true saturated racing paint while keeping sculpted 3D depth!
                    float ao = mix(0.56, 1.06, smoothstep(-0.25, 0.85, n.y * 0.5 + 0.5));
                    float sideContrast = mix(0.84, 1.10, abs(n.x) * 0.30 + max(n.y, 0.0) * 0.70);
                    vec3 metallicBase = base * ao * sideContrast;
                    vec3 deepTint = metallicBase * (vec3(0.32) + skyTint * 0.66 + uLightColor * diff * 0.92 + uLightColor * diffBack * 0.42);
                    vec3 clearCoat = mix(base * 0.45, uLightColor, 0.65) * (specBroad * 0.22 + specTight * 0.88);
                    vec3 rimGlow = envRefl * (0.28 * fresnel);
                    lit = deepTint + clearCoat + rimGlow;
                } else if (isWetAsphalt) {
                    // Procedural wet asphalt grain + damp reflection puddles + deeper night contrast!
                    float grain = hash21(floor(vWorldPos.xz * 2.8)) * 0.08 - 0.04;
                    float puddle = smoothstep(0.42, 0.80, sin(vWorldPos.x * 0.12) * cos(vWorldPos.z * 0.10) * 0.5 + 0.5);
                    float gloss = mix(0.18, 0.72, puddle);
                    float specBroad = pow(max(dot(n, h), 0.0), 22.0);
                    float specTight = pow(max(dot(n, h), 0.0), 82.0);
                    float fresnel = pow(1.0 - ndotv, 3.2);
                    float lampPool = pow(max(cos(vWorldPos.z * 0.11 + vWorldPos.x * 0.06), 0.0), 7.0) * 0.24;
                    vec3 roadBase = clamp(base * 0.92 + grain, 0.02, 1.0);
                    lit = roadBase * (skyTint * 0.95 + uLightColor * diff + uLightColor * diffBack * 0.45 + vec3(1.0, 0.85, 0.58) * lampPool)
                        + uLightColor * (specBroad * 0.14 + specTight * 0.42) * gloss
                        + envRefl * fresnel * 0.30 * gloss;
                } else {
                    float specBroad = pow(max(dot(n, h), 0.0), 20.0);
                    float creviceAo = mix(0.68, 1.0, smoothstep(-0.2, 0.8, n.y * 0.5 + 0.5));
                    lit = base * creviceAo * (skyTint + uLightColor * diff + uLightColor * diffBack * 0.52)
                        + uLightColor * specBroad * 0.18;
                }
            }

            // Soft highlight compression so saturated colors stay rich instead of clipping white
            lit = lit / (vec3(1.0) + max(lit - vec3(0.85), vec3(0.0)) * 0.65);

            // Distance exponential fog for cinematic horizon depth
            float dist = length(uCamPos - vWorldPos);
            float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.42)), 0.0, 1.0);
            vec3 finalRgb = mix(lit, uFogColor, fogFactor);
            gl_FragColor = vec4(finalRgb, vColor.a);
        }
    """

    // Soft camera-facing radial billboard shader for realistic smoke puffs, embers & spark streaks!
    private const val PARTICLE_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec2 aUV;
        varying vec2 vUV;
        void main() {
            vUV = aUV;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val PARTICLE_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec4 uColor;
        uniform float uKind; // 0 = soft wispy smoke, 1 = fiery ember core, 2 = bright spark streak
        varying vec2 vUV;

        void main() {
            vec2 p = (vUV - 0.5) * 2.0;
            float r2 = dot(p, p);
            if (r2 > 1.0) discard;

            float alpha;
            vec3 rgb = uColor.rgb;
            if (uKind > 1.5) {
                // Bright elongated spark streak
                float core = exp(-p.y * p.y * 14.0 - p.x * p.x * 2.2);
                alpha = core * uColor.a;
                rgb = mix(uColor.rgb, vec3(1.0, 0.98, 0.85), core * 0.65);
            } else if (uKind > 0.5) {
                // Fiery ember / exhaust plasma glow
                float core = exp(-r2 * 4.5);
                alpha = core * uColor.a;
                rgb = mix(uColor.rgb, vec3(1.0, 0.95, 0.72), core * 0.72);
            } else {
                // Soft wispy billowing smoke puff (zero harsh edges!)
                float soft = pow(clamp(1.0 - r2, 0.0, 1.0), 2.1);
                float wisp = 0.82 + 0.18 * sin(p.x * 4.5 + p.y * 3.8);
                alpha = soft * wisp * uColor.a;
            }
            gl_FragColor = vec4(rgb, alpha);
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
            vec3 col = mix(uHorizonColor, uZenithColor, pow(h, 0.62));
            float sunBand = pow(max(1.0 - abs(vDir.y - 0.05) * 4.2, 0.0), 3.0);
            float dirGlow = pow(max(dot(normalize(vec3(vDir.x, 0.0, vDir.z)), normalize(vec3(0.35, 0.0, 0.94))), 0.0), 4.5);
            col += uGlowColor * sunBand * (0.28 + 0.58 * dirGlow);
            gl_FragColor = vec4(col, 1.0);
        }
    """

    fun createLitProgram(): Int = linkProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
    fun createParticleProgram(): Int = linkProgram(PARTICLE_VERTEX_SHADER, PARTICLE_FRAGMENT_SHADER)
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
