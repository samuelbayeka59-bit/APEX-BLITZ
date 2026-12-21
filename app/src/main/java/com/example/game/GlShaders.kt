package com.example.game

import android.opengl.GLES20

object GlShaders {
    // Vertex shader supporting position (3), normal (3), color (4), and material tag (1)
    // Material tags via aEmissive:
    //   > 0.5         : emissive light (headlights, taillights, streetlamps, beacons, power-ups)
    //  -0.55..-0.15   : realistic asphalt road (micro-grain, subtle tire-wear grooves, rain sheen)
    //  -0.84..-0.56   : metallic automotive clearcoat paint (calibrated so vivid colors NEVER blow white!)
    //  -0.98..-0.85   : glossy dark tinted car glass
    //  -1.10..-0.99   : ribbed corrugated steel / shipping containers / warehouses
    //  -1.48..-1.12   : stratified natural rock / concrete cliff / vaulted tunnel masonry
    //  -2.50..-1.50   : modern architectural glass curtain-wall skyscraper (reflective in day, lit offices at night!)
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
            float diffBack = max(dot(n, normalize(vec3(-l.x, 0.44, -l.z))), 0.0) * 0.28;
            float ndotv = max(dot(n, v), 0.0);
            float ambLum = dot(uAmbientColor, vec3(0.299, 0.587, 0.114));
            float isDay = smoothstep(0.36, 0.56, ambLum);

            vec3 base = vColor.rgb;
            vec3 lit;

