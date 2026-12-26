package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions RadialWipe.glsl; see docs/third-party.md.
internal val Radial = TransitionShader(
    "radial",
    """
    // License: MIT
    // Author: Xaychru
    // ported by gre from https://gist.github.com/Xaychru/ce1d48f0ce00bb379750
    const float smoothness = 1.0;
    const vec2 center = vec2(0.5, 0.5);
    const float PI = 3.141592653589;
    vec4 transition(vec2 p) {
      vec2 rp = p - center;
      return mix(
        getToColor(p),
        getFromColor(p),
        smoothstep(0., smoothness, atan(rp.y,rp.x) + PI + smoothness - progress * (2.0 * PI + smoothness))
      );
    }
    """,
)
