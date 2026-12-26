package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions WindowBlinds.glsl; see docs/third-party.md.
internal val Blinds = TransitionShader(
    "blinds",
    """
    // Author: Fabien Benetou
    // License: MIT
    vec4 transition (vec2 uv) {
      float t = progress;
      if (mod(floor(uv.y*100.*progress),2.)==0.)
        t*=2.-.5;
      return mix(
        getFromColor(uv),
        getToColor(uv),
        mix(t, progress, smoothstep(0.8, 1.0, progress))
      );
    }
    """,
)
