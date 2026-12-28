package tech.idct.clipra.core.engine.render.transitions

import tech.idct.clipra.core.engine.render.Shaders

/**
 * Mờ dần, or with `uThroughBlack` Qua màn đen: the outgoing picture (uA) and the incoming one
 * (uB), each drawn alone and placed, at `uProgress` (eased). Output is straight alpha, blended
 * like a layer.
 */
internal const val FADES = Shaders.PRECISION + """
    uniform sampler2D uA;
    uniform sampler2D uB;
    uniform float uProgress;
    uniform int uThroughBlack;
    varying vec2 vTex;

    vec4 premul(vec4 c) { return vec4(c.rgb * c.a, c.a); }

    vec4 blend(vec4 x, vec4 y, float k) {
        vec4 p = mix(premul(x), premul(y), k);
        return p.a > 0.0 ? vec4(p.rgb / p.a, p.a) : vec4(0.0);
    }

    void main() {
        vec4 a = texture2D(uA, vTex);
        vec4 b = texture2D(uB, vTex);
        vec4 black = vec4(0.0, 0.0, 0.0, 1.0);
        if (uThroughBlack == 0) {
            gl_FragColor = blend(a, b, uProgress);
        } else if (uProgress < 0.5) {
            gl_FragColor = blend(a, black, uProgress * 2.0);
        } else {
            gl_FragColor = blend(black, b, uProgress * 2.0 - 1.0);
        }
    }
"""
