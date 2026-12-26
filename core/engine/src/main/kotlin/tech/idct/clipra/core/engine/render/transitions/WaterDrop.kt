package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions WaterDrop.glsl; see docs/third-party.md.
internal val WaterDrop = TransitionShader(
    "water-drop",
    """
    // Author: Paweł Płóciennik
    // License: MIT
    const float amplitude = 30.0;
    const float speed = 30.0;
    const vec2 center = vec2(0.5, 0.5);
    const float refraction = 0.015;
    const float highlight = 0.5;
    vec2 mirror(vec2 v) {
      return 1.0 - abs(1.0 - mod(v, 2.0));
    }
    float wave(float s, float k, float lambda, float t) {
      float env = smoothstep(-0.3 * lambda, 0.6 * lambda, s) * exp(-s / (3.5 * lambda));
      return env * sin(k * s + speed * t);
    }
    vec4 transition(vec2 uv) {
      float k = 2.0 * max(amplitude, 1.0);
      float lambda = 6.2831853 / k;
      vec2 q = (uv - center) * vec2(ratio, 1.0);
      float r = length(q);
      vec2 dir = r > 0.0 ? q / r : vec2(0.0);
      vec2 far = max(center, 1.0 - center) * vec2(ratio, 1.0);
      float R = length(far);
      float edge = 0.35 * lambda;
      float soft = 0.1 * lambda;
      float t = progress;
      float e = mix(t, 1.0 - (1.0 - t) * (1.0 - t), 0.4);
      float front = mix(-0.3 * lambda, R + edge + soft + 0.01, e);
      float s = front - r;
      float calm = 1.0 - smoothstep(0.55, 1.0, t);
      calm *= calm;
      float d = 0.02 * lambda;
      float r0 = max(r - d, 0.0);
      float slope = calm * (wave(front - r - d, k, lambda, t) - wave(front - r0, k, lambda, t)) / ((r + d - r0) * k);
      vec2 offset = dir * slope * refraction / vec2(ratio, 1.0);
      vec4 ca = getFromColor(mirror(uv - offset));
      vec4 cb = getToColor(mirror(uv - offset));
      float m = smoothstep(edge - soft, edge + soft, s);
      vec4 c = mix(vec4(ca.rgb * ca.a, ca.a), vec4(cb.rgb * cb.a, cb.a), m);
      float h = calm * wave(s, k, lambda, t);
      float lit = -dot(dir, normalize(vec2(-0.6, 0.8))) * slope;
      float glint = highlight * (0.2 * h + 0.6 * smoothstep(0.2, 0.9, lit) - 0.3 * smoothstep(0.2, 0.9, -lit));
      c.rgb = clamp(c.rgb + glint * c.a, 0.0, c.a);
      return c.a > 0.0 ? vec4(c.rgb / c.a, c.a) : vec4(0.0);
    }
    """,
)
