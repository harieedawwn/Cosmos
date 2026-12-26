package tech.idct.clipra.core.designsystem.icon

import androidx.annotation.DrawableRes
import tech.idct.clipra.core.designsystem.R

/**
 * The icon set: stroke icons on a 24 grid, drawn from the design snapshots in design/static/.
 * [Coffee], [Globe], [Heart] and [Mail] have no board (the About screen, #284), nor have
 * [CutLeft] and [CutRight] (the editor's quick actions, #293), nor [Cut] and [Paste] (the clip
 * tools, #340), nor [Edit] (the editor's header, #421); they are drawn in the same style.
 * Tint them with [ClipraIcon]. [Logo] keeps its own colours.
 */
object ClipraIcons {
    @DrawableRes val Add = R.drawable.designsystem_ic_add

    @DrawableRes val AlignCenter = R.drawable.designsystem_ic_align_center

    @DrawableRes val AlignLeft = R.drawable.designsystem_ic_align_left

    @DrawableRes val AlignRight = R.drawable.designsystem_ic_align_right

    @DrawableRes val Audio = R.drawable.designsystem_ic_audio

    /** The one way back, in every header. */
    @DrawableRes val Back = R.drawable.designsystem_ic_chevron_left

    @DrawableRes val BeforeAfter = R.drawable.designsystem_ic_before_after

    @DrawableRes val Captions = R.drawable.designsystem_ic_captions

    @DrawableRes val Check = R.drawable.designsystem_ic_check

    @DrawableRes val ChevronDown = R.drawable.designsystem_ic_chevron_down

    @DrawableRes val ChevronLeft = R.drawable.designsystem_ic_chevron_left

    @DrawableRes val ChevronRight = R.drawable.designsystem_ic_chevron_right

    @DrawableRes val Close = R.drawable.designsystem_ic_close

    /** Buy Me a Coffee on the About screen (#284). */
    @DrawableRes val Coffee = R.drawable.designsystem_ic_coffee

    @DrawableRes val Color = R.drawable.designsystem_ic_color

    @DrawableRes val CompareArrows = R.drawable.designsystem_ic_compare_arrows

    @DrawableRes val Copy = R.drawable.designsystem_ic_copy

    @DrawableRes val Crop = R.drawable.designsystem_ic_crop

    /** Cuts the selected clip, to paste it elsewhere (#340). */
    @DrawableRes val Cut = R.drawable.designsystem_ic_cut

    /** Removes the part of a clip before the playhead (#293). */
    @DrawableRes val CutLeft = R.drawable.designsystem_ic_cut_left

    /** Removes the part of a clip after the playhead (#293). */
    @DrawableRes val CutRight = R.drawable.designsystem_ic_cut_right

    @DrawableRes val Cutout = R.drawable.designsystem_ic_cutout

    @DrawableRes val Delete = R.drawable.designsystem_ic_delete

    @DrawableRes val Download = R.drawable.designsystem_ic_download

    @DrawableRes val Duplicate = R.drawable.designsystem_ic_duplicate

    /** After a project's name that a tap renames (#421). */
    @DrawableRes val Edit = R.drawable.designsystem_ic_edit

    @DrawableRes val EditByText = R.drawable.designsystem_ic_edit_by_text

    @DrawableRes val Effects = R.drawable.designsystem_ic_effects

    @DrawableRes val Export = R.drawable.designsystem_ic_export

    /** The sound of a video, taken out as its own clip. */
    @DrawableRes val ExtractSound = R.drawable.designsystem_ic_extract_sound

    /** Picks the chroma key's colour from the picture (Cutout board, #51). */
    @DrawableRes val Eyedropper = R.drawable.designsystem_ic_eyedropper

    @DrawableRes val Face = R.drawable.designsystem_ic_face

    @DrawableRes val Fades = R.drawable.designsystem_ic_fades

    @DrawableRes val FilterCompare = R.drawable.designsystem_ic_filter_compare

    @DrawableRes val Filters = R.drawable.designsystem_ic_filters

    @DrawableRes val Flip = R.drawable.designsystem_ic_flip

    @DrawableRes val Forward = R.drawable.designsystem_ic_forward

    @DrawableRes val Freeze = R.drawable.designsystem_ic_freeze

    /** A website, such as idct.tech on the About screen (#284). */
    @DrawableRes val Globe = R.drawable.designsystem_ic_globe

    @DrawableRes val Grip = R.drawable.designsystem_ic_grip

    /** GitHub Sponsors on the About screen (#284), in its pink. */
    @DrawableRes val Heart = R.drawable.designsystem_ic_heart

    @DrawableRes val Hidden = R.drawable.designsystem_ic_hidden

    @DrawableRes val Image = R.drawable.designsystem_ic_image

