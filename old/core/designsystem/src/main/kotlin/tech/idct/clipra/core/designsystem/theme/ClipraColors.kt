package tech.idct.clipra.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Every colour a screen may use. There are three palettes, all from docs/DESIGN.md: the dark bench
 * in orange (Edit) and in violet blue (Effect), and porcelain for home. See [cosmosColors].
 */
@Immutable
data class ClipraColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSunken: Color,
    val timelineBackground: Color,
    val layerHeaderBackground: Color,
    val border: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textSecondaryAlt: Color,
    val textTertiary: Color,
    val textDisabled: Color,
    val accent: Color,
    val accentHover: Color,
    val onAccent: Color,
    val onAccentMuted: Color,
    val accentSelectedBackground: Color,
    val accentSelectedBorder: Color,
    val accentChipBackground: Color,
    val onDeviceBackground: Color,
    val onDeviceText: Color,
    val onDeviceCardBackground: Color,
    val onDeviceCardBorder: Color,
    val onDeviceCardText: Color,
    val danger: Color,
    val cutBand: Color,
    val fillerUnderline: Color,
    val lowConfidenceUnderline: Color,
    val clip: ClipColors,
    val feature: FeatureColors,
    val ad: AdColors,
    val record: RecordColors,
    val support: SupportColors,
    /** The main button of a screen; the accent, except on porcelain where the accent is a link. */
    val button: Color,
    val onButton: Color,
    /** The tools' tray: its base colour under the silk, and a control lying on it. */
    val tray: Color,
    val trayControl: Color,
    /** The chosen one of several options, on every screen; the words on it are [onAccent]. */
    val chosen: Color,
    /** The custom colour swatch (Text board): a colour wheel. */
    val colorWheel: List<Color> = listOf(
        Color(0xFFFF5A36),
        Color(0xFFFFD23F),
        Color(0xFF3BD17A),
        Color(0xFF2FB8FF),
        Color(0xFF7A5AF8),
        Color(0xFFFF4FD8),
        Color(0xFFFF5A36),
    ),
)

/** Timeline clip colours: they tell the content type apart. */
@Immutable
data class ClipColors(
    val text: Color,
    /** Words on a text clip, which is light. */
    val onText: Color,
    val photo: Color,
    val shape: Color,
    val caption: Color,
    val captionText: Color,
    val music: Color,
    val musicWave: Color,
    val voice: Color,
    val voiceWave: Color,
    val adjustmentStripeA: Color,
    val adjustmentStripeB: Color,
    val adjustmentBorder: Color,
    val textCardBorder: Color,
    val beatMarker: Color,
)

/** Icon colours of the quick actions on Home (Main board): one per feature. */
@Immutable
data class FeatureColors(val captions: Color, val text: Color, val mosaic: Color)

/** The ad slots: black, with a light "Ad" badge. */
@Immutable
data class AdColors(val background: Color, val badgeBackground: Color, val badgeText: Color)

/** Recording a voiceover (TabletAudio board): the red Record button and its dot. */
@Immutable
data class RecordColors(val background: Color, val border: Color, val text: Color, val dot: Color)

/**
 * The support buttons on the About screen (#284), in their services' own colours, as in
 * ReelsMagician: Buy Me a Coffee's yellow, and GitHub's dark button with the Sponsors pink heart.
 */
@Immutable
data class SupportColors(
    val coffee: Color,
    val onCoffee: Color,
    val sponsor: Color,
    val sponsorBorder: Color,
    val onSponsor: Color,
    val sponsorHeart: Color,
)

