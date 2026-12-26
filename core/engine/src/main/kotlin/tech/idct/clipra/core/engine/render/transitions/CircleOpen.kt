package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions CircleOpen.glsl; see docs/third-party.md.
internal val CircleOpen = TransitionShader(
    "circle-open",
    """
    // Author: gre
    // License: MIT
    const float smoothness = 0.3;
    const bool opening = true;
    const vec2 center = vec2(0.5, 0.5);
    vec4 transition (vec2 uv) {
      float x = opening ? progress : 1.-progress;
      float d = distance(center, uv) / length(max(center, 1.0 - center));
      float m = smoothstep(-smoothness, 0.0, d - x*(1.+smoothness));
      return mix(getFromColor(uv), getToColor(uv), opening ? 1.-m : m);
    }
    """,
)
