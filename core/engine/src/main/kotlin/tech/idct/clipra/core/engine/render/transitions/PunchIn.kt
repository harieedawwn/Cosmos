package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions SimpleZoom.glsl; see docs/third-party.md.
internal val PunchIn = TransitionShader(
    "punch-in",
    """
    // Author: 0gust1
    // License: MIT
    const float zoom_quickness = 0.8;
    const vec2 center = vec2(0.5, 0.5);
    vec2 zoom(vec2 uv, float amount) {
      return center + ((uv - center) * (1.0-amount));
    }
    vec4 transition (vec2 uv) {
      float nQuick = clamp(zoom_quickness,0.2,1.0);
      return mix(
        getFromColor(zoom(uv, smoothstep(0.0, nQuick, progress))),
        getToColor(uv),
       smoothstep(nQuick-0.2, 1.0, progress)
      );
    }
    """,
)
