#!/usr/bin/env python3
"""Place rendered JVM screen pictures beside docs/ref/ui-3-lua-hai-mat.png in comparison sheets."""

from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont


def load_font(size: int = 20) -> ImageFont.ImageFont:
    try:
        return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size)
    except OSError:
        return ImageFont.load_default()


def save_row_sheet(panels: list[tuple[str, Image.Image]], out_path: Path, target_h: int = 800, pad: int = 20) -> None:
    header_h = 36
    scaled: list[tuple[str, Image.Image]] = []
    for label, img in panels:
        w = max(1, round(img.width * (target_h / img.height)))
        scaled.append((label, img.resize((w, target_h), Image.Resampling.LANCZOS)))
    total_w = pad + sum(img.width + pad for _, img in scaled)
    total_h = pad + header_h + target_h + pad
    sheet = Image.new("RGB", (total_w, total_h), (24, 24, 28))
    draw = ImageDraw.Draw(sheet)
    font = load_font(20)
    x = pad
    for label, img in scaled:
        draw.text((x, pad + 6), label, fill=(235, 232, 224), font=font)
        sheet.paste(img, (x, pad + header_h))
        x += img.width + pad
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Wrote {out_path} ({sheet.width}x{sheet.height}) with {len(scaled)} panels")


def crop_ref_panel(ref: Image.Image, index: int) -> Image.Image:
    # ui-3-lua-hai-mat.png has 6 panels (360x800 each) with 20px gap & 20px outer padding
    sx = ref.width / 2300.0
    sy = ref.height / 840.0
    x0 = round((20 + index * 380) * sx)
    y0 = round(20 * sy)
    x1 = round((20 + index * 380 + 360) * sx)
    y1 = round(820 * sy)
    return ref.crop((x0, y0, x1, y1))


