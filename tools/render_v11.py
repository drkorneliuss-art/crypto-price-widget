import sys
sys.path.insert(0, "tools")
from mock_v11 import *

data = load()
def lbl(img, x, y, t):
    text(img, (x, y), t, font(11, 500, "sans"), (255, 255, 255, 230))

# 1) 1-slot single, large, BTC long position, glass
img, p = canvas(330, 250)
draw_single(img, (p, p, p + dp(330), p + dp(250)), data["BTC"], "glass", pos=(0.05, 46000, True), tier="large")
img.convert("RGB").save("docs/widget_v1.1_1slot.png")

# 2) 5-slot rows, 3x3 approx
rows5 = [dict(t="BTC", pos=(0.05, 46000, True)), dict(t="ETH", pos=(1.0, 1500, False)), dict(t="XRP"),
         dict(t="SOL", pos=(10, 55, True)), dict(t="PAXG", pos=(2, 3600, True))]
img, p = canvas(330, 250)
draw_rows(img, (p, p, p + dp(330), p + dp(250)), rows5, "glass", data=data)
img.convert("RGB").save("docs/widget_v1.1_5slots.png")

# 3) 10-slot full screen
top10 = ["BTC", "ETH", "XRP", "SOL", "BNB", "DOGE", "ADA", "TRX", "LINK", "AVAX"]
rows10 = [dict(t=t, pos=(0.1 if t == "BTC" else None)) if False else dict(t=t) for t in top10]
rows10[0]["pos"] = (0.05, 46000, True)
rows10[3]["pos"] = (5, 62, False)
img, p = canvas(320, 680)
draw_rows(img, (p, p, p + dp(320), p + dp(680)), rows10, "glass", full=True, data=data)
img.convert("RGB").save("docs/widget_v1.1_10slots.png")

# 4) styles: grid 3x2, each single-slot with position, different color/transparency
styles = ["glass", "flat", "outline", "neon", "terminal", "gradient"]
opts = {
    "glass": dict(transparency=0, kind="dark"),
    "flat": dict(transparency=0, kind="light"),
    "outline": dict(transparency=0, kind="dark"),
    "neon": dict(transparency=10, kind="dark"),
    "terminal": dict(transparency=0, kind="dark"),
    "gradient": dict(transparency=20, kind="light"),
}
tints = {"glass": TINTS["midnight"], "gradient": (0x6A, 0x3D, 0x7D), "neon": None}
coins = {"glass": "BTC", "flat": "ETH", "outline": "PAXG", "neon": "SOL", "terminal": "BTC", "gradient": "ETH"}
posmap = {"BTC": (0.05, 46000, True), "ETH": (1.0, 1500, False), "PAXG": (2, 3600, True), "SOL": (10, 55, True)}
imgs = []
for s in styles:
    o = opts[s]
    img, p = canvas(330, 220, o["kind"], pad=12)
    draw_single(img, (p, p, p + dp(330), p + dp(220)), data[coins[s]], s, pos=posmap[coins[s]], tier="large",
                transparency=o["transparency"], tint=tints.get(s))
    lbl(img, dp(12), dp(0) + 0, "")
    out = f"docs/style_{s}.png"
    img.convert("RGB").save(out)
    imgs.append(img)
# grid
cw, ch = imgs[0].size
gap = int(dp(6)); cap = int(dp(26))
G = Image.new("RGBA", (cw * 3 + gap * 4, (ch + cap) * 2 + gap * 3), (20, 20, 24))
for i, (s, im) in enumerate(zip(styles, imgs)):
    r, c = divmod(i, 3)
    x = gap + c * (cw + gap); y = gap + r * (ch + cap + gap)
    G.paste(im.convert("RGB"), (x, y))
    text(G, (x + cw / 2, y + ch + cap / 2), f"{i+1}) «{STYLES[s]['title']}»", font(13, 500, "sans"), (255, 255, 255, 255), anchor="mm")
G.save("docs/styles_grid.png")
print("ok")
