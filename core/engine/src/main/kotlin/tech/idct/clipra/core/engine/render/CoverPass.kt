package tech.idct.clipra.core.engine.render

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.model.Covers
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.MaskShape

/** Hides what a mask (#27) covers: in blocks, or with a blurred copy of the picture. */
@OptIn(UnstableApi::class)
internal class CoverPass {
    private val program = GlProgram(Shaders.VERTEX, SHADER)

    /**
     * Binds the program for [cover] inside [mask] and sets everything but the geometry:
     * [original] shows outside the mask, [input] (the original itself, or its blurred copy)
     * inside. Both are [width] by [height] pixels.
     */
    fun bind(
        cover: Effect,
        mask: Mask,
        input: Int,
        original: Int,
        width: Int,
        height: Int,
    ): GlProgram {
        val mosaic = cover.type == Covers.MOSAIC
        val block = (cover.params[Covers.MOSAIC_SIZE] ?: Covers.DEFAULT_MOSAIC_SIZE) *
            minOf(width, height)
        // Blur's strength is its radius already; the mask then fades it against the original.
        val strength = if (mosaic) cover.strength.coerceIn(0f, 1f) else 1f
        program.use()
        program.setSamplerTexIdUniform("uTex", input, 0)
        program.setSamplerTexIdUniform("uOriginal", original, 1)
        program.setFloatsUniform("uSize", floatArrayOf(width.toFloat(), height.toFloat()))
        program.setIntUniform("uMosaic", if (mosaic) 1 else 0)
        program.setFloatsUniform("uBlock", floatArrayOf(block / width, block / height))
        program.setFloatUniform("uStrength", strength)
        program.setIntUniform("uMaskShape", if (mask.shape == MaskShape.Rectangle) 1 else 2)
        program.setFloatsUniform("uMaskCentre", floatArrayOf(mask.x, mask.y))
        program.setFloatsUniform("uMaskSize", floatArrayOf(mask.width, mask.height))
        program.setFloatUniform("uMaskTurn", Math.toRadians(mask.rotation.toDouble()).toFloat())
        program.setFloatUniform("uMaskFeather", mask.feather)
        program.setFloatUniform("uMaskRadius", mask.cornerRadius)
        program.setFloatUniform("uMaskInvert", if (mask.invert) 1f else 0f)
        return program
    }

    fun release() = program.delete()

    companion object {
        /** Blur's deviation at full strength, a fraction of the picture's shorter side. */
        const val BLUR = 0.025f

        /** Positions in the mask are in fractions of the picture, y down. */
        private const val SHADER = Shaders.PRECISION + """
        uniform sampler2D uTex;
        uniform sampler2D uOriginal;
        uniform int uMaskShape;
        uniform vec2 uMaskCentre;
        uniform vec2 uMaskSize;
        uniform float uMaskTurn;
        uniform float uMaskFeather;
        uniform float uMaskRadius;
        uniform float uMaskInvert;
        uniform vec2 uSize;
        uniform int uMosaic;
        uniform vec2 uBlock;
        uniform float uStrength;
        varying vec2 vTex;

        // How much of the cover shows at d: 1 inside the mask, fading over the feather.
        float coverage(vec2 d) {
            float aspect = uSize.x / uSize.y;
            float shortSide = min(aspect, 1.0);
            vec2 v = (d - uMaskCentre) * vec2(aspect, 1.0);
            float s = sin(uMaskTurn);
            float c = cos(uMaskTurn);
            vec2 local = vec2(c * v.x + s * v.y, -s * v.x + c * v.y);
            vec2 extent = uMaskSize * vec2(aspect, 1.0) * 0.5;
            float dist;
            if (uMaskShape == 1) {
                float r = min(uMaskRadius * shortSide, min(extent.x, extent.y));
                vec2 q = abs(local) - extent + r;
                dist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
            } else {
                dist = (length(local / max(extent, vec2(1e-5))) - 1.0) * min(extent.x, extent.y);
            }
            float feather = uMaskFeather * shortSide;
            float inside = feather > 0.0
                ? 1.0 - smoothstep(0.0, feather, dist)
                : (dist <= 0.0 ? 1.0 : 0.0);
            return uMaskInvert > 0.5 ? 1.0 - inside : inside;
        }

        void main() {
            vec4 original = texture2D(uOriginal, vTex);
            vec2 at = uMosaic == 1 ? (floor(vTex / uBlock) + 0.5) * uBlock : vTex;
            vec4 c = texture2D(uTex, at);
            float amount = uStrength * coverage(vec2(vTex.x, 1.0 - vTex.y));
            gl_FragColor = mix(original, c, amount);
        }
    """
    }
}
