from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SOURCE = Path(r"D:\HuaweiMoveData\Users\31506\Desktop\04be28f0-3e2d-4f4c-bbc5-ee305d050ebf.webp")
OUT = ROOT / "src" / "main" / "resources" / "brand"
OUT.mkdir(parents=True, exist_ok=True)


def rounded_logo(size: int) -> Image.Image:
    source = Image.open(SOURCE).convert("RGBA")
    # 居中取正方形，四角裁成圆角并保留透明通道。
    edge = min(source.size)
    left = (source.width - edge) // 2
    top = (source.height - edge) // 2
    source = source.crop((left, top, left + edge, top + edge))
    mask_size = 1024
    mask = Image.new("L", (mask_size, mask_size), 0)
    draw = ImageDraw.Draw(mask)
    # 源图自带白底圆角，用更大的圆角矩形透明蒙版裁掉白角，保留完整黄色图标主体。
    draw.rounded_rectangle((0, 0, mask_size - 1, mask_size - 1), radius=232, fill=255)
    source = source.resize((mask_size, mask_size), Image.Resampling.LANCZOS)
    source.putalpha(mask)
    return source.resize((size, size), Image.Resampling.LANCZOS)


master = rounded_logo(512)
master.save(OUT / "xiaoyibang-logo.png")
for size in (16, 20, 24, 32, 40, 48, 64, 128):
    rounded_logo(size).save(OUT / f"xiaoyibang-logo-{size}.png")

# Windows 图标文件，供启动器/后续 jpackage 或 exe 使用。
rounded_logo(256).save(
    OUT / "xiaoyibang.ico",
    format="ICO",
    sizes=[(16, 16), (20, 20), (24, 24), (32, 32), (40, 40), (48, 48), (64, 64), (128, 128), (256, 256)],
)
print("brand assets generated in", OUT)
