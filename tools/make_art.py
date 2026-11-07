"""Kapak ve simgeleri tools/cover_source.jpg'den üretir. Çalıştır: python3 tools/make_art.py (Pillow gerekir)"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "app", "src", "main", "res")
SRC = Image.open(os.path.join(HERE, "cover_source.jpg")).convert("RGB")
W, H = SRC.size  # 2048 x 2048

def crop_sq(cx, cy, size):
    h = size // 2
    return SRC.crop((cx - h, cy - h, cx + h, cy + h))

def main():
    os.makedirs(os.path.join(RES, "drawable-nodpi"), exist_ok=True)
    # Kapak: görsel olduğu gibi (yazılı), 1080x1080 JPG
    for old in ("gumus_cover.png", "ic_launcher_foreground.png"):
        p = os.path.join(RES, "drawable-nodpi", old)
        if os.path.exists(p): os.remove(p)
    SRC.resize((1080, 1080), Image.LANCZOS).save(os.path.join(RES, "drawable-nodpi", "gumus_cover.jpg"), quality=88, optimize=True)

    # Adaptive simge arka planı: külçe+ok merkezde, alttaki yazı güvenli alanın dışında kalır
    crop_sq(1030, 790, 1450).resize((512, 512), Image.LANCZOS).save(os.path.join(RES, "drawable-nodpi", "ic_launcher_art.png"), optimize=True)

    # Eski telefonlar (Android 6-7) için kare/yuvarlak PNG: yazısız sıkı kırpma
    base = crop_sq(1030, 760, 1200)
    for name, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        d = os.path.join(RES, "mipmap-" + name); os.makedirs(d, exist_ok=True)
        im = base.resize((px * 4, px * 4), Image.LANCZOS).resize((px, px), Image.LANCZOS).convert("RGBA")
        m = Image.new("L", (px, px), 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, px - 1, px - 1], radius=int(px * 0.22), fill=255)
        sq = Image.new("RGBA", (px, px), (0, 0, 0, 0)); sq.paste(im, (0, 0), m); sq.save(os.path.join(d, "ic_launcher.png"))
        mc = Image.new("L", (px, px), 0); ImageDraw.Draw(mc).ellipse([0, 0, px - 1, px - 1], fill=255)
        rd = Image.new("RGBA", (px, px), (0, 0, 0, 0)); rd.paste(im, (0, 0), mc); rd.save(os.path.join(d, "ic_launcher_round.png"))
    print("ok")

if __name__ == "__main__":
    main()
