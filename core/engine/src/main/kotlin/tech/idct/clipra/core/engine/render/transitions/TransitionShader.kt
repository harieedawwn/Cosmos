package tech.idct.clipra.core.engine.render.transitions

import tech.idct.clipra.core.engine.render.Shaders

/**
 * A transition of its own GL program: [body] is a gl-transitions `vec4 transition(vec2 uv)`,
 * uv from the bottom left, with `progress`, `ratio`, `getFromColor` and `getToColor`.
 */
internal class TransitionShader(val id: String, val body: String) {
    /** Whether the compiled program has the aspect uniform; an unused one is dropped. */
    val usesRatio = body.lineSequence()
        .any { !it.trim().startsWith("//") && Regex("\\bratio\\b").containsMatchIn(it) }
}

/** A new transition is its own file, one line here and its id in `Transitions`. */
internal val TransitionShaders: List<TransitionShader> = listOf(
    CircleOpen,
    WipeDiagonal,
    OpenVertical,
    Radial,
    Diamond,
    Slices,
    Blinds,
    PushUp,
    Stretch,
    Squeeze,
    ZoomThrough,
    PunchIn,
    PullBack,
    CrossWarp,
    WarpWipe,
    Dreamy,
    SpinFlash,
    Morph,
    Ripple,
    WaterDrop,
    Wind,
    Cloud,
    Hexagon,
    Overexposure,
    FilmDissolve,
    BurnThrough,
    FlyEye,
)

private val byId = TransitionShaders.associateBy { it.id }

/** The fragment shader that draws [type]; the built-in ones share theirs. */
internal fun transitionSource(type: String): String = byId[type]?.let { shader ->
    Shaders.PRECISION + HEADER + shader.body + FOOTER
} ?: (Shaders.PRECISION + BUILT_IN_TRANSITIONS)

/** Whether [type]'s program takes the aspect ratio. */
internal fun usesRatio(type: String): Boolean = byId[type]?.usesRatio ?: true

/** Which program draws [type]: its own id, or "" for the built-in one. */
internal fun programKey(type: String): String = if (type in byId) type else ""

/** The number the built-in program uses for [type]. */
internal fun builtInIndex(type: String): Int = BUILT_IN_ORDER.indexOf(type)

private const val HEADER = """
    uniform sampler2D uA;
    uniform sampler2D uB;
    uniform float uProgress;
    uniform vec4 uRegion;
    uniform float uAspect;
    varying vec2 vTex;

    #define progress uProgress
    #define ratio uAspect

    // Past the region's edge a picture repeats its edge, as gl-transitions expects.
    vec4 sampleRegion(sampler2D tex, vec2 uv) {
        return texture2D(tex, uRegion.xy + clamp(uv, 0.001, 0.999) * uRegion.zw);
    }
    vec4 getFromColor(vec2 uv) { return sampleRegion(uA, uv); }
    vec4 getToColor(vec2 uv) { return sampleRegion(uB, uv); }
"""

private const val FOOTER = """
    void main() {
        vec2 uv = (vTex - uRegion.xy) / uRegion.zw;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
            gl_FragColor = vec4(0.0);
        } else if (uProgress <= 0.0) {
            gl_FragColor = texture2D(uA, vTex);
        } else if (uProgress >= 1.0) {
            gl_FragColor = texture2D(uB, vTex);
        } else {
            gl_FragColor = transition(uv);
        }
    }
"""