/** The bench in orange: cutting, sound, words, colour. */
val EditColors = ClipraColors(
    background = Color(0xFF131214),
    surface = Color(0xFF1F1D20),
    surfaceRaised = Color(0xFF2A2729),
    surfaceSunken = Color(0xFF18161A),
    timelineBackground = Color(0xFF1A181B),
    layerHeaderBackground = Color(0xFF1C1A1D),
    border = Color(0xFF332F32),
    borderSubtle = Color(0xFF262326),
    borderStrong = Color(0xFF4A4548),
    textPrimary = Color(0xFFF6F3F4),
    textSecondary = Color(0xFFB9B2B6),
    textSecondaryAlt = Color(0xFFC6C0C3),
    textTertiary = Color(0xFF9D959A),
    textDisabled = Color(0xFF6F686C),
    accent = Color(0xFFFF8A2B),
    accentHover = Color(0xFFFFA65C),
    onAccent = Color(0xFF2A0F00),
    // Secondary text on the accent, such as the New project card's line on Home.
    onAccentMuted = Color(0xFF4A2208),
    accentSelectedBackground = Color(0xFF2C221D),
    accentSelectedBorder = Color(0xFF7A4A24),
    accentChipBackground = Color(0xFF2C221D),
    onDeviceBackground = Color(0xFF1F2A1F),
    onDeviceText = Color(0xFF8FE388),
    onDeviceCardBackground = Color(0xFF131A13),
    onDeviceCardBorder = Color(0xFF22331F),
    onDeviceCardText = Color(0xFFB4C4B0),
    danger = Color(0xFFFF8A70),
    // rgba(255, 90, 54, 0.2)
    cutBand = Color(0x33FF5A36),
    fillerUnderline = Color(0xFFFFB547),
    lowConfidenceUnderline = Color(0xFFFF9A6B),
    clip = ClipColors(
        text = Color(0xFFFFD9B0),
        onText = Color(0xFF2A0F00),
        photo = Color(0xFF5B45C4),
        shape = Color(0xFFFFDB8C),
        caption = Color(0xFF1F4FC2),
        captionText = Color(0xFF7FA6FF),
        music = Color(0xFF143A37),
        musicWave = Color(0xFF5FD0C2),
        voice = Color(0xFF5A2238),
        voiceWave = Color(0xFFFF9CC2),
        adjustmentStripeA = Color(0xFF3A3552),
        adjustmentStripeB = Color(0xFF2E2A40),
        adjustmentBorder = Color(0xFF6E5FA8),
        textCardBorder = Color(0xFF3A3A40),
        beatMarker = Color(0xF2FFB26B),
    ),
    feature = FeatureColors(
        captions = Color(0xFF7FA6FF),
        text = Color(0xFFFF9A6B),
        mosaic = Color(0xFFB9A6FF),
    ),
    ad = AdColors(
        background = Color(0xFF000000),
        badgeBackground = Color(0xFFF4F3EF),
        badgeText = Color(0xFF000000),
    ),
    record = RecordColors(
        background = Color(0xFF3A1414),
        border = Color(0xFF6B2424),
        text = Color(0xFFFFB4A8),
        dot = Color(0xFFFF5A4A),
    ),
    support = SupportColors(
        coffee = Color(0xFFFFDD00),
        onCoffee = Color(0xFF0D0C22),
        sponsor = Color(0xFF21262D),
        sponsorBorder = Color(0xFF3D444D),
        onSponsor = Color(0xFFF0F6FC),
        sponsorHeart = Color(0xFFDB61A2),
    ),
    button = Color(0xFFFF8A2B),
    onButton = Color(0xFF2A0F00),
    tray = Color(0xFF1D1512),
    trayControl = Color(0xFF2C221D),
    chosen = Color(0xFFFF8A2B),
)

/** The same bench in violet blue: layers and motion. */
val EffectColors = EditColors.copy(
    background = Color(0xFF0F0F17),
    surface = Color(0xFF1B1B29),
    surfaceRaised = Color(0xFF25253A),
    surfaceSunken = Color(0xFF14141F),
    timelineBackground = Color(0xFF171722),
    layerHeaderBackground = Color(0xFF191926),
    border = Color(0xFF2E2E45),
    borderSubtle = Color(0xFF212131),
    borderStrong = Color(0xFF454566),
    accent = Color(0xFF7F8BFF),
    accentHover = Color(0xFFA0A9FF),
    onAccent = Color(0xFF0B0A2A),
    onAccentMuted = Color(0xFF1D1C4A),
    accentSelectedBackground = Color(0xFF1C1B38),
    accentSelectedBorder = Color(0xFF4A4F9E),
    accentChipBackground = Color(0xFF1C1B38),
    clip = EditColors.clip.copy(
        text = Color(0xFFD7DCFF),
        onText = Color(0xFF0B0A2A),
        beatMarker = Color(0xF2A0A9FF),
    ),
    button = Color(0xFF7F8BFF),
    onButton = Color(0xFF0B0A2A),
    tray = Color(0xFF151428),
    trayControl = Color(0xFF25244A),
    chosen = Color(0xFF7F8BFF),
)

/** Home and what opens from it. Text on it is ink; the accent is the colour of a link. */
val PorcelainColors = EditColors.copy(
    background = Color(0xFFFDF8F3),
    surface = Color(0xFFF7EFE8),
    surfaceRaised = Color(0xFFF1E7E0),
    surfaceSunken = Color(0xFFF7EFE8),
    border = Color(0xFFE6D9D0),
    borderSubtle = Color(0xFFEFE5DD),
    borderStrong = Color(0xFFCDBBB0),
    textPrimary = Color(0xFF251A21),
    textSecondary = Color(0xFF6F5E67),
    textSecondaryAlt = Color(0xFF5E4E57),
    textTertiary = Color(0xFF75646D),
    textDisabled = Color(0xFFA89AA1),
    accent = Color(0xFF9A3C00),
    accentHover = Color(0xFFB84A05),
    onAccent = Color(0xFFFFF8F2),
    onAccentMuted = Color(0xFFFFE3CC),
    accentSelectedBackground = Color(0xFFFFEBDA),
    accentSelectedBorder = Color(0xFFE0A878),
    accentChipBackground = Color(0xFFFFEBDA),
    onDeviceBackground = Color(0xFFE3F0DF),
    onDeviceText = Color(0xFF2B6325),
    onDeviceCardBackground = Color(0xFFEFF6EC),
    onDeviceCardBorder = Color(0xFFD3E4CD),
    onDeviceCardText = Color(0xFF465A42),
    danger = Color(0xFFB3261E),
    chosen = Color(0xFF3A1B0A),
)

/** The palette for [mode], or porcelain's. */
fun cosmosColors(mode: CosmosMode, porcelain: Boolean): ClipraColors = when {
    porcelain -> PorcelainColors
    mode == CosmosMode.Effect -> Accents.effectColors
    else -> Accents.editColors
}
