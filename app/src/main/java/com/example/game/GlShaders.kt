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
    //  -1.48..-1.34   : tiled highway tunnel concrete masonry (matching clean urban road tunnels)
    //  -1.33..-1.12   : stratified natural rock / canyon sandstone / alpine granite cliff
    //  -2.50..-1.50   : modern architectural glass curtain-wall skyscraper (reflective in day, lit offices at night!)
    //  -2.90..-2.60   : polished showroom concrete floor
    //  < -2.95        : organic dappled tree foliage / cherry blossoms with soft backlit translucency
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
        uniform float uQualityLevel; // 0 = Standard, 1 = HD, 2 = Ultra 4K

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;
        varying float vEmissive;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        //  -2.90..-2.60   : polished showroom concrete floor (subtle glossy reflections & light pools)
        //  -2.50..-1.50   : modern architectural glass curtain-wall skyscraper (reflective in day, lit offices at night!)
        void main() {
            vec3 n = normalize(vNormal);
            vec3 v = normalize(uCamPos - vWorldPos);
            vec3 l = normalize(uLightDir);
            vec3 h = normalize(l + v);
            vec3 r = reflect(-v, n);

            float diff = max(dot(n, l), 0.0);
            float hemi = 0.5 + 0.5 * n.y;
            float diffBack = max(dot(n, normalize(vec3(-l.x, 0.48, -l.z))), 0.0) * 0.34;
            float ndotv = max(dot(n, v), 0.0);
            float ambLum = dot(uAmbientColor, vec3(0.299, 0.587, 0.114));
            float isDay = smoothstep(0.34, 0.54, ambLum);

            vec3 base = vColor.rgb;
            vec3 lit;

            if (vEmissive > 0.5) {
                float pulse = 0.96 + 0.04 * sin(uTime * 4.5);
                lit = base * (1.32 * pulse);
            } else if (vEmissive < -2.95) {
                // Organic dappled tree foliage / cherry blossoms with soft subsurface backlight & deep interior AO
                float leafMacro = sin(vWorldPos.x * 1.9 + vWorldPos.y * 1.3) * cos(vWorldPos.z * 2.1 - vWorldPos.y * 1.1);
                float leafMicro = (hash21(floor(vWorldPos.xz * 4.8 + vWorldPos.y * 3.4)) - 0.5) * 0.24;
                float clusterShade = clamp(0.92 + leafMacro * 0.14 + leafMicro, 0.62, 1.24);
                float verticalAo = mix(0.60, 1.12, smoothstep(-0.55, 0.85, n.y));
                float wrapDiff = max((dot(n, l) + 0.45) / 1.45, 0.0);
                float rimBack = pow(max(dot(-v, l), 0.0), 3.0) * pow(1.0 - ndotv, 1.6) * 0.28;
                vec3 sunLeaf = base * clusterShade * verticalAo;
                vec3 skyTint = uAmbientColor * (0.68 + 0.52 * hemi);
                lit = sunLeaf * (skyTint + uLightColor * (wrapDiff * 0.98 + diffBack * 0.30))
                    + mix(base, uLightColor, 0.55) * rimBack;
            } else if (vEmissive < -2.6) {
                // Polished industrial showroom concrete floor with subtle panel seams & skylight sheen
                float grain = (hash21(floor(vWorldPos.xz * 4.2)) - 0.5) * 0.035;
                float seamX = step(0.986, fract(vWorldPos.x * 0.25));
                float seamZ = step(0.986, fract(vWorldPos.z * 0.25));
                float seam = max(seamX, seamZ) * 0.14;
                float distCenter = length(vWorldPos.xz);
                float softSpot = exp(-distCenter * distCenter * 0.028) * 0.28;
                float spec = pow(max(dot(n, h), 0.0), 42.0) * 0.28;
                float fresnel = pow(1.0 - ndotv, 2.8);
                vec3 skyRef = mix(uFogColor * 0.85, vec3(0.92, 0.95, 1.0), clamp(r.y + 0.25, 0.0, 1.0));
                vec3 col = clamp(base + grain - seam, 0.08, 1.0);
                lit = col * (uAmbientColor * (0.80 + 0.26 * hemi) + uLightColor * (diff * 0.68 + softSpot))
                    + skyRef * fresnel * 0.22 + uLightColor * spec;
            } else if (vEmissive < -1.5) {
                // Sleek modern architectural glass curtain-wall skyscraper (smooth sky reflections in day, subtle warm windows at dusk/night)
                float isSide = 1.0 - abs(n.y);
                float horizCoord = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                vec2 cell = vec2(horizCoord * 0.38, vWorldPos.y * 0.28);
                vec2 id = floor(cell);
                vec2 gv = fract(cell);

                // Thin delicate mullions instead of chunky black/white checkerboard borders
                float mullionX = smoothstep(0.03, 0.09, gv.x) * smoothstep(0.97, 0.91, gv.x);
                float mullionY = smoothstep(0.08, 0.16, gv.y) * smoothstep(0.94, 0.86, gv.y);
                float pane = mullionX * mullionY * isSide;
                float rnd = hash21(id);
                float officeLit = step(0.62, rnd);
                float warmFlag = step(0.45, hash21(id + 17.3));
                vec3 officeCol = mix(vec3(0.76, 0.88, 1.0), vec3(1.0, 0.86, 0.62), warmFlag) * (0.55 + 0.35 * hash21(id + 3.1));

                float refH = clamp(r.y * 1.35 + 0.26, 0.0, 1.0);
                vec3 skyRefl = mix(uFogColor * 0.96 + vec3(0.05, 0.08, 0.14), mix(uAmbientColor, vec3(0.84, 0.92, 1.0), 0.52), refH);
                float spec = pow(max(dot(n, h), 0.0), 84.0);
                float fresnel = pow(1.0 - ndotv, 2.4);

                // Subtle vertical architectural gradient & gentle band tone matching sky reflections
                float vGrad = mix(0.80, 1.08, smoothstep(0.0, 48.0, vWorldPos.y));
                vec3 glassTint = mix(base * 0.88, skyRefl, 0.56 + 0.28 * fresnel) * vGrad;
                vec3 spandrel = mix(base * 0.72, skyRefl * 0.78, 0.38) * vGrad * (0.76 + 0.24 * hemi + diff * 0.28);
                vec3 facade = mix(spandrel, glassTint + uLightColor * spec * 0.42, pane);
                float hAo = smoothstep(0.0, 8.0, vWorldPos.y);
                facade *= mix(0.74, 1.0, hAo);

                float nightGlowFactor = pane * officeLit * mix(0.78, 0.05, isDay) * (0.35 + 0.65 * hAo);
                lit = mix(facade, officeCol, nightGlowFactor);
            } else if (vEmissive < -1.34) {
                // Clean tiled concrete/masonry highway tunnel wall with subtle courses, mortar joints & grime near floor
                float horiz = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                float row = floor(vWorldPos.y * 0.95);
                float stagger = mod(row, 2.0) * 0.5;
                vec2 tileUv = vec2(fract(horiz * 0.42 + stagger), fract(vWorldPos.y * 0.95));
                float jointX = smoothstep(0.0, 0.05, tileUv.x) * smoothstep(1.0, 0.95, tileUv.x);
                float jointY = smoothstep(0.0, 0.07, tileUv.y) * smoothstep(1.0, 0.93, tileUv.y);
                float mortar = mix(0.68, 1.0, jointX * jointY);
                float blockTone = 0.90 + 0.16 * hash21(vec2(floor(horiz * 0.42 + stagger), row));
                float fineGrain = (hash21(floor(vec2(horiz * 5.2, vWorldPos.y * 4.5))) - 0.5) * 0.07;
                float ceilAO = 0.80 + 0.22 * smoothstep(-0.85, 0.25, n.y);
                vec3 tunnelBase = clamp(base * blockTone * mortar + fineGrain, 0.06, 0.92);
                vec3 skyTint = uAmbientColor * (0.76 + 0.36 * hemi);
                lit = tunnelBase * ceilAO * (skyTint + uLightColor * (diff * 0.85 + 0.26) + vec3(0.96, 0.98, 1.0) * 0.14);
            } else if (vEmissive < -1.11) {
                // Enriched stratified natural canyon sandstone / alpine granite rock with vertical cracks & sunlit ridges
                float horiz = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                float warp = sin(horiz * 0.045) * 3.4 + cos(vWorldPos.z * 0.036 + vWorldPos.x * 0.028) * 2.2;
                float strataBig = sin(vWorldPos.y * 0.22 + warp) * 0.08;
                float strataMid = sin(vWorldPos.y * 0.72 + warp * 1.4) * 0.045;
                float strataFine = sin(vWorldPos.y * 1.95 + horiz * 0.09) * 0.025;
                float fissure = smoothstep(0.86, 0.97, sin(horiz * 0.42 + vWorldPos.y * 0.07) * cos(horiz * 0.21)) * 0.14;
                float grain = (hash21(floor(vec2(horiz * 0.95, vWorldPos.y * 1.05))) - 0.5) * 0.10;
                float ridge = pow(max(n.y, 0.0), 1.8) * 0.16;
                float bandShade = clamp(1.0 + strataBig + strataMid + strataFine + grain + ridge - fissure, 0.72, 1.24);
                float ao = mix(0.62, 1.06, smoothstep(-0.35, 0.85, n.y * 0.5 + 0.5));
                vec3 skyTint = uAmbientColor * (0.70 + 0.48 * hemi);
                lit = base * bandShade * ao * (skyTint + uLightColor * diff * 1.16 + uLightColor * diffBack * 0.44);
            } else if (vEmissive < -0.985) {
                // Corrugated steel / architectural metal truss / bridge girder
                float horiz = mix(vWorldPos.x, vWorldPos.z, abs(n.x));
                float ribs = 0.90 + 0.12 * sin(horiz * 4.2);
                float spec = pow(max(dot(n, h), 0.0), 48.0);
                vec3 skyTint = uAmbientColor * (0.72 + 0.42 * hemi);
                lit = base * ribs * (skyTint + uLightColor * diff * 0.98 + uLightColor * diffBack * 0.42)
                    + uLightColor * spec * 0.30;
            } else {
                bool isGlass = (vEmissive < -0.85);
                bool isCarPaint = (vEmissive < -0.55 && !isGlass);
                bool isWetAsphalt = (!isCarPaint && !isGlass && vEmissive < -0.15);

                float refH = clamp(r.y * 1.45 + 0.18, 0.0, 1.0);
                vec3 envRefl = mix(
                    uFogColor * 0.62 + vec3(0.08, 0.10, 0.14),
                    mix(uAmbientColor, vec3(0.95, 0.98, 1.0), 0.45) + uLightColor * 0.32,
                    refH
                );
                // Crisp horizon light ribbon reflecting across curved car fenders & roofs!
                float horizonBand = exp(-pow((r.y - 0.16) * 4.2, 2.0));
                float skyStreak = pow(max(sin(r.z * 2.8 + r.x * 2.2) * 0.5 + 0.5, 0.0), 6.0) * smoothstep(0.10, 0.85, r.y);
                envRefl += uLightColor * (horizonBand * 0.42 + skyStreak * 0.22);
                envRefl = clamp(envRefl, 0.0, 0.95);

                vec3 skyTint = uAmbientColor * (0.72 + 0.44 * hemi);

                if (isGlass) {
                    float spec = pow(max(dot(n, h), 0.0), 220.0);
                    float fresnel = pow(1.0 - ndotv, 2.2);
                    lit = base * (0.34 + 0.38 * hemi + 0.28 * diff)
                        + envRefl * (0.30 + 0.55 * fresnel)
                        + uLightColor * spec * 1.35;
                } else if (isCarPaint) {
                    // Rich deep automotive metallic clearcoat (zero pastel/salmon washout!)
                    float specBroad = pow(max(dot(n, h), 0.0), 30.0);
                    float specTight = pow(max(dot(n, h), 0.0), 240.0);
                    float fresnel = pow(1.0 - ndotv, 2.8);
                    float ao = mix(0.40, 1.06, smoothstep(-0.24, 0.88, n.y * 0.5 + 0.5));
                    float sideContrast = mix(0.74, 1.10, abs(n.x) * 0.24 + max(n.y, 0.0) * 0.76);
                    // Deepen base hue slightly to emulate real multi-layer clearcoat pigment depth
                    vec3 richBase = pow(max(base, vec3(0.0)), vec3(1.30));
                    vec3 metallicBase = richBase * ao * sideContrast;
                    vec3 deepTint = metallicBase * (vec3(0.07) + skyTint * 0.58 + uLightColor * diff * 0.98 + uLightColor * diffBack * 0.32);
                    vec3 clearCoat = mix(richBase * 0.45, uLightColor, 0.78) * (specBroad * 0.25 + specTight * 1.38);
                    vec3 rimGlow = envRefl * (0.14 + 0.52 * fresnel) * mix(vec3(0.55) + richBase * 0.55, vec3(1.0), 0.48);
                    lit = deepTint + clearCoat + rimGlow;
                } else if (isWetAsphalt) {
                    // Crisp realistic multi-lane highway asphalt with stone micro-aggregate & weathered tire-wear tracks
                    float grain = (hash21(floor(vWorldPos.xz * 3.6)) - 0.5) * 0.085;
                    float fine = (hash21(floor(vWorldPos.xz * 12.5)) - 0.5) * 0.052;
                    float grit = (hash21(floor(vWorldPos.xz * 26.0)) - 0.5) * 0.025;
                    float laneBand = sin(vWorldPos.x * 0.52 + cos(vWorldPos.z * 0.04) * 0.8);
                    float tireTrack = smoothstep(0.35, 0.92, abs(laneBand)) * 0.055;
                    float sheen = smoothstep(0.38, 0.84, sin(vWorldPos.x * 0.085) * cos(vWorldPos.z * 0.065) * 0.5 + 0.5);
                    float wetStrength = clamp((-vEmissive - 0.22) * 3.0, 0.14, 0.72);
                    float gloss = mix(0.11, 0.46 * wetStrength, sheen) * (1.0 - tireTrack * 2.2);
                    float specBroad = pow(max(dot(n, h), 0.0), 18.0);
                    float specTight = pow(max(dot(n, h), 0.0), 72.0);
                    float fresnel = pow(1.0 - ndotv, 3.2);
                    float lampPool = pow(max(cos(vWorldPos.z * 0.09 + vWorldPos.x * 0.05), 0.0), 8.0) * 0.14 * (1.0 - isDay * 0.84);
                    // Keep white/amber lane markings crisp while weathering dark asphalt surfaces
                    float baseLum = dot(base, vec3(0.299, 0.587, 0.114));
                    float isMarking = smoothstep(0.46, 0.62, baseLum);
                    vec3 roadSurface = clamp(base + (grain + fine + grit - tireTrack) * (1.0 - isMarking * 0.78), 0.05, 0.94);
                    lit = roadSurface * (skyTint * 0.94 + uLightColor * diff * 0.96 + uLightColor * diffBack * 0.34 + vec3(0.96, 0.96, 1.0) * lampPool)
                        + uLightColor * (specBroad * 0.12 + specTight * 0.30) * gloss
                        + envRefl * fresnel * 0.20 * gloss;
                } else {
                    float specBroad = pow(max(dot(n, h), 0.0), 22.0);
                    float creviceAo = mix(0.64, 1.0, smoothstep(-0.25, 0.85, n.y * 0.5 + 0.5));
                    lit = base * creviceAo * (skyTint + uLightColor * diff + uLightColor * diffBack * 0.42)
                        + uLightColor * specBroad * 0.18;
                }
            }

            // Apply real quality-tier specular/micro-detail boost (HD & Ultra 4K!)
            float qBoost = clamp(uQualityLevel, 0.0, 2.0);
            float detailBoost = 1.0 + qBoost * 0.16;

            // Gentle filmic highlight rolloff keeps car paint vivid and skies bright without blowing out
            lit = lit / (vec3(1.0) + max(lit - vec3(0.92), vec3(0.0)) * (0.58 - qBoost * 0.08));
            if (qBoost > 0.5) {
                // Ultra 4K micro-contrast & vivid dynamic range enhancement
                float lum = dot(lit, vec3(0.299, 0.587, 0.114));
                vec3 sat = mix(vec3(lum), lit, 1.0 + qBoost * 0.075);
                vec3 contrasted = mix(sat, smoothstep(0.0, 1.0, sat), 0.14 * qBoost);
                lit = mix(lit, contrasted * (0.98 + 0.04 * detailBoost), 0.85);
            }

            // Crisp atmospheric depth haze (much clearer long-range sightlines on HD / Ultra 4K)
            float dist = length(uCamPos - vWorldPos);
            float qFogScale = mix(1.0, 0.50, qBoost * 0.5);
            float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity * qFogScale, 1.55)), 0.0, 0.90);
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
                float core = exp(-r2 * 4.2);
                alpha = core * uColor.a;
                rgb = mix(uColor.rgb, vec3(1.0, 0.96, 0.80), core * 0.72);
            } else {
                float soft = pow(clamp(1.0 - r2, 0.0, 1.0), 2.0);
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

        float cloudHash(vec2 p) {
            p = fract(p * vec2(127.1, 311.7));
            p += dot(p, p + 34.5);
            return fract(p.x * p.y);
        }
        float cloudNoise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = cloudHash(i);
            float b = cloudHash(i + vec2(1.0, 0.0));
            float c = cloudHash(i + vec2(0.0, 1.0));
            float d = cloudHash(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        void main() {
            float h = clamp(vDir.y * 1.45, 0.0, 1.0);
            vec3 col = mix(uHorizonColor, uZenithColor, pow(h, 0.56));
            float sunBand = pow(max(1.0 - abs(vDir.y - 0.05) * 4.4, 0.0), 3.0);
            float dirGlow = pow(max(dot(normalize(vec3(vDir.x, 0.0, vDir.z)), normalize(vec3(0.42, 0.0, 0.90))), 0.0), 6.0);
            col += uGlowColor * sunBand * (0.16 + 0.52 * dirGlow);

            // Soft layered sunlit clouds across the upper sky dome (crisp AAA racing look!)
            float skyLum = dot(uZenithColor, vec3(0.299, 0.587, 0.114));
            if (vDir.y > 0.04) {
                vec2 uv = vDir.xz / (vDir.y + 0.22);
                float n = cloudNoise(uv * 1.55) * 0.55 + cloudNoise(uv * 3.4 + vec2(4.2, 1.7)) * 0.30 + cloudNoise(uv * 6.8) * 0.15;
                float cloudMask = smoothstep(0.50, 0.78, n) * smoothstep(0.04, 0.24, vDir.y) * smoothstep(0.95, 0.55, vDir.y);
                vec3 cloudCol = mix(uHorizonColor * 1.08 + uGlowColor * 0.18, vec3(1.0, 0.99, 0.98), smoothstep(0.18, 0.55, skyLum));
                col = mix(col, cloudCol, cloudMask * mix(0.24, 0.62, smoothstep(0.12, 0.45, skyLum)));
            }

            // Crisp stars when zenith is dusk/night twilight!
            if (skyLum < 0.20 && vDir.y > 0.10) {
                vec2 sUv = floor(vDir.xz / (vDir.y + 0.15) * 42.0);
                float star = smoothstep(0.985, 1.0, cloudHash(sUv)) * smoothstep(0.10, 0.45, vDir.y);
                col += vec3(0.88, 0.92, 1.0) * star * (1.0 - skyLum * 4.5);
            }

            // Bright crisp sun disc & halo above horizon
            float sunDot = max(dot(vDir, normalize(vec3(0.42, 0.22, 0.88))), 0.0);
            col += uGlowColor * (pow(sunDot, 220.0) * 0.85 + pow(sunDot, 16.0) * 0.18);
            gl_FragColor = vec4(col, 1.0);
        }
    """

    private const val TEXTURED_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec2 aUV;
        varying vec2 vUV;
        void main() {
            vUV = aUV;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    internal const val TEXTURED_FRAGMENT_SHADER = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform sampler2D uTexture;
        uniform float uAlpha;
        uniform float uGlow;
        uniform float uTime;
        uniform float uAnimMode;
        uniform float uScrollOffset;
        varying vec2 vUV;
        void main() {
            vec2 uv = vUV;
            if (uAnimMode > 1.5) {
                // Full 1.0x span with CPU-wrapped [0, 1) scroll phase: sharp readable phrases on every lap!
                uv.x = fract(vUV.x + uScrollOffset);
            }
            vec4 tex = texture2D(uTexture, uv);
            if (tex.a < 0.05) discard;
            vec3 rgb = tex.rgb * uGlow;
            if (uAnimMode > 0.5) {
                float sweep = smoothstep(0.0, 0.14, abs(fract(uv.x * 0.85 - fract(uTime * 0.28)) - 0.5));
                float shimmer = (1.0 - sweep) * (uAnimMode > 1.5 ? 0.24 : 0.20);
                float scan = 0.95 + 0.05 * sin(uv.y * 64.0 - uTime * 6.0);
                rgb = (rgb + vec3(shimmer * 0.45, shimmer * 0.82, shimmer)) * scan;
            }
            gl_FragColor = vec4(rgb, tex.a * uAlpha);
        }
    """

    private const val EXTERNAL_TEXTURED_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uTexMatrix;
        attribute vec4 aPosition;
        attribute vec2 aUV;
        varying vec2 vUV;
        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vec2 flipped = vec2(aUV.x, 1.0 - aUV.y);
            vUV = (uTexMatrix * vec4(flipped, 0.0, 1.0)).xy;
        }
    """

    private const val EXTERNAL_TEXTURED_FRAGMENT_SHADER = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        uniform samplerExternalOES uTexture;
        uniform float uAlpha;
        uniform float uGlow;
        varying vec2 vUV;
        void main() {
            vec4 tex = texture2D(uTexture, vUV);
            gl_FragColor = vec4(tex.rgb * uGlow, uAlpha);
        }
    """

    fun createLitProgram(): Int = linkProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
    fun createParticleProgram(): Int = linkProgram(PARTICLE_VERTEX_SHADER, PARTICLE_FRAGMENT_SHADER)
    fun createSkyProgram(): Int = linkProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)
    fun createTexturedProgram(): Int = linkProgram(TEXTURED_VERTEX_SHADER, TEXTURED_FRAGMENT_SHADER)
    fun createExternalTexturedProgram(): Int = linkProgram(EXTERNAL_TEXTURED_VERTEX_SHADER, EXTERNAL_TEXTURED_FRAGMENT_SHADER)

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