    @DrawableRes val Keyframe = R.drawable.designsystem_ic_keyframe

    @DrawableRes val KeyframeAdd = R.drawable.designsystem_ic_keyframe_add

    @DrawableRes val LayerDown = R.drawable.designsystem_ic_layer_down

    @DrawableRes val LayerUp = R.drawable.designsystem_ic_layer_up

    @DrawableRes val Layers = R.drawable.designsystem_ic_layers

    @DrawableRes val Link = R.drawable.designsystem_ic_link

    @DrawableRes val Lock = R.drawable.designsystem_ic_lock

    @DrawableRes val Logo = R.drawable.designsystem_ic_logo

    /** Writing an email, such as a feature or bug report on the About screen (#284). */
    @DrawableRes val Mail = R.drawable.designsystem_ic_mail

    @DrawableRes val Mask = R.drawable.designsystem_ic_mask

    @DrawableRes val MaskNone = R.drawable.designsystem_ic_mask_none

    @DrawableRes val Shape = R.drawable.designsystem_ic_shape

    @DrawableRes val ShapeRectangle = R.drawable.designsystem_ic_shape_rectangle

    @DrawableRes val ShapeRounded = R.drawable.designsystem_ic_shape_rounded

    @DrawableRes val ShapeOval = R.drawable.designsystem_ic_shape_oval

    @DrawableRes val ShapeLine = R.drawable.designsystem_ic_shape_line

    @DrawableRes val Motion = R.drawable.designsystem_ic_motion

    @DrawableRes val Light = R.drawable.designsystem_ic_light

    @DrawableRes val Contrast = R.drawable.designsystem_ic_contrast

    @DrawableRes val Saturation = R.drawable.designsystem_ic_saturation

    @DrawableRes val Warmth = R.drawable.designsystem_ic_warmth

    @DrawableRes val Shadows = R.drawable.designsystem_ic_shadows

    @DrawableRes val Highlights = R.drawable.designsystem_ic_highlights

    @DrawableRes val Tint = R.drawable.designsystem_ic_tint

    @DrawableRes val Vignette = R.drawable.designsystem_ic_vignette

    @DrawableRes val Rescale = R.drawable.designsystem_ic_rescale

    @DrawableRes val Blend = R.drawable.designsystem_ic_blend

    @DrawableRes val MaskOval = R.drawable.designsystem_ic_mask_oval

    @DrawableRes val MaskRectangle = R.drawable.designsystem_ic_mask_rectangle

    @DrawableRes val Merge = R.drawable.designsystem_ic_merge

    @DrawableRes val Microphone = R.drawable.designsystem_ic_microphone

    @DrawableRes val Mosaic = R.drawable.designsystem_ic_mosaic

    @DrawableRes val Music = R.drawable.designsystem_ic_music

    @DrawableRes val Muted = R.drawable.designsystem_ic_muted

    @DrawableRes val Notification = R.drawable.designsystem_ic_notification

    @DrawableRes val OnDevice = R.drawable.designsystem_ic_on_device

    /** Pastes a copied or cut clip at the playhead (#340). */
    @DrawableRes val Paste = R.drawable.designsystem_ic_paste

    @DrawableRes val Pause = R.drawable.designsystem_ic_pause

    @DrawableRes val Play = R.drawable.designsystem_ic_play

    @DrawableRes val Projects = R.drawable.designsystem_ic_projects

    @DrawableRes val Redo = R.drawable.designsystem_ic_redo

    @DrawableRes val Reframe = R.drawable.designsystem_ic_reframe

    @DrawableRes val Replace = R.drawable.designsystem_ic_replace

    @DrawableRes val Reset = R.drawable.designsystem_ic_reset

    @DrawableRes val Reverse = R.drawable.designsystem_ic_reverse

    @DrawableRes val Ripple = R.drawable.designsystem_ic_ripple

    @DrawableRes val Search = R.drawable.designsystem_ic_search

    @DrawableRes val Settings = R.drawable.designsystem_ic_settings

    @DrawableRes val Share = R.drawable.designsystem_ic_share

    @DrawableRes val SkipBack = R.drawable.designsystem_ic_skip_back

    @DrawableRes val SkipForward = R.drawable.designsystem_ic_skip_forward

    @DrawableRes val Snap = R.drawable.designsystem_ic_snap

    /** Cosmos Effect, the mode for layers and motion. */
    @DrawableRes val Sparkle = R.drawable.designsystem_ic_sparkle

    @DrawableRes val Speed = R.drawable.designsystem_ic_speed

    @DrawableRes val Split = R.drawable.designsystem_ic_split

    /** Splits a clip in two at the playhead. */
    @DrawableRes val SplitClip = R.drawable.designsystem_ic_split_clip

