"""Preview of the Svitlo widget (on / off / no data)."""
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


def dp(v):
    return int(round(v * S))


def f(name, size_dp):
    return ImageFont.truetype(os.path.join(FONTS, name), dp(size_dp))


def draw(bg_name, accent, state):
    img = Image.open(os.path.join(BG, bg_name + ".webp")).convert("RGBA")
    d = ImageDraw.Draw(img)
    pad = dp(16)

    d.text((pad, dp(14)), state["label"], font=f(SEMI, 10), fill=(255, 255, 255, 155))
    if state.get("address"):
        d.text((img.width - pad, dp(15)), state["address"], font=f(REGULAR, 9),
               fill=(255, 255, 255, 115), anchor="ra")

    d.text((pad, dp(30)), state["status"], font=f(SEMI, 24), fill=accent + (255,))

    if state.get("countdown"):
        d.text((pad, dp(62)), state["countdown"], font=f(LIGHT, 31), fill=(255, 255, 255, 255))
        d.text((pad + d.textlength(state["countdown"], font=f(LIGHT, 31)) + dp(8), dp(78)),
               state["label2"], font=f(REGULAR, 10), fill=(255, 255, 255, 155))
    else:
        d.text((pad, dp(72)), state["label2"], font=f(REGULAR, 10), fill=(255, 255, 255, 150))

    if state.get("windows"):
        d.text((pad, dp(104)), state["windows"], font=f(REGULAR, 9.5), fill=(255, 255, 255, 140))
    return img


CARDS = [
    ("power_on", (255, 192, 105), dict(
        label="СВІТЛО · 6.2", address="вул. Соборна, 12", status="Є СВІТЛО",
        countdown="1:20", label2="до відключення", windows="12:00–16:00 · 19:00–24:00")),
    ("power_off", (255, 154, 154), dict(
        label="СВІТЛО · 6.2", address="вул. Соборна, 12", status="НЕМАЄ СВІТЛА",
        countdown="0:45", label2="до включення", windows="12:00–16:00 · 19:00–24:00")),
    ("power_unknown", (157, 180, 216), dict(
        label="СВІТЛО", address="", status="НЕМАЄ ДАНИХ",
        countdown="", label2="торкнись, щоб налаштувати", windows="")),
]


def main():
    pad = dp(10)
    cw, ch = dp(CARD_W), dp(CARD_H)
    canvas = Image.new("RGB", (cw + pad * 2, pad + (ch + pad) * len(CARDS)), (10, 10, 12))
    for i, (bg, accent, state) in enumerate(CARDS):
        card = draw(bg, accent, state)
        canvas.paste(card, (pad, pad + i * (ch + pad)), card)
    canvas.save(OUT)
    print("saved", OUT, canvas.size)


if __name__ == "__main__":
    main()
