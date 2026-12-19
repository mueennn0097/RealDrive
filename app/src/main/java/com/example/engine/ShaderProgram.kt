package com.example.engine

import android.opengl.GLES30

class ShaderProgram(vertexSource: String, fragmentSource: String) {
    val programId: Int

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)
        val status = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(programId)
            GLES30.glDeleteProgram(programId)
            throw RuntimeException("Shader link failed: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    fun use() = GLES30.glUseProgram(programId)

    fun uniformLocation(name: String): Int = GLES30.glGetUniformLocation(programId, name)

    fun dispose() = GLES30.glDeleteProgram(programId)

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES30.glCreateShader(type)
        GLES30.glShaderSource(id, src)
        GLES30.glCompileShader(id)
        val status = IntArray(1)
        GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(id)
            GLES30.glDeleteShader(id)
            throw RuntimeException("Shader compile failed: $log")
        }
        return id
    }

    companion object {
        val WORLD_VERTEX_SHADER = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec4 aColor;
            layout(location = 3) in vec3 aMaterial; // x = metallic, y = roughness, z = emissive
            layout(location = 4) in vec2 aTexCoord;

            uniform mat4 uModel;
            uniform mat4 uViewProj;
            uniform mat3 uNormalMatrix;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec4 vColor;
            out vec3 vMaterial;
            out vec2 vTexCoord;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(uNormalMatrix * aNormal);
                vColor = aColor;
                vMaterial = aMaterial;
                vTexCoord = aTexCoord;
                gl_Position = uViewProj * worldPos;
            }
        """.trimIndent()

        val WORLD_FRAGMENT_SHADER = """#version 300 es
            precision highp float;

            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec4 vColor;
            in vec3 vMaterial;
            in vec2 vTexCoord;

            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uWetness;
            uniform float uNightFactor;
            uniform float uStudioFill;

            // Player Headlight spotlight
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform vec3 uHeadlightColor;
            uniform float uHeadlightStrength;

            // Optional color/material overrides (for customized car paint & rim colors)
            uniform vec4 uColorOverride;
            uniform vec2 uMatOverride; // x = mode (0=none, 1=solid, 2=textured paint tint), y = metallicOverride
            uniform float uRoughnessOverride;
            uniform float uDamageFactor;
            uniform float uEmissiveBoost;

            // PBR Texture Samplers (glTF 2.0)
            uniform float uHasBaseTex;
            uniform sampler2D uBaseTex;
            uniform float uHasOrmTex;
            uniform sampler2D uOrmTex; // R=AO, G=Roughness, B=Metallic
            uniform float uHasNormalTex;
            uniform sampler2D uNormalTex;

            out vec4 fragColor;

            vec3 perturbNormal(vec3 N, vec3 V, vec2 uv) {
                vec3 mapN = texture(uNormalTex, uv).xyz * 2.0 - 1.0;
                vec3 dp1 = dFdx(V);
                vec3 dp2 = dFdy(V);
                vec2 duv1 = dFdx(uv);
                vec2 duv2 = dFdy(uv);
                vec3 dp2perp = cross(dp2, N);
                vec3 dp1perp = cross(N, dp1);
                vec3 T = dp2perp * duv1.x + dp1perp * duv2.x;
                vec3 B = dp2perp * duv1.y + dp1perp * duv2.y;
                float invmax = inversesqrt(max(dot(T, T), dot(B, B)) + 1e-6);
                mat3 TBN = mat3(T * invmax, B * invmax, N);
                return normalize(TBN * vec3(mapN.xy * 0.75, mapN.z));
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                if (uHasNormalTex > 0.5) {
                    N = perturbNormal(N, -V, vTexCoord);
                }

                vec4 texBase = (uHasBaseTex > 0.5) ? texture(uBaseTex, vTexCoord) : vec4(1.0);
                vec3 baseColor = vColor.rgb * texBase.rgb;
                float alpha = vColor.a * texBase.a;

                float ao = 1.0;
                float metallic = vMaterial.x;
                float roughness = vMaterial.y;
                if (uHasOrmTex > 0.5) {
                    vec3 orm = texture(uOrmTex, vTexCoord).rgb;
                    ao = mix(0.45, 1.0, orm.r);
                    roughness = clamp(orm.g * mix(0.65, 1.25, vMaterial.y), 0.05, 1.0);
                    metallic = clamp(orm.b * 0.85 + vMaterial.x * 0.35, 0.0, 1.0);
                }

                if (uMatOverride.x > 1.5) {
                    // Textured automotive paint tinting (preserves panel seams, shading, and highlights)
                    float lum = dot(baseColor, vec3(0.299, 0.587, 0.114));
                    vec3 tinted = uColorOverride.rgb * clamp(0.46 + lum * 0.92, 0.22, 1.38);
                    baseColor = mix(baseColor, tinted, 0.88);
                    metallic = uMatOverride.y;
                    roughness = uRoughnessOverride;
                    if (uColorOverride.a < 0.99) alpha = uColorOverride.a;
                } else if (uMatOverride.x > 0.5) {
                    baseColor = uColorOverride.rgb;
                    if (uColorOverride.a < 0.99) alpha = uColorOverride.a;
                    metallic = uMatOverride.y;
                    roughness = uRoughnessOverride;
                }

                // Subtle damage scuffing on vehicle body
                if (uDamageFactor > 0.01) {
                    float scratch = fract(sin(dot(vWorldPos.xz * 18.0, vec2(12.9898, 78.233))) * 43758.5453);
                    if (scratch < uDamageFactor * 0.35) {
                        baseColor = mix(baseColor, vec3(0.18, 0.19, 0.21), 0.75);
                    }
                }

                float emissive = max(vMaterial.z, uEmissiveBoost);

                // Wet road/surface gloss boost
                if (uWetness > 0.05 && N.y > 0.7) {
                    roughness = mix(roughness, 0.12, uWetness * 0.75);
                }

                vec3 L = normalize(uSunDir);
                float NdotL = max(dot(N, L), 0.0);

                // Secondary opposing softbox fill light (keeps shadowed side of metallic cars crisp & legible)
                vec3 fillDir = normalize(vec3(-L.x, 0.58, -L.z));
                float NdotFill = max(dot(N, fillDir), 0.0);
                float fillStrength = mix(0.24, 0.68, clamp(uStudioFill, 0.0, 1.0));

                // Hemisphere ambient (sky + ground bounce) modulated by ORM AO
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.58 + 0.30 * (1.0 - metallic)) * ao;

                // Diffuse + Specular + Automotive Clearcoat (balanced to prevent blown-out highlights)
                vec3 H = normalize(L + V);
                float shininess = mix(240.0, 16.0, clamp(roughness, 0.05, 1.0));
                float specPower = pow(max(dot(N, H), 0.0), shininess);
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 4.0);

                vec3 F0 = mix(vec3(0.04), baseColor, metallic);
                vec3 specular = (F0 + (1.0 - F0) * fresnel) * specPower * uSunColor * (1.10 - roughness * 0.40);

                // Softbox rim highlight from fill angle for studio showroom polish
                vec3 Hfill = normalize(fillDir + V);
                float fillSpec = pow(max(dot(N, Hfill), 0.0), mix(100.0, 12.0, clamp(roughness, 0.08, 1.0)));
                specular += (F0 + (1.0 - F0) * fresnel) * fillSpec * uSkyColor * fillStrength * 0.75;

                // Sky/ground reflection glaze on metallic/glossy car paint & glass (controlled to retain car body color)
                vec3 R = reflect(-V, N);
                vec3 envReflect = mix(uGroundColor * 0.85, uSkyColor * 1.35, clamp(R.y * 0.5 + 0.5, 0.0, 1.0));
                vec3 reflection = envReflect * mix(0.03, 0.52, metallic + (1.0 - roughness) * 0.28) * (0.30 + 0.70 * fresnel) * ao;

                vec3 diffuseTerm = baseColor * (ambient + uSunColor * (NdotL * 0.88 + NdotFill * fillStrength * 0.75));
                vec3 litColor = diffuseTerm + specular + reflection;

                // Dynamic Headlight Cone
                if (uHeadlightStrength > 0.01) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float dist = length(toFrag);
                    if (dist < 110.0 && dist > 0.2) {
                        vec3 dirToFrag = toFrag / dist;
                        float cone = dot(dirToFrag, normalize(uHeadlightDir));
                        float spot = smoothstep(0.68, 0.95, cone);
                        float atten = 1.0 / (1.0 + 0.018 * dist + 0.0014 * dist * dist);
                        float hlNdotL = max(dot(N, -dirToFrag), 0.2);
                        litColor += baseColor * uHeadlightColor * spot * atten * hlNdotL * uHeadlightStrength * 2.6;
                    }
                }

                // Emissive lights (headlights, brake lights, night windows, streetlamps)
                litColor += baseColor * emissive * (1.15 + uNightFactor * 0.65);

                // Distance exponential fog
                float viewDist = length(uCameraPos - vWorldPos);
                float fogAmount = 1.0 - exp(-pow(viewDist * uFogDensity, 1.65));
                litColor = mix(litColor, uFogColor, clamp(fogAmount, 0.0, 0.98));

                fragColor = vec4(litColor, alpha);
            }
        """.trimIndent()

        val SKY_VERTEX_SHADER = """#version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            uniform mat4 uViewProjNoTrans;
            out vec3 vDir;
            void main() {
                vDir = aPos;
                vec4 pos = uViewProjNoTrans * vec4(aPos, 1.0);
                gl_Position = pos.xyww;
            }
        """.trimIndent()

        val SKY_FRAGMENT_SHADER = """#version 300 es
            precision highp float;
            in vec3 vDir;
            uniform vec3 uSkyZenith;
            uniform vec3 uSkyHorizon;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uNightFactor;
            uniform float uCloudFactor;
            out vec4 fragColor;
            void main() {
                vec3 d = normalize(vDir);
                float h = clamp(d.y, 0.0, 1.0);
                vec3 sky = mix(uSkyHorizon, uSkyZenith, pow(h, 0.55));
                float sunDot = max(dot(d, normalize(uSunDir)), 0.0);
                float sunGlow = pow(sunDot, 16.0) * 0.45 * (1.0 - uCloudFactor * 0.7);
                float sunDisc = smoothstep(0.996, 0.9992, sunDot) * (1.0 - uNightFactor * 0.75) * (1.0 - uCloudFactor * 0.8);
                sky += uSunColor * (sunGlow + sunDisc * 2.0);
                if (uNightFactor > 0.35 && d.y > 0.05) {
                    float star = fract(sin(dot(floor(d * 260.0), vec3(12.989, 78.233, 37.719))) * 43758.54);
                    if (star > 0.9965) {
                        sky += vec3(0.85, 0.9, 1.0) * (uNightFactor - 0.35) * (1.0 - uCloudFactor);
                    }
                }
                fragColor = vec4(sky, 1.0);
            }
        """.trimIndent()
    }
}
