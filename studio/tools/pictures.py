#!/usr/bin/env python3
"""Place rendered JVM screen pictures beside docs/ref/ui-3-lua-hai-mat.png in one sheet."""

from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont


def main() -> int:
    studio_dir = Path(__file__).resolve().parent.parent
    repo_dir = studio_dir.parent
    pictures_dir = studio_dir / "build" / "pictures"
    ref_path = repo_dir / "docs" / "ref" / "ui-3-lua-hai-mat.png"
    out_path = pictures_dir / "sheet.png"

    if not ref_path.is_file():
        print(f"Missing reference image: {ref_path}", file=sys.stderr)
        return 1

    screens = sorted(
        p for p in pictures_dir.glob("*.png")
        if p.name != "sheet.png"
    )
    if not screens:
        print(f"No screen PNGs found in {pictures_dir}. Run ScreenPictures first.", file=sys.stderr)
        return 1

    panels: list[tuple[str, Image.Image]] = []
    for p in screens:
        panels.append((p.name, Image.open(p).convert("RGB")))
    panels.append(("ref: " + ref_path.name, Image.open(ref_path).convert("RGB")))

    target_h = 1200
    pad = 24
    header_h = 44
    scaled: list[tuple[str, Image.Image]] = []
    for label, img in panels:
        w = max(1, round(img.width * (target_h / img.height)))
        scaled.append((label, img.resize((w, target_h), Image.Resampling.LANCZOS)))

    total_w = pad + sum(img.width + pad for _, img in scaled)
    total_h = pad + header_h + target_h + pad

    sheet = Image.new("RGB", (total_w, total_h), (20, 20, 24))
    draw = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    except OSError:
        font = ImageFont.load_default()

    x = pad
    for label, img in scaled:
        draw.text((x, pad + 8), label, fill=(235, 232, 224), font=font)
        sheet.paste(img, (x, pad + header_h))
        x += img.width + pad

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    print(f"Wrote {out_path} ({sheet.width}x{sheet.height}) with {len(scaled)} panels")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