def main() -> int:
    studio_dir = Path(__file__).resolve().parent.parent
    repo_dir = studio_dir.parent
    pictures_dir = studio_dir / "build" / "pictures"
    ref_path = repo_dir / "docs" / "ref" / "ui-3-lua-hai-mat.png"

    if not ref_path.is_file():
        print(f"Missing reference image: {ref_path}", file=sys.stderr)
        return 1

    ref = Image.open(ref_path).convert("RGB")
    by_name = {p.name: Image.open(p).convert("RGB") for p in sorted(pictures_dir.glob("*.png")) if not p.name.startswith("sheet")}
    if not by_name:
        print(f"No screen PNGs found in {pictures_dir}. Run ScreenPictures first.", file=sys.stderr)
        return 1

    home_group = [
        ("ref: home", crop_ref_panel(ref, 0)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("home_0.png", "home_1.png", "home_7.png", "home_long.png", "home_320_13.png", "new_effect.png") if n in by_name],
    ]
    save_row_sheet(home_group, pictures_dir / "sheet_home.png", target_h=800)

    flow_group = [
        ("ref: export", crop_ref_panel(ref, 4)),
        ("ref: settings", crop_ref_panel(ref, 5)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("export_idle.png", "export_running.png", "export_done.png", "settings.png") if n in by_name],
    ]
    save_row_sheet(flow_group, pictures_dir / "sheet_flow.png", target_h=800)

    editor_group = [
        ("ref: edit", crop_ref_panel(ref, 1)),
        ("ref: colour", crop_ref_panel(ref, 2)),
        ("ref: effect", crop_ref_panel(ref, 3)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("edit_idle.png", "edit_selected.png", "edit_16_9.png", "edit_panel.png", "effect_idle.png") if n in by_name],
    ]
    if len(editor_group) > 3:
        save_row_sheet(editor_group, pictures_dir / "sheet_editor.png", target_h=800)

    p23_group = [
        ("ref: colour", crop_ref_panel(ref, 2)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("edit_color.png", "edit_volume.png", "edit_speed.png", "edit_chosen.png", "edit_petals_left.png", "edit_petals_right.png", "edit_transition.png") if n in by_name],
    ]
    if len(p23_group) > 1:
        save_row_sheet(p23_group, pictures_dir / "sheet_p23.png", target_h=800)

    p24a_group = [
        ("ref: effect", crop_ref_panel(ref, 3)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("fx_pos.png", "fx_rot.png", "fx_size.png", "fx_opacity.png", "fx_curves.png") if n in by_name],
    ]
    if len(p24a_group) > 1:
        save_row_sheet(p24a_group, pictures_dir / "sheet_p24_a.png", target_h=800)

    p24b_group = [
        ("ref: colour", crop_ref_panel(ref, 2)),
        *[((n.replace(".png", "")), by_name[n]) for n in ("fx_shape.png", "fx_mask.png", "fx_blend.png", "fx_border.png", "fx_text.png", "fx_browser.png", "fx_edit.png", "fx_speed.png") if n in by_name],
    ]
    if len(p24b_group) > 1:
        save_row_sheet(p24b_group, pictures_dir / "sheet_p24_b.png", target_h=800)

    p25_states_group = [
        ("ref: settings", crop_ref_panel(ref, 5)),
        *[(n.replace(".png", ""), by_name[n]) for n in (
            "state_no_permission.png", "state_missing_video.png", "state_unreadable.png",
            "state_storage_full.png", "state_save_failed.png", "state_no_sound.png", "state_damaged.png",
        ) if n in by_name],
    ]
    if len(p25_states_group) > 1:
        save_row_sheet(p25_states_group, pictures_dir / "sheet_p25_states.png", target_h=800)

    p25_scale_group = [
        ("ref: home", crop_ref_panel(ref, 0)),
        ("ref: edit", crop_ref_panel(ref, 1)),
        *[(n.replace(".png", ""), by_name[n]) for n in (
            "scale13_home.png", "scale13_settings.png", "scale13_export.png",
            "scale13_edit.png", "scale13_fx_pos.png", "scale13_fx_browser.png",
        ) if n in by_name],
    ]
    if len(p25_scale_group) > 2:
        save_row_sheet(p25_scale_group, pictures_dir / "sheet_p25_scale.png", target_h=800)

    p25_small_group = [
        ("ref: edit", crop_ref_panel(ref, 1)),
        *[(n.replace(".png", ""), by_name[n]) for n in (
            "small_home_320.png", "home_320_13.png", "small_edit_320.png",
            "small_settings_320_13.png", "small_edit_nav48.png", "landscape_edit.png",
        ) if n in by_name],
    ]
    if len(p25_small_group) > 1:
        save_row_sheet(p25_small_group, pictures_dir / "sheet_p25_small.png", target_h=800)

    # Full overview sheet.png combining reference strip above and rendered panels below
    ref_h = 560
    row_h = 640
    pad = 20
    header_h = 34
    ref_w = round(ref.width * (ref_h / ref.height))
    all_imgs = [(k.replace(".png", ""), v) for k, v in by_name.items()]
    row1 = all_imgs[:5]
    row2 = all_imgs[5:]

    def row_width(items: list[tuple[str, Image.Image]]) -> int:
        return pad + sum(max(1, round(im.width * (row_h / im.height))) + pad for _, im in items)

    total_w = max(ref_w + pad * 2, row_width(row1), row_width(row2))
    total_h = pad + header_h + ref_h + pad + (header_h + row_h + pad) * (2 if row2 else 1)
    overview = Image.new("RGB", (total_w, total_h), (24, 24, 28))
    draw = ImageDraw.Draw(overview)
    font = load_font(20)
    y = pad
    draw.text((pad, y + 4), "ref: ui-3-lua-hai-mat.png", fill=(235, 232, 224), font=font)
    overview.paste(ref.resize((ref_w, ref_h), Image.Resampling.LANCZOS), (pad, y + header_h))
    y += header_h + ref_h + pad
    for group in (row1, row2):
        if not group:
            continue
        x = pad
        for label, im in group:
            w = max(1, round(im.width * (row_h / im.height)))
            draw.text((x, y + 4), label, fill=(235, 232, 224), font=font)
            overview.paste(im.resize((w, row_h), Image.Resampling.LANCZOS), (x, y + header_h))
            x += w + pad
        y += header_h + row_h + pad
    out = pictures_dir / "sheet.png"
    overview.save(out)
    print(f"Wrote {out} ({overview.width}x{overview.height})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
