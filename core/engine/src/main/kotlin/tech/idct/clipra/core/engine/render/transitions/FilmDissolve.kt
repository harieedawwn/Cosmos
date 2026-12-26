package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions FilmDissolve.glsl; see docs/third-party.md.
internal val FilmDissolve = TransitionShader(
    "film-dissolve",
    """
    // Author: gre
    // License: MIT
    const float overlap = 0.25;
    const float smoothness = 0.5;
    vec3 toLinear(vec3 c) {
      vec3 lo = c / 12.92;
      vec3 hi = pow((c + 0.055) / 1.055, vec3(2.4));
      return mix(lo, hi, vec3(greaterThan(c, vec3(0.04045))));
    }
    vec3 toSrgb(vec3 c) {
      vec3 lo = c * 12.92;
      vec3 hi = 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055;
      return mix(lo, hi, vec3(greaterThan(c, vec3(0.0031308))));
    }
    vec4 transition(vec2 uv) {
      vec4 a = getFromColor(uv);
      vec4 b = getToColor(uv);
      float t = mix(progress, smoothstep(0.0, 1.0, progress), smoothness);
      vec3 la = toLinear(clamp(a.rgb, 0.0, 1.0)) * a.a;
      vec3 lb = toLinear(clamp(b.rgb, 0.0, 1.0)) * b.a;
      vec3 base = mix(la, lb, t);
      float alpha = mix(a.a, b.a, t);
      float extra = overlap * min(t, 1.0 - t);
      vec3 excess = extra * (la + lb);
      vec3 room = max(vec3(alpha) - base, vec3(1e-5));
      vec3 color = base + room * (1.0 - exp(-excess / room));
      if (alpha <= 0.0) return vec4(0.0);
      return vec4(toSrgb(clamp(color / alpha, 0.0, 1.0)), alpha);
    }
    """,
)