            if (vEmissive > 0.5) {
                float pulse = 0.96 + 0.04 * sin(uTime * 4.5);
                lit = base * (1.28 * pulse);
            } else if (vEmissive < -1.5) {
                // Modern architectural glass curtain-wall skyscraper (reflective sky glass in day, crisp lit offices at night!)
                float isSide = 1.0 - abs(n.y);
                float horizCoord = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                vec2 cell = vec2(horizCoord * 0.36, vWorldPos.y * 0.32);
                vec2 id = floor(cell);
                vec2 gv = fract(cell);

                // Crisp steel mullions + floor spandrel bands
                float pane = step(0.11, gv.x) * step(gv.x, 0.89) * step(0.22, gv.y) * step(gv.y, 0.88) * isSide;
                float rnd = hash21(id);
                float officeLit = step(0.58, rnd);
                float warmFlag = step(0.42, hash21(id + 17.3));
                vec3 officeCol = mix(vec3(0.72, 0.88, 1.0), vec3(1.0, 0.88, 0.68), warmFlag) * (0.55 + 0.45 * hash21(id + 3.1));

                float refH = clamp(r.y * 1.45 + 0.18, 0.0, 1.0);
                vec3 skyRefl = mix(uFogColor * 0.95 + vec3(0.06, 0.09, 0.14), uAmbientColor * 1.35 + vec3(0.10, 0.18, 0.30), refH);
                float spec = pow(max(dot(n, h), 0.0), 96.0);
                float fresnel = pow(1.0 - ndotv, 2.8);

                vec3 spandrel = base * (uAmbientColor * (0.58 + 0.36 * hemi) + uLightColor * diff * 0.48);
                vec3 glassCol = mix(base * 0.65, skyRefl, 0.42 + 0.38 * fresnel) + uLightColor * spec * 0.60;
                vec3 facade = mix(spandrel, glassCol, pane);
                float hAo = smoothstep(0.0, 10.0, vWorldPos.y);
                facade *= mix(0.62, 1.0, hAo);

                // Subtle warm/cool interior lights mostly visible at dusk & night
                float nightGlowFactor = pane * officeLit * mix(0.95, 0.12, isDay) * (0.38 + 0.62 * hAo);
                lit = mix(facade, officeCol, nightGlowFactor);
            } else if (vEmissive < -1.11) {
                // Procedural stratified natural rock / architectural concrete grain (cliffs, canyon walls, tunnel vaults)
                float horiz = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                float strata = sin(vWorldPos.y * 0.62 + sin(horiz * 0.08) * 1.8) * 0.12;
                float fine = (hash21(floor(vec2(horiz * 0.9, vWorldPos.y * 1.1))) - 0.5) * 0.12;
                float bandShade = clamp(1.0 + strata + fine, 0.72, 1.24);
                float ao = mix(0.62, 1.0, smoothstep(-0.35, 0.85, n.y * 0.5 + 0.5));
                vec3 skyTint = uAmbientColor * (0.64 + 0.46 * hemi);
                lit = base * bandShade * ao * (skyTint + uLightColor * diff * 1.05 + uLightColor * diffBack * 0.42);
            } else if (vEmissive < -0.985) {
                // Procedural corrugated ribbed metal (shipping containers, industrial warehouses, steel decks)
                float horiz = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                float ribs = 0.88 + 0.14 * sin(horiz * 4.2);
                float spec = pow(max(dot(n, h), 0.0), 40.0);
                vec3 skyTint = uAmbientColor * (0.66 + 0.42 * hemi);
                lit = base * ribs * (skyTint + uLightColor * diff * 0.95 + uLightColor * diffBack * 0.38)
                    + uLightColor * spec * 0.24;
            } else {
                bool isGlass = (vEmissive < -0.85);
                bool isCarPaint = (vEmissive < -0.55 && !isGlass);
                bool isWetAsphalt = (!isCarPaint && !isGlass && vEmissive < -0.15);

                float refH = clamp(r.y * 1.25 + 0.15, 0.0, 1.0);
                vec3 envRefl = mix(
                    uFogColor * 0.52 + vec3(0.05, 0.06, 0.09),
                    uAmbientColor * 0.62 + uLightColor * 0.24,
                    refH
                );
                float streetBand = pow(max(sin(r.z * 3.14 + r.x * 1.8) * 0.5 + 0.5, 0.0), 8.0) * smoothstep(0.0, 0.6, r.y);
                envRefl += vec3(0.65, 0.72, 0.82) * streetBand * 0.12;
                envRefl = clamp(envRefl, 0.0, 0.65);

                vec3 skyTint = uAmbientColor * (0.66 + 0.44 * hemi);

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
                    // Realistic asphalt micro-grain, subtle aggregate sparkle & clean rain sheen
                    float grain = hash21(floor(vWorldPos.xz * 3.1)) * 0.085 - 0.042;
                    float puddle = smoothstep(0.46, 0.84, sin(vWorldPos.x * 0.11) * cos(vWorldPos.z * 0.09) * 0.5 + 0.5);
                    float wetStrength = clamp((-vEmissive - 0.22) * 3.0, 0.15, 0.85);
                    float gloss = mix(0.12, 0.65 * wetStrength, puddle);
                    float specBroad = pow(max(dot(n, h), 0.0), 24.0);
                    float specTight = pow(max(dot(n, h), 0.0), 88.0);
                    float fresnel = pow(1.0 - ndotv, 3.0);
                    float lampPool = pow(max(cos(vWorldPos.z * 0.10 + vWorldPos.x * 0.05), 0.0), 8.0) * 0.18 * (1.0 - isDay * 0.85);
                    vec3 roadBase = clamp(base * 0.94 + grain, 0.03, 1.0);
                    lit = roadBase * (skyTint * 0.95 + uLightColor * diff + uLightColor * diffBack * 0.35 + vec3(0.95, 0.96, 1.0) * lampPool)
                        + uLightColor * (specBroad * 0.12 + specTight * 0.38) * gloss
                        + envRefl * fresnel * 0.28 * gloss;
                } else {
                    float specBroad = pow(max(dot(n, h), 0.0), 22.0);
                    float creviceAo = mix(0.62, 1.0, smoothstep(-0.25, 0.85, n.y * 0.5 + 0.5));
                    lit = base * creviceAo * (skyTint + uLightColor * diff + uLightColor * diffBack * 0.42)
                        + uLightColor * specBroad * 0.16;
                }
            }

            // Soft highlight compression so saturated colors stay rich instead of clipping white
            lit = lit / (vec3(1.0) + max(lit - vec3(0.85), vec3(0.0)) * 0.65);

            // Crisp modern atmospheric distance haze (preserves distant 3D skyline clarity!)
            float dist = length(uCamPos - vWorldPos);
            float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.55)), 0.0, 0.92);
            vec3 finalRgb = mix(lit, uFogColor, fogFactor);
            gl_FragColor = vec4(finalRgb, vColor.a);
        }
    """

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
                float core = exp(-p.y * p.y * 14.0 - p.x * p.x * 2.2);
                alpha = core * uColor.a;
                rgb = mix(uColor.rgb, vec3(1.0, 0.98, 0.85), core * 0.65);
            } else if (uKind > 0.5) {
                float core = exp(-r2 * 4.5);
                alpha = core * uColor.a;
                rgb = mix(uColor.rgb, vec3(1.0, 0.95, 0.72), core * 0.72);
            } else {
                float soft = pow(clamp(1.0 - r2, 0.0, 1.0), 2.1);
                float wisp = 0.82 + 0.18 * sin(p.x * 4.5 + p.y * 3.8);
                alpha = soft * wisp * uColor.a;
            }
            gl_FragColor = vec4(rgb, alpha);
        }
    """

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
            float h = clamp(vDir.y * 1.45, 0.0, 1.0);
            vec3 col = mix(uHorizonColor, uZenithColor, pow(h, 0.58));
            float sunBand = pow(max(1.0 - abs(vDir.y - 0.06) * 4.6, 0.0), 3.0);
            float dirGlow = pow(max(dot(normalize(vec3(vDir.x, 0.0, vDir.z)), normalize(vec3(0.42, 0.0, 0.90))), 0.0), 7.0);
            col += uGlowColor * sunBand * (0.14 + 0.48 * dirGlow);
            // Crisp sun disc highlight above horizon
            float sunDisc = pow(max(dot(vDir, normalize(vec3(0.42, 0.24, 0.88))), 0.0), 180.0);
            col += uGlowColor * sunDisc * 0.72;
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
