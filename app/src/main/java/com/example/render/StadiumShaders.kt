package com.example.render

object StadiumShaders {
    const val STANDARD_VERT = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = mat3(uModelMatrix) * aNormal;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val STANDARD_FRAG = """#version 300 es
        precision mediump float;
        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        uniform vec4 uColor;
        uniform float uEmissive;
        out vec4 fragColor;
        void main() {
            vec3 n = normalize(vWorldNormal);
            vec3 lightDir1 = normalize(vec3(-0.45, 0.88, 0.35));
            vec3 lightDir2 = normalize(vec3(0.45, 0.85, -0.35));
            float diff1 = max(dot(n, lightDir1), 0.0);
            float diff2 = max(dot(n, lightDir2), 0.0);
            // Soft stadium rim highlight for rounded 3D athletic silhouette
            vec3 viewDir = normalize(vec3(0.0, 22.0, 34.0) - vWorldPos);
            float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0) * 0.22;
            float lighting = 0.44 + 0.44 * diff1 + 0.30 * diff2 + rim;
            vec3 finalRgb = uColor.rgb * mix(lighting, 1.0, uEmissive);
            fragColor = vec4(finalRgb, uColor.a);
        }
    """

    // Woven goal net grid shader
    const val NET_FRAG = """#version 300 es
        precision mediump float;
        in vec3 vWorldPos;
        out vec4 fragColor;
        void main() {
            float scale = 3.2;
            float gx = abs(fract(vWorldPos.x * scale) - 0.5);
            float gy = abs(fract(vWorldPos.y * scale) - 0.5);
            float gz = abs(fract(vWorldPos.z * scale) - 0.5);
            float lineX = 1.0 - smoothstep(0.06, 0.14, gx);
            float lineY = 1.0 - smoothstep(0.06, 0.14, gy);
            float lineZ = 1.0 - smoothstep(0.06, 0.14, gz);
            float mesh = max(lineY, min(max(lineX, lineZ), 0.95));
            float alpha = mix(0.05, 0.68, mesh);
            fragColor = vec4(0.95, 0.97, 1.0, alpha);
        }
    """

    const val PITCH_VERT = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;
        uniform mat4 uMvpMatrix;
        out vec3 vWorldPos;
        void main() {
            vWorldPos = aPosition;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    // Lush DLS-style mowed emerald turf + crisp chalk lines + penalty arcs + corner arcs
    const val PITCH_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        uniform float uHighQuality;
        out vec4 fragColor;

        float lineMask(float d, float halfWidth) {
            return 1.0 - smoothstep(halfWidth - 0.06, halfWidth + 0.06, d);
        }

        void main() {
            float x = vWorldPos.x;
            float z = vWorldPos.z;

            // Dual mowed turf stripes (subtle vertical + cross sheen like DLS)
            float stripeX = step(0.0, sin(x * 0.698));
            float stripeZ = step(0.0, sin(z * 0.698)) * 0.15;
            vec3 grassDark = vec3(0.065, 0.34, 0.14);
            vec3 grassLight = vec3(0.105, 0.47, 0.195);
            vec3 turf = mix(grassDark, grassLight, clamp(stripeX * 0.85 + stripeZ, 0.0, 1.0));

            // Outer emerald track/apron
            float insidePitch = step(abs(x), 45.1) * step(abs(z), 28.1);
            vec3 apronColor = vec3(0.035, 0.15, 0.075);
            vec3 col = mix(apronColor, turf, insidePitch);

            float lw = 0.14;
            float chalk = 0.0;

            if (abs(x) <= 45.2) {
                chalk = max(chalk, lineMask(abs(abs(z) - 28.0), lw));
            }
            if (abs(z) <= 28.2) {
                chalk = max(chalk, lineMask(abs(abs(x) - 45.0), lw));
                chalk = max(chalk, lineMask(abs(x), lw));
            }

            // Center circle & spot
            float rCenter = length(vec2(x, z));
            chalk = max(chalk, lineMask(abs(rCenter - 8.5), lw));
            chalk = max(chalk, 1.0 - smoothstep(0.32, 0.42, rCenter));

            float ax = abs(x);
            float az = abs(z);

            // Penalty boxes
            if (ax >= 30.85 && ax <= 45.15) {
                chalk = max(chalk, lineMask(abs(az - 15.0), lw));
            }
            if (az <= 15.15) {
                chalk = max(chalk, lineMask(abs(ax - 31.0), lw));
            }

            // Penalty box D-arc
            float dArc = length(vec2(ax - 36.0, z));
            if (ax < 31.0) {
                chalk = max(chalk, lineMask(abs(dArc - 8.2), lw));
            }

            // Goal boxes
            if (ax >= 39.35 && ax <= 45.15) {
                chalk = max(chalk, lineMask(abs(az - 7.5), lw));
            }
            if (az <= 7.65) {
                chalk = max(chalk, lineMask(abs(ax - 39.5), lw));
            }

            // Penalty spots
            float pSpot = length(vec2(ax - 36.0, z));
            chalk = max(chalk, 1.0 - smoothstep(0.25, 0.35, pSpot));

            // Corner arcs
            float cornerDist = length(vec2(45.0 - ax, 28.0 - az));
            if (ax <= 45.0 && az <= 28.0) {
                chalk = max(chalk, lineMask(abs(cornerDist - 1.5), lw));
            }

            if (uHighQuality > 0.5) {
                float glow = 1.16 - 0.32 * clamp(length(vec2(x / 56.0, z / 36.0)), 0.0, 1.0);
                col *= glow;
            }

            col = mix(col, vec3(0.96, 0.98, 1.0), clamp(chalk, 0.0, 1.0));
            fragColor = vec4(col, 1.0);
        }
    """

    const val BALL_FRAG = """#version 300 es
        precision mediump float;
        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        out vec4 fragColor;
        void main() {
            vec3 n = normalize(vWorldNormal);
            float pattern = sin(n.x * 7.5) * cos(n.y * 7.5) * sin(n.z * 7.5);
            vec3 baseColor = pattern > 0.14 ? vec3(0.16, 0.08, 0.30) : vec3(0.98, 0.99, 1.0);
            vec3 lightDir = normalize(vec3(-0.3, 0.9, 0.4));
            float diff = max(dot(n, lightDir), 0.0);
            float spec = pow(max(dot(reflect(-lightDir, n), vec3(0.0, 0.5, 0.8)), 0.0), 22.0);
            vec3 col = baseColor * (0.50 + 0.54 * diff) + vec3(0.28) * spec;
            fragColor = vec4(col, 1.0);
        }
    """
}
