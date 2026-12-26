package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions WindowSlices.glsl; see docs/third-party.md.
internal val Slices = TransitionShader(
    "slices",
    """
    // Author: gre
    // License: MIT
    const float count = 10.0;
    const float smoothness = 0.5;
    vec4 transition (vec2 p) {
      float pr = smoothstep(-smoothness, 0.0, p.x - progress * (1.0 + smoothness));
      float s = step(pr, fract(count * p.x));
      return mix(getFromColor(p), getToColor(p), s);
    }
    """,
)
