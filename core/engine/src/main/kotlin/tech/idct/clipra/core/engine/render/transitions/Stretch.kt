package tech.idct.clipra.core.engine.render.transitions

// Adapted from gl-transitions StretchSlide.glsl; see docs/third-party.md.
internal val Stretch = TransitionShader(
    "stretch",
    """
    // Author: gre
    // License: MIT
    const vec2 direction = vec2(-1.0, 0.0);
    const float stretch = 0.6;
    const float bounce = 0.6;
    const float PI = 3.14159265;
    vec2 mirror(vec2 v) {
      return 1.0 - abs(1.0 - mod(v, 2.0));
    }
    vec4 transition(vec2 uv) {
      float dl = length(direction);
      vec2 d = dl > 1e-6 ? direction / dl : vec2(-1.0, 0.0);
      vec2 n = vec2(-d.y, d.x);
      float ext = abs(d.x) + abs(d.y);
      vec2 q = uv - 0.5;
      float s = 0.5 + dot(q, d) / ext;
      float t = progress;
      float land = mix(1.0, 0.5, bounce);
      float m = 3.0 * bounce;
      float x = clamp(t / land, 0.0, 1.0);
      float e = x * x * (3.0 - 2.0 * x) + m * x * x * (x - 1.0);
      float w = 2.5 * PI;
      float u = clamp((t - land) / max(1.0 - land, 1e-4), 0.0, 1.0);
      float osc = m * (1.0 - land) / (land * w) * exp(-u) * sin(w * u) * (1.0 - u) * (1.0 - u);
      float len = e + max(osc, 0.0);
      float bulge = 1.0 - e + 3.0 * max(-osc, 0.0);
      float g = 1.0 + 0.6 * stretch * bulge;
      vec2 pt = q + d * (s / max(len, 1e-4) - s) * ext;
      pt -= n * dot(pt, n) * (1.0 - 1.0 / g);
      vec4 b = getToColor(mirror(pt + 0.5));
      float l = 1.0 + 4.0 * stretch * e;
      float k = clamp(1.6 * stretch * e, 0.0, 0.8);
      float y = max(s - e, 0.0) / l;
      float v = 2.0 * y / ((1.0 + k) + sqrt((1.0 + k) * (1.0 + k) - 4.0 * k * y));
      vec4 a = getFromColor(mirror(q + d * (v - s) * ext + 0.5));
      return (s < len || t >= land) ? b : a;
    }
    """,
)