    @DrawableRes val Stabilize = R.drawable.designsystem_ic_stabilize

    @DrawableRes val Text = R.drawable.designsystem_ic_text

    /** Colour, as three circles of light. */
    @DrawableRes val ThreeColors = R.drawable.designsystem_ic_three_colors

    @DrawableRes val Transition = R.drawable.designsystem_ic_transition

    @DrawableRes val Translate = R.drawable.designsystem_ic_translate

    @DrawableRes val Undo = R.drawable.designsystem_ic_undo

    @DrawableRes val Unlock = R.drawable.designsystem_ic_unlock

    @DrawableRes val Video = R.drawable.designsystem_ic_video

    @DrawableRes val Visible = R.drawable.designsystem_ic_visible

    @DrawableRes val Voice = R.drawable.designsystem_ic_voice

    @DrawableRes val Volume = R.drawable.designsystem_ic_volume

    @DrawableRes val ZoomIn = R.drawable.designsystem_ic_zoom_in

    @DrawableRes val ZoomOut = R.drawable.designsystem_ic_zoom_out

    /** Every icon with its name, for the debug gallery. */
    val all: List<Pair<String, Int>> = listOf(
        "add" to Add,
        "align_center" to AlignCenter,
        "align_left" to AlignLeft,
        "align_right" to AlignRight,
        "audio" to Audio,
        "back" to Back,
        "before_after" to BeforeAfter,
        "captions" to Captions,
        "check" to Check,
        "chevron_down" to ChevronDown,
        "chevron_left" to ChevronLeft,
        "chevron_right" to ChevronRight,
        "close" to Close,
        "coffee" to Coffee,
        "color" to Color,
        "compare_arrows" to CompareArrows,
        "copy" to Copy,
        "crop" to Crop,
        "cut" to Cut,
        "cut_left" to CutLeft,
        "cut_right" to CutRight,
        "cutout" to Cutout,
        "delete" to Delete,
        "download" to Download,
        "duplicate" to Duplicate,
        "edit" to Edit,
        "edit_by_text" to EditByText,
        "effects" to Effects,
        "export" to Export,
        "extract_sound" to ExtractSound,
        "eyedropper" to Eyedropper,
        "face" to Face,
        "fades" to Fades,
        "filter_compare" to FilterCompare,
        "filters" to Filters,
        "flip" to Flip,
        "forward" to Forward,
        "freeze" to Freeze,
        "globe" to Globe,
        "grip" to Grip,
        "heart" to Heart,
        "hidden" to Hidden,
        "image" to Image,
        "keyframe" to Keyframe,
        "keyframe-add" to KeyframeAdd,
        "layer_down" to LayerDown,
        "layer_up" to LayerUp,
        "layers" to Layers,
        "link" to Link,
        "lock" to Lock,
        "logo" to Logo,
        "mail" to Mail,
        "mask" to Mask,
        "mask_none" to MaskNone,
        "shape" to Shape,
        "shape_rectangle" to ShapeRectangle,
        "shape_rounded" to ShapeRounded,
        "shape_oval" to ShapeOval,
        "shape_line" to ShapeLine,
        "motion" to Motion,
        "light" to Light,
        "contrast" to Contrast,
        "saturation" to Saturation,
        "warmth" to Warmth,
        "shadows" to Shadows,
        "highlights" to Highlights,
        "tint" to Tint,
        "vignette" to Vignette,
        "rescale" to Rescale,
        "blend" to Blend,
        "mask_oval" to MaskOval,
        "mask_rectangle" to MaskRectangle,
        "merge" to Merge,
        "microphone" to Microphone,
        "mosaic" to Mosaic,
        "music" to Music,
        "muted" to Muted,
        "notification" to Notification,
        "on_device" to OnDevice,
        "paste" to Paste,
        "pause" to Pause,
        "play" to Play,
        "projects" to Projects,
        "redo" to Redo,
        "reframe" to Reframe,
        "replace" to Replace,
        "reset" to Reset,
        "reverse" to Reverse,
        "ripple" to Ripple,
        "search" to Search,
        "settings" to Settings,
        "share" to Share,
        "skip_back" to SkipBack,
        "skip_forward" to SkipForward,
        "snap" to Snap,
        "sparkle" to Sparkle,
        "speed" to Speed,
        "split" to Split,
        "split_clip" to SplitClip,
        "stabilize" to Stabilize,
        "text" to Text,
        "three_colors" to ThreeColors,
        "transition" to Transition,
        "translate" to Translate,
        "undo" to Undo,
        "unlock" to Unlock,
        "video" to Video,
        "visible" to Visible,
        "voice" to Voice,
        "volume" to Volume,
        "zoom_in" to ZoomIn,
        "zoom_out" to ZoomOut,
    )
}
