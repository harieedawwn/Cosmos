package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions Ripple.glsl; see docs/third-party.md.
internal val Ripple = TransitionShader(
    "ripple",
    """
    // Author: gre
    // License: MIT
    const float amplitude = 100.0;
    const float speed = 50.0;
    const vec2 center = vec2(0.5, 0.5);
    vec4 transition (vec2 uv) {
      vec2 dir = uv - center;
      float dist = length(dir);
      vec2 offset = dir * (sin(progress * dist * amplitude - progress * speed) + .5) / 30. * progress;
      return mix(
        getFromColor(uv + offset),
        getToColor(uv),
        smoothstep(0.2, 1.0, progress)
      );
    }
    """,
)
