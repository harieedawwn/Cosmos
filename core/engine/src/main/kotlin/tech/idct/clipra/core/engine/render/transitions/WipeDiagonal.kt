package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions DirectionalWipe.glsl; see docs/third-party.md.
internal val WipeDiagonal = TransitionShader(
    "wipe-diagonal",
    """
    // Author: gre
    // License: MIT
    const vec2 direction = vec2(1.0, -1.0);
    const float smoothness = 0.5;
    const vec2 center = vec2(0.5, 0.5);
    vec4 transition (vec2 uv) {
      vec2 v = normalize(direction);
      v /= abs(v.x)+abs(v.y);
      float d = v.x * center.x + v.y * center.y;
      float m =
        (1.0-step(progress, 0.0)) *
        (1.0 - smoothstep(-smoothness, 0.0, v.x * uv.x + v.y * uv.y - (d-0.5+progress*(1.+smoothness))));
      return mix(getFromColor(uv), getToColor(uv), m);
    }
    """,
)
