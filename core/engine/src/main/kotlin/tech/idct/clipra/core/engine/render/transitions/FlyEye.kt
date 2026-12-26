package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions FlyEye.glsl; see docs/third-party.md.
internal val FlyEye = TransitionShader(
    "fly-eye",
    """
    // Author: gre
    // License: MIT
    const float size = 0.04;
    const float zoom = 50.0;
    const float colorSeparation = 0.3;
    vec4 transition(vec2 p) {
      float inv = 1. - progress;
      vec2 disp = size*vec2(cos(zoom*p.x), sin(zoom*p.y));
      vec4 texTo = getToColor(p + inv*disp);
      vec4 fromCenter = getFromColor(p + progress*disp);
      vec4 texFrom = vec4(
        getFromColor(p + progress*disp*(1.0 - colorSeparation)).r,
        fromCenter.g,
        getFromColor(p + progress*disp*(1.0 + colorSeparation)).b,
        fromCenter.a);
      return texTo*progress + texFrom*inv;
    }
    """,
)
