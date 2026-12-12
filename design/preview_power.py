"""Preview of the Svitlo widget: hero countdown + 24h timeline."""
import os

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
BG = os.path.join(HERE, "..", "app", "src", "main", "res", "drawable-nodpi")
OUT = os.path.join(HERE, "..", "preview_power.png")
FONTS = os.path.join(os.environ["WINDIR"], "Fonts")

S = 3
CARD_W, CARD_H = 280, 132

LIGHT = "segoeuil.ttf"
REGULAR = "segoeui.ttf"
SEMI = "seguisb.ttf"

OFF = (255, 107, 107)


def dp(v):
    return int(round(v * S))


def f(name, size_dp):
    return ImageFont.truetype(os.path.join(FONTS, name), dp(size_dp))


def draw_timeline(d, x0, x1, y, h, windows, now):
    d.rounded_rectangle([x0, y, x1, y + h], radius=int(h * 0.38), fill=(255, 255, 255, 38))
    for start, end in windows:
        left = x0 + (x1 - x0) * start / 1440
        right = x0 + (x1 - x0) * end / 1440
        d.rounded_rectangle([left, y, right, y + h], radius=int(h * 0.38), fill=OFF + (232,))
    for hour in (6, 12, 18):
        x = x0 + (x1 - x0) * hour / 24
        d.line([x, y - dp(1), x, y + h + dp(1)], fill=(255, 255, 255, 50), width=1)
    xm = x0 + (x1 - x0) * now / 1440
    d.line([xm, y - dp(2.5), xm, y + h + dp(2.5)], fill=(255, 255, 255, 240), width=max(1, dp(1)))
    r = dp(1.6)
    d.ellipse([xm - r, y + h / 2 - r, xm + r, y + h / 2 + r], fill=(255, 255, 255, 255))


def draw(bg_name, accent, state, windows, now):
    img = Image.open(os.path.join(BG, bg_name + ".webp")).convert("RGBA")
    d = ImageDraw.Draw(img)
    pad = dp(16)

    d.text((pad, dp(11)), state["label"], font=f(SEMI, 9.5), fill=(255, 255, 255, 155))
    if state.get("address"):
        d.text((img.width - pad, dp(12)), state["address"], font=f(REGULAR, 9),
               fill=(255, 255, 255, 118), anchor="ra")

    d.text((pad, dp(24)), state["status"], font=f(SEMI, 16), fill=accent + (255,))

    if state.get("countdown"):
        d.text((pad - dp(1), dp(41)), state["countdown"], font=f(LIGHT, 38), fill=(255, 255, 255, 255))
        detail_y = dp(87)
    else:
        detail_y = dp(62)

    if state.get("detail"):
        d.text((pad, detail_y), state["detail"], font=f(REGULAR, 9.5), fill=(255, 255, 255, 165))

    draw_timeline(d, pad, img.width - pad, dp(103), dp(10), windows, now)
    return img


CARDS = [
    ("power_on", (255, 192, 105), dict(
        label="СВІТЛО · 6.2", address="вул. Соборна, 12", status="Є СВІТЛО",
        countdown="1:20", detail="до відключення · 12:00–16:00 · 19:00–24:00"),
     [(720, 960), (1140, 1440)], 940),
    ("power_off", (255, 154, 154), dict(
        label="СВІТЛО · 6.2", address="вул. Соборна, 12", status="НЕМАЄ СВІТЛА",
        countdown="0:45", detail="до включення · 12:00–16:00 · 19:00–24:00"),
     [(720, 960), (1140, 1440)], 830),
    ("power_unknown", (157, 180, 216), dict(
        label="СВІТЛО", address="", status="НЕМАЄ ДАНИХ",
        countdown="", detail="торкнись, щоб налаштувати"),
     [], 640),
]


def main():
    pad = dp(10)
    cw, ch = dp(CARD_W), dp(CARD_H)
    canvas = Image.new("RGB", (cw + pad * 2, pad + (ch + pad) * len(CARDS)), (10, 10, 12))
    for i, (bg, accent, state, windows, now) in enumerate(CARDS):
        card = draw(bg, accent, state, windows, now)
        canvas.paste(card, (pad, pad + i * (ch + pad)), card)
    canvas.save(OUT)
    print("saved", OUT, canvas.size)


if __name__ == "__main__":
    main()
