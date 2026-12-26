package tech.idct.clipra.core.engine.render.transitions

/** The ids [BUILT_IN_TRANSITIONS] draws, at the number its `uType` uses for each. */
internal val BUILT_IN_ORDER = listOf(
    "dissolve",
    "fade-black",
    "fade-white",
    "wipe-left",
    "wipe-down",
    "clock",
    "iris",
    "split",
    "slide-left",
    "slide-up",
    "push",
    "zoom-in",
    "zoom-out",
    "whip-pan",
    "spin",
    "shake",
    "cube",
    "glitch",
    "flash",
    "blur",
    "pixelate",
    "light-leak",
    "film-burn",
    "ink",
)

/**
 * One of the first 24 transitions (#26), numbered as [BUILT_IN_ORDER]: the outgoing clip (uA) and
 * the incoming one (uB), each drawn alone and placed, combined at `uProgress` (eased). It
 * works inside `uRegion` (left, bottom, width, height in texture coordinates; the whole frame
 * in a project), so motion stays within it. Output is straight alpha, blended like a layer.
 */
internal const val BUILT_IN_TRANSITIONS = """
    uniform sampler2D uA;
    uniform sampler2D uB;
    uniform float uProgress;
    uniform int uType;
    uniform vec4 uRegion;
    uniform float uAspect;
    uniform float uTime;
    varying vec2 vTex;

    const float PI = 3.14159265;

    float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

    float noise(vec2 p) {
        vec2 i = floor(p);
        vec2 f = fract(p);
        f = f * f * (3.0 - 2.0 * f);
        float bottom = mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x);
        float top = mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x);
        return mix(bottom, top, f.y);
    }

    // d: where in the region, 0 to 1, y down. Outside it nothing is drawn.
    vec4 at(sampler2D tex, vec2 d) {
        if (d.x < 0.0 || d.x > 1.0 || d.y < 0.0 || d.y > 1.0) return vec4(0.0);
        return texture2D(tex, uRegion.xy + vec2(d.x, 1.0 - d.y) * uRegion.zw);
    }

    vec4 premul(vec4 c) { return vec4(c.rgb * c.a, c.a); }
    vec4 unpremul(vec4 p) { return p.a > 0.0 ? vec4(p.rgb / p.a, p.a) : vec4(0.0); }
    vec4 blend(vec4 x, vec4 y, float k) { return unpremul(mix(premul(x), premul(y), k)); }
    vec4 over(vec4 top, vec4 bottom) {
        return unpremul(premul(top) + premul(bottom) * (1.0 - top.a));
    }
    vec3 screen(vec3 b, vec3 s, float amount) { return mix(b, b + s - b * s, amount); }

    // The incoming picture, fading in as it starts so that progress 0 shows only the outgoing.
    vec4 arriving(vec2 d, float p) {
        vec4 c = at(uB, d);
        c.a *= smoothstep(0.0, 0.15, p);
        return c;
    }

    // A round blur of radius r (fraction of the region's height).
    vec4 blurred(sampler2D tex, vec2 d, float r) {
        vec4 sum = premul(at(tex, d));
        for (int i = 0; i < 12; i++) {
            float angle = float(i) * PI / 6.0;
            vec2 o = vec2(cos(angle) / uAspect, sin(angle)) * r;
            sum += premul(at(tex, d + o)) + premul(at(tex, d + o * 0.5));
        }
        return unpremul(sum / 25.0);
    }

    // A sideways motion blur of length r.
    vec4 smear(sampler2D tex, vec2 d, float r) {
        vec4 sum = vec4(0.0);
        for (int i = -6; i <= 6; i++) {
            sum += premul(at(tex, d + vec2(float(i) / 6.0 * r, 0.0)));
        }
        return unpremul(sum / 13.0);
    }

    // Where to sample for a picture turned clockwise by angle and scaled about the centre.
    vec2 turned(vec2 d, float angle, float scale) {
        vec2 v = (d - 0.5) * vec2(uAspect, 1.0);
        float s = sin(angle);
        float c = cos(angle);
        v = vec2(c * v.x + s * v.y, -s * v.x + c * v.y) / scale;
        return v / vec2(uAspect, 1.0) + 0.5;
    }

    // Distance from a point, in fractions of the region's diagonal.
    float reach(vec2 d, vec2 from) {
        return length((d - from) * vec2(uAspect, 1.0)) / length(vec2(uAspect, 1.0));
    }

    // Shifted bands keep to the picture, repeating its edge.
    vec4 glitchAt(vec2 shifted, float k, float split) {
        vec2 q = clamp(shifted, vec2(split), vec2(1.0 - split));
        vec4 g = blend(at(uA, q), at(uB, q), k);
        g.r = blend(at(uA, q + vec2(split, 0.0)), at(uB, q + vec2(split, 0.0)), k).r;
        g.b = blend(at(uA, q - vec2(split, 0.0)), at(uB, q - vec2(split, 0.0)), k).b;
        return g;
    }

    void main() {
        vec2 local = (vTex - uRegion.xy) / uRegion.zw;
        if (any(lessThan(local, vec2(0.0))) || any(greaterThan(local, vec2(1.0)))) {
            // Outside the region the transition draws nothing.
            gl_FragColor = vec4(0.0);
            return;
        }
        vec2 d = vec2(local.x, 1.0 - local.y);
        float p = uProgress;
        float peak = sin(PI * p);
        float soft = 0.004;
        vec4 black = vec4(0.0, 0.0, 0.0, 1.0);
        vec4 white = vec4(1.0);
        vec4 a = at(uA, d);
        vec4 b = at(uB, d);
        vec4 c = p < 0.5 ? a : b;
        if (uType == 0) {
            c = blend(a, b, p);
        } else if (uType == 1) {
            c = p < 0.5 ? blend(a, black, p * 2.0) : blend(black, b, p * 2.0 - 1.0);
        } else if (uType == 2) {
            c = p < 0.5 ? blend(a, white, p * 2.0) : blend(white, b, p * 2.0 - 1.0);
        } else if (uType == 3) {
            // Wipe left: the incoming clip from the right.
            c = blend(a, b, smoothstep(1.0 - p - soft, 1.0 - p + soft, d.x));
        } else if (uType == 4) {
            // Wipe down: from the top.
            c = blend(a, b, 1.0 - smoothstep(p - soft, p + soft, d.y));
        } else if (uType == 5) {
            // Clock: a hand sweeping clockwise from twelve.
            float t = atan(d.x - 0.5, 0.5 - d.y);
            if (t < 0.0) t += 2.0 * PI;
            c = blend(a, b, 1.0 - smoothstep(p - 0.003, p + 0.003, t / (2.0 * PI)));
        } else if (uType == 6) {
            float r = reach(d, vec2(0.5)) * 2.0;
            c = blend(a, b, 1.0 - smoothstep(p - soft, p + soft, r));
        } else if (uType == 7) {
            // Split: opening from the centre.
            float open = p * 0.5;
            c = blend(a, b, 1.0 - smoothstep(open - soft, open + soft, abs(d.x - 0.5)));
        } else if (uType == 8) {
            c = over(at(uB, d - vec2(1.0 - p, 0.0)), a);
        } else if (uType == 9) {
            c = over(at(uB, d - vec2(0.0, 1.0 - p)), a);
        } else if (uType == 10) {
            c = over(at(uB, d - vec2(1.0 - p, 0.0)), at(uA, d + vec2(p, 0.0)));
        } else if (uType == 11) {
            vec4 zoomed = blurred(uA, 0.5 + (d - 0.5) / (1.0 + 1.5 * p), 0.02 * p);
            c = blend(zoomed, b, smoothstep(0.2, 0.9, p));
        } else if (uType == 12) {
            c = over(arriving(0.5 + (d - 0.5) / (0.1 + 0.9 * p), p), a);
        } else if (uType == 13) {
            // Whip pan: both race left, smeared, with light streaks.
            float r = 0.08 * peak;
            c = over(smear(uB, d - vec2(1.0 - p, 0.0), r), smear(uA, d + vec2(p, 0.0), r));
            c.rgb = screen(c.rgb, vec3(1.0), step(0.8, fract(d.x * 40.0)) * 0.12 * peak);
        } else if (uType == 14) {
            c = over(arriving(turned(d, radians(70.0) * (1.0 - p), 0.4 + 0.6 * p), p), a);
        } else if (uType == 15) {
            float tick = floor(uTime * 30.0);
            vec2 j = (vec2(hash(vec2(tick, 1.0)), hash(vec2(tick, 2.0))) - 0.5) * 0.06 * peak;
            c = blend(at(uA, d + j), at(uB, d - j), smoothstep(0.3, 0.7, p));
        } else if (uType == 16) {
            // Cube: the outgoing face turns away to the left, the incoming one comes in.
            float edge = 1.0 - p;
            if (d.x < edge) {
                float x = d.x / max(edge, 1e-4);
                float squeeze = 1.0 - 0.25 * p * (1.0 - x);
                c = at(uA, vec2(x, 0.5 + (d.y - 0.5) / squeeze));
                c.rgb *= 1.0 - 0.5 * p;
            } else {
                float x = (d.x - edge) / max(p, 1e-4);
                float squeeze = 1.0 - 0.25 * (1.0 - p) * x;
                c = at(uB, vec2(x, 0.5 + (d.y - 0.5) / squeeze));
                c.rgb *= 1.0 - 0.5 * (1.0 - p);
            }
        } else if (uType == 17) {
            float tick = floor(uTime * 20.0);
            float band = floor(d.y * 20.0);
            float shift = hash(vec2(band, tick)) > 0.55
                ? (hash(vec2(tick, band)) - 0.5) * 0.25 * peak : 0.0;
            c = glitchAt(d + vec2(shift, 0.0), smoothstep(0.45, 0.55, p), 0.02 * peak);
            float f = fract(d.y * 16.0);
            if (f >= 0.4 && f < 0.5333) {
                c.rgb = screen(c.rgb, vec3(0.0, 1.0, 0.918), 0.5 * peak);
            } else if (f >= 0.8667) {
                c.rgb = screen(c.rgb, vec3(1.0, 0.0, 0.361), 0.5 * peak);
            }
        } else if (uType == 18) {
            c = blend(a, b, smoothstep(0.4, 0.6, p));
            c.rgb = mix(c.rgb, vec3(1.0), 0.95 * pow(peak, 1.5));
        } else if (uType == 19) {
            float r = 0.03 * peak;
            c = blend(blurred(uA, d, r), blurred(uB, d, r), p);
        } else if (uType == 20) {
            float size = max(0.06 * peak, 0.002);
            vec2 cell = vec2(size / uAspect, size);
            vec2 q = (floor(d / cell) + 0.5) * cell;
            c = blend(at(uA, q), at(uB, q), smoothstep(0.4, 0.6, p));
        } else if (uType == 21) {
            c = blend(a, b, p);
            float r = reach(d, vec2(0.7, 0.3));
            vec3 orange = vec3(1.0, 0.59, 0.24);
            vec3 glow = mix(orange, vec3(1.0, 0.31, 0.31), smoothstep(0.0, 0.4, r));
            c.rgb = screen(c.rgb, glow, (1.0 - smoothstep(0.0, 0.7, r)) * 0.95 * peak);
        } else if (uType == 22) {
            // Film burn: a hot spot moving across, with a ragged edge.
            c = blend(a, b, smoothstep(0.3, 0.7, p));
            float r = reach(d, vec2(0.2 + 0.6 * p, 0.6)) +
                (noise(d * 8.0 + uTime) - 0.5) * 0.08;
            vec3 hot = vec3(1.0, 0.96, 0.82);
            vec3 orange = vec3(1.0, 0.47, 0.12);
            vec3 ember = vec3(0.47, 0.08, 0.0);
            vec3 heat = r < 0.25
                ? mix(hot, orange, smoothstep(0.1, 0.25, r))
                : mix(orange, ember, clamp((r - 0.25) / 0.2, 0.0, 1.0));
            c.rgb = screen(c.rgb, heat, (1.0 - smoothstep(0.45, 0.7, r)) * peak);
        } else if (uType == 23) {
            // Ink: a blot spreading from the lower left.
            vec2 v = (d - vec2(0.38, 0.6)) * vec2(uAspect, 1.0) / vec2(1.4, 1.0);
            float r = length(v) / length(vec2(uAspect, 1.0)) +
                (noise(d * 6.0) - 0.5) * 0.12 + (noise(d * 18.0) - 0.5) * 0.04;
            float spread = p * 1.3 - 0.1;
            c = blend(a, b, 1.0 - smoothstep(spread - 0.01, spread + 0.01, r));
        }
        gl_FragColor = c;
    }
"""
