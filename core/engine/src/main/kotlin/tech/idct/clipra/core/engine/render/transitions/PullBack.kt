package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions SimpleZoomOut.glsl; see docs/third-party.md.
internal val PullBack = TransitionShader(
    "pull-back",
    """
    // Author: Tianshuo
    // License: MIT
    const float zoom_quickness = 0.8;
    const bool fade = true;
    const vec2 center = vec2(0.5, 0.5);
    vec2 zoom(vec2 uv, float amount) {
      return center + ((uv - center) * (1.0-amount));
    }
    vec4 transition (vec2 uv) {
      float nQuick = clamp(zoom_quickness,0.2,1.0);
      return mix(
        getFromColor(uv),
        getToColor(zoom(uv,1.-smoothstep(1.-nQuick, 1., progress))),
       fade?smoothstep(1.0-nQuick, 1., progress):(progress<1.0-nQuick?0.0:1.0)
      );
    }
    """,
)
