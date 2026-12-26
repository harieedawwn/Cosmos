package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions PerlinDissolve.glsl; see docs/third-party.md.
internal val Cloud = TransitionShader(
    "cloud",
    """
    // Author: Rich Harris
    // License: MIT
    const float scale = 4.0;
    const float smoothness = 0.01;
    const float seed = 12.9898;
    float random(vec2 co)
    {
        float a = seed;
        float b = 78.233;
        float c = 43758.5453;
        float dt= dot(co.xy ,vec2(a,b));
        float sn= mod(dt,3.14);
        return fract(sin(sn) * c);
    }
    float noise (in vec2 st) {
        vec2 i = floor(st);
        vec2 f = fract(st);
        float a = random(i);
        float b = random(i + vec2(1.0, 0.0));
        float c = random(i + vec2(0.0, 1.0));
        float d = random(i + vec2(1.0, 1.0));
        vec2 u = f*f*(3.0-2.0*f);
        return mix(a, b, u.x) +
                (c - a)* u.y * (1.0 - u.x) +
                (d - b) * u.x * u.y;
    }
    vec4 transition (vec2 uv) {
      vec4 from = getFromColor(uv);
      vec4 to = getToColor(uv);
      float n = noise(uv * scale);
      float p = mix(-smoothness, 1.0 + smoothness, progress);
      float lower = p - smoothness;
      float higher = p + smoothness;
      float q = smoothstep(lower, higher, n);
      return mix(
        from,
        to,
        1.0 - q
      );
    }
    """,
)
