"""Макеты виджетов v1.1 «Крипто: монета» для README (иллюстрации по разметке, реальные данные Binance)."""
import json, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 3
NOTO = "/usr/share/fonts/truetype/sand-box/google/Noto Sans/NotoSans-VariableFont_wdth,wght.ttf"
MONO = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"
COND = None
import glob
c = glob.glob("/usr/share/fonts/**/RobotoCondensed*VariableFont_wght.ttf", recursive=True)
c = [x for x in c if "Italic" not in x]
if c: COND = c[0]

def dp(v): return v * S

def font(sp, weight=400, family="sans"):
    path = {"sans": NOTO, "mono": MONO, "cond": COND or NOTO}[family]
    f = ImageFont.truetype(path, int(sp * S))
    if path != MONO:
        try: f.set_variation_by_axes([100, weight])
        except Exception: pass
    return f

def ru(v, dec):
    return f"{v:,.{dec}f}".replace(",", "\u00a0").replace(".", ",")

def pct(v):
    sign = "+" if v > 0 else ("−" if v < 0 else "")
    return sign + ru(abs(v), 2) + "%"

def usd_signed(v):
    sign = "+" if v > 0 else ("−" if v < 0 else "")
    return sign + "$" + ru(abs(v), 2)

def price_for(t, v):
    dec = 4 if t == "XRP" else (5 if t in ("DOGE", "TRX", "ADA") else 2)
    return "$" + ru(v, dec)

def blend(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))

def alpha(c, a): return tuple(c[:3]) + (int(255 * max(0, min(1, a))),)

WHITE = (255, 255, 255)

STYLES = {
    "glass":    dict(title="Жидкое стекло", family="sans", bg=(0x10,0x10,0x14), op=0.44, accent=(255,154,77), text=WHITE, sec=(255,255,255), up=(0x7B,0xE3,0xBB), down=(0xFF,0x9B,0xAA), corner=24, shadow=True),
    "flat":     dict(title="Плоский минимализм", family="sans", bg=(0xF4,0xF5,0xF7), op=1.0, accent=(0x4C,0x8D,0xFF), text=(0x14,0x16,0x1A), sec=(0x5B,0x61,0x6B), up=(0x0E,0x9F,0x6E), down=(0xE0,0x24,0x5E), corner=20, shadow=False),
    "outline":  dict(title="Обводка", family="sans", bg=(0,0,0), op=0.0, accent=WHITE, text=WHITE, sec=(255,255,255), up=(0x2E,0xBD,0x85), down=(0xF6,0x46,0x5D), corner=22, shadow=True),
    "neon":     dict(title="Тёмный неон", family="cond", bg=(0x05,0x06,0x0A), op=0.94, accent=(0x00,0xE5,0xFF), text=(0xF4,0xFB,0xFF), sec=(0x9F,0xB3,0xC8), up=(0x39,0xFF,0x88), down=(0xFF,0x3D,0x81), corner=18, shadow=False),
    "terminal": dict(title="Терминал", family="mono", bg=(0,0,0), op=0.92, accent=(0xFF,0xB0,0x00), text=(0x33,0xFF,0x66), sec=(0x1F,0xA8,0x44), up=(0x33,0xFF,0x66), down=(0xFF,0x4D,0x4D), corner=6, shadow=False),
    "gradient": dict(title="Мягкий градиент", family="sans", bg=(0x5B,0x4B,0x8A), op=0.92, accent=(0xFF,0x8F,0xB1), text=WHITE, sec=WHITE, up=(0xB9,0xF6,0xD3), down=(0xFF,0xB3,0xC1), corner=28, shadow=True),
}

TINTS = {
    "purple": (0x2E,0x1A,0x4D), "teal": (0x0B,0x33,0x33), "gold": (0x4A,0x38,0x12),
    "midnight": (0x0E,0x1A,0x3A), "rose": (0x45,0x19,0x2B),
}

class Layer:
    def __init__(self, img): self.img = img
    def __getattr__(self, name):
        def f(*a, **k):
            layer = Image.new("RGBA", self.img.size, (0,0,0,0))
            getattr(ImageDraw.Draw(layer), name)(*a, **k)
            self.img.alpha_composite(layer)
        return f

def gradient(size, stops, diagonal=False):
    w, h = size
    img = Image.new("RGBA", size)
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = ((x / max(1, w - 1)) + (y / max(1, h - 1))) / 2 if diagonal else y / max(1, h - 1)
            for i in range(len(stops) - 1):
                p0, c0 = stops[i]; p1, c1 = stops[i + 1]
                if p0 <= t <= p1:
                    k = (t - p0) / max(1e-6, p1 - p0)
                    px[x, y] = tuple(int(c0[j] + (c1[j] - c0[j]) * k) for j in range(4))
                    break
    return img

def rmask(size, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0]-1, size[1]-1], radius=r, fill=255)
    return m

def paste_masked(img, layer, pos, r):
    m = rmask(layer.size, r)
    a = Image.composite(layer.getchannel("A"), Image.new("L", layer.size, 0), m)
    img.paste(layer, pos, a)

def background(img, box, style, transparency=0, tint=None):
    st = STYLES[style]
    x0, y0, x1, y1 = [int(v) for v in box]
    size = (x1 - x0, y1 - y0)
    k = 1 - transparency / 100
    r = dp(st["corner"])
    bg = tint or st["bg"]
    if style == "glass":
        base = Image.new("RGBA", size, alpha(bg, st["op"] * k))
        g = gradient(size, [(0, alpha(WHITE, 0.18 * k)), (0.5, alpha(WHITE, 0.10 * k)), (1, alpha(WHITE, 0.06 * k))])
        base = Image.alpha_composite(base, g)
        paste_masked(img, base, (x0, y0), r)
        d = Layer(img)
        d.rounded_rectangle([x0+1, y0+1, x1-2, y1-2], radius=r, outline=alpha(WHITE, 0.40 * k), width=int(dp(1)))
    elif style == "flat":
        base = Image.new("RGBA", size, alpha(bg, st["op"] * k))
        paste_masked(img, base, (x0, y0), r)
    elif style == "outline":
        if tint:
            paste_masked(img, Image.new("RGBA", size, alpha(tint, 0.25 * k)), (x0, y0), r)
        d = Layer(img)
        sw = dp(1.5)
        d.rounded_rectangle([x0+sw/2, y0+sw/2, x1-sw/2, y1-sw/2], radius=r, outline=alpha(st["accent"], 0.95 * max(k, 0.35)), width=int(sw))
    elif style == "neon":
        base = Image.new("RGBA", size, alpha(blend(bg, (5,6,10), 0.7) if tint else bg, st["op"] * k))
        paste_masked(img, base, (x0, y0), r)
        glow = Image.new("RGBA", img.size, (0,0,0,0))
        ImageDraw.Draw(glow).rounded_rectangle([x0+dp(2), y0+dp(2), x1-dp(2), y1-dp(2)], radius=r, outline=alpha(st["accent"], 0.5 * max(k, 0.4)), width=int(dp(4)))
        img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(dp(3))))
        d = Layer(img)
        d.rounded_rectangle([x0+dp(2), y0+dp(2), x1-dp(2), y1-dp(2)], radius=r, outline=alpha(st["accent"], 0.9 * max(k, 0.4)), width=int(dp(1.2)))
        d.rectangle([x0+r, y1-dp(2.2), x1-r, y1-dp(1.2)], fill=alpha((0xFF,0x3D,0xF0), 0.6))
    elif style == "terminal":
        paste_masked(img, Image.new("RGBA", size, alpha(bg, st["op"] * k)), (x0, y0), r)
        d = Layer(img)
        d.rounded_rectangle([x0+1, y0+1, x1-2, y1-2], radius=r, outline=alpha(st["text"], 0.6), width=int(dp(1)))
    elif style == "gradient":
        c1 = blend(bg, WHITE, 0.18); c3 = blend(bg, st["accent"], 0.45)
        g = gradient(size, [(0, alpha(c1, st["op"] * k)), (0.55, alpha(bg, st["op"] * k)), (1, alpha(c3, st["op"] * k))], diagonal=True)
        paste_masked(img, g, (x0, y0), r)

def pencil(img, cx, cy, color):
    d = Layer(img)
    L = dp(5)
    d.line([(cx - L, cy + L), (cx + L * 0.7, cy - L * 0.7)], fill=color, width=int(dp(1.6)))
    d.polygon([(cx - L, cy + L), (cx - L * 0.55, cy + L * 0.55), (cx - L * 1.25, cy + L * 1.25)], fill=color)

def text(img, xy, s, f, fill, anchor="lm", shadow=False):
    d = Layer(img)
    if shadow:
        d.text((xy[0], xy[1] + dp(1)), s, font=f, fill=(0, 0, 0, 0x66), anchor=anchor)
    d.text(xy, s, font=f, fill=fill, anchor=anchor)

def spark(img, box, values, up_color, down_color, glow=False):
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = x1 - x0, y1 - y0
    if len(values) < 2 or w < 8 or h < 8: return
    c = up_color if values[-1] >= values[0] else down_color
    pad = dp(2.5)
    mn, mx = min(values), max(values)
    rng = mx - mn if mx > mn else 1
    xs = [pad + i * (w - 2*pad) / (len(values)-1) for i in range(len(values))]
    ys = [pad + (1 - (v - mn) / rng) * (h - 2*pad) for v in values]
    pts = []
    for i in range(len(xs)-1):
        m = (xs[i] + xs[i+1]) / 2
        for kk in range(12):
            t = kk / 12
            x = (1-t)**3*xs[i] + 3*(1-t)**2*t*m + 3*(1-t)*t**2*m + t**3*xs[i+1]
            y = (1-t)**3*ys[i] + 3*(1-t)**2*t*ys[i] + 3*(1-t)*t**2*ys[i+1] + t**3*ys[i+1]
            pts.append((x, y))
    pts.append((xs[-1], ys[-1]))
    layer = Image.new("RGBA", (w, h), (0,0,0,0))
    ld = ImageDraw.Draw(layer)
    fm = Image.new("L", (w, h), 0)
    ImageDraw.Draw(fm).polygon(pts + [(pts[-1][0], h), (pts[0][0], h)], fill=255)
    g = gradient((w, h), [(0, alpha(c, 0.44)), (1, alpha(c, 0))])
    layer.paste(g, (0, 0), fm)
    if glow:
        gl = Image.new("RGBA", (w, h), (0,0,0,0))
        ImageDraw.Draw(gl).line(pts, fill=alpha(c, 0.6), width=int(dp(5)), joint="curve")
        layer.alpha_composite(gl.filter(ImageFilter.GaussianBlur(dp(3))))
    ld.line(pts, fill=alpha(c, 1), width=int(dp(1.6)), joint="curve")
    r = dp(2.2)
    ld.ellipse([xs[-1]-r, ys[-1]-r, xs[-1]+r, ys[-1]+r], fill=alpha(c, 1))
    img.alpha_composite(layer, (x0, y0))

def wallpaper(size, kind="dark"):
    w, h = size
    img = Image.new("RGBA", size)
    d = ImageDraw.Draw(img)
    top, bot = ((0x14,0x1A,0x33),(0x3A,0x1E,0x3C)) if kind == "dark" else ((0xF3,0xE9,0xDC),(0xCF,0xDD,0xF0))
    for y in range(h):
        t = y / h
        d.line([(0, y), (w, y)], fill=tuple(int(top[i] + (bot[i]-top[i]) * t) for i in range(3)) + (255,))
    b = Image.new("RGBA", size, (0,0,0,0)); bd = ImageDraw.Draw(b)
    if kind == "dark":
        bd.ellipse([w*0.5, -h*0.2, w*1.2, h*0.5], fill=(255,122,47,120)); bd.ellipse([-w*0.3, h*0.5, w*0.4, h*1.2], fill=(91,108,255,110))
    else:
        bd.ellipse([w*0.5, -h*0.2, w*1.2, h*0.5], fill=(255,170,120,150)); bd.ellipse([-w*0.3, h*0.5, w*0.4, h*1.2], fill=(140,200,180,150))
    return Image.alpha_composite(img, b.filter(ImageFilter.GaussianBlur(dp(40))))

def load():
    def m(f): return {o["symbol"]: o for o in json.load(open(f))}
    d24, d1, d7 = m("tools/data/d24.json"), m("tools/data/d1h.json"), m("tools/data/d7d.json")
    out = {}
    for s in d24:
        t = s.replace("USDT", "")
        k24 = [float(k[4]) for k in json.load(open(f"tools/data/k24_{t}.json"))] if os.path.exists(f"tools/data/k24_{t}.json") else []
        k7 = [float(k[4]) for k in json.load(open(f"tools/data/k7d_{t}.json"))] if os.path.exists(f"tools/data/k7d_{t}.json") else []
        out[t] = dict(t=t, price=float(d24[s]["lastPrice"]), c24=float(d24[s]["priceChangePercent"]),
                      c1=float(d1[s]["priceChangePercent"]), c7=float(d7[s]["priceChangePercent"]), k24=k24, k7=k7)
    return out

def fit_font(s, max_w, sp, weight, family, min_sp=7):
    d = ImageDraw.Draw(Image.new("RGB", (4, 4)))
    while sp > min_sp:
        f = font(sp, weight, family)
        if d.textlength(s, font=f) <= max_w:
            return f
        sp -= 0.5
    return font(min_sp, weight, family)

def pnl_of(price, pos):
    qty, entry, is_long = pos
    p = (price - entry) * qty if is_long else (entry - price) * qty
    return p, p / (entry * qty) * 100

def draw_single(img, box, a, style, pos=None, label=None, transparency=0, tint=None, tier="large", time="10:15"):
    st = STYLES[style]
    fam = st["family"]
    background(img, box, style, transparency, tint)
    x0, y0, x1, y1 = box
    L = x0 + dp(13); R = x1 - dp(13)
    y = y0 + dp(8)
    # header
    name = a["t"] if a["t"] != "PAXG" else ("Золото · XAU/USD (PAXG)" if (x1-x0)/S >= 220 else "XAU")
    if style == "terminal": name = "> " + name
    text(img, (L, y + dp(13)), name, font(15, 500, fam), alpha(st["text"], 1), shadow=st["shadow"])
    if pos:
        bx = L + dp(8) + ImageDraw.Draw(img).textlength(name, font=font(15, 500, fam))
        b = "LONG" if pos[2] else "SHORT"
        if style == "terminal": b = f"[{b}]"
        f = font(10, 500, fam)
        bw = ImageDraw.Draw(img).textlength(b, font=f) + dp(12)
        d = Layer(img)
        if style not in ("terminal",):
            if style in ("outline", "neon"):
                d.rounded_rectangle([bx, y+dp(4), bx+bw, y+dp(22)], radius=dp(8), outline=alpha(st["accent"], 0.9), width=int(dp(1)))
            else:
                d.rounded_rectangle([bx, y+dp(4), bx+bw, y+dp(22)], radius=dp(8), fill=alpha(st["accent"], 0.28))
        text(img, (bx + bw/2, y + dp(13)), b, f, alpha(st["accent"], 1), anchor="mm")
    if label:
        text(img, (R - dp(30), y + dp(13)), label, font(11, 300, fam), alpha(st["sec"], 0.8), anchor="rm")
    pencil(img, R - dp(8), y + dp(13), alpha(st["sec"], 0.8))
    y += dp(28)
    # price
    pf = font(28, 500, fam) if (x1-x0)/S >= 200 else font(20, 500, fam)
    text(img, (L, y + dp(18)), price_for(a["t"], a["price"]), pf, alpha(st["text"], 1), shadow=st["shadow"])
    # chips right
    f11 = font(11, 500, fam)
    s24 = "24ч " + pct(a["c24"])
    w24 = ImageDraw.Draw(img).textlength(s24, font=f11) + dp(12)
    cy = y + dp(10)
    d = Layer(img)
    col24 = st["up"] if a["c24"] >= 0 else st["down"]
    if style in ("glass", "gradient", "flat"):
        d.rounded_rectangle([R - w24, cy - dp(9), R, cy + dp(9)], radius=dp(9), fill=alpha(col24, 0.30))
        tc = alpha(st["text"], 1)
    elif style in ("outline", "neon"):
        d.rounded_rectangle([R - w24, cy - dp(9), R, cy + dp(9)], radius=dp(8), outline=alpha(col24, 0.8), width=int(dp(1)))
        tc = alpha(col24, 1)
    else:
        tc = alpha(col24, 1)
    text(img, (R - w24/2, cy), s24, f11, tc, anchor="mm")
    s1 = "1ч " + pct(a["c1"])
    if (x1-x0)/S >= 230:
        w1 = ImageDraw.Draw(img).textlength(s1, font=f11)
        text(img, (R - w24 - dp(6), cy), s1, f11, alpha(st["up"] if a["c1"] >= 0 else st["down"], 1), anchor="rm")
    text(img, (R, cy + dp(20)), "7д " + pct(a["c7"]), f11, alpha(st["up"] if a["c7"] >= 0 else st["down"], 1), anchor="rm")
    y += dp(40)
    # pnl
    if pos and tier != "small":
        p, pp = pnl_of(a["price"], pos)
        col = st["up"] if p >= 0 else st["down"]
        text(img, (L, y + dp(9)), "PNL " + usd_signed(p) + " (" + pct(pp) + ")", font(14, 500, fam), alpha(col, 1), shadow=st["shadow"])
        q = pos[0]
        meta = f"вход {price_for(a['t'], pos[1])} · {('%g' % q)} {('XAU' if a['t']=='PAXG' else a['t'])}"
        text(img, (R, y + dp(9)), meta, font(10, 300, fam), alpha(st["sec"], 0.8), anchor="rm")
        y += dp(20)
    # charts
    bottom = y1 - dp(20)
    if tier != "small" and bottom - y > dp(20):
        show7 = tier in ("large", "full")
        gap = dp(8)
        cw = (R - L - (gap if show7 else 0)) / (2 if show7 else 1)
        text(img, (L, y + dp(6)), "график 24ч", font(9, 300, fam), alpha(st["sec"], 0.65))
        spark(img, (L, y + dp(14), L + cw, bottom), a["k24"], st["up"], st["down"], glow=(style == "neon"))
        if show7:
            text(img, (L + cw + gap, y + dp(6)), "график 7д", font(9, 300, fam), alpha(st["sec"], 0.65))
            spark(img, (L + cw + gap, y + dp(14), R, bottom), a["k7"], st["up"], st["down"], glow=(style == "neon"))
    s = f"обновлено {time}"
    if style == "terminal": s = f"[{s}]"
    text(img, (R, y1 - dp(11)), s, font(10, 300, fam), alpha(st["sec"], 0.8), anchor="rm")

def draw_rows(img, box, slots, style, transparency=0, tint=None, full=False, time="10:15", data=None):
    st = STYLES[style]
    fam = st["family"]
    background(img, box, style, transparency, tint)
    x0, y0, x1, y1 = box
    W = (x1 - x0) / S
    L = x0 + dp(12); R = x1 - dp(12)
    n = len(slots)
    show1h = W >= 270
    show7 = W >= 215
    inline = full and W >= 360
    total = 0; npos = 0
    for s in slots:
        if s.get("pos"):
            p, _ = pnl_of(data[s["t"]]["price"], s["pos"]); total += p; npos += 1
    y = y0 + dp(6)
    term = style == "terminal"
    if npos:
        text(img, (L, y + dp(9)), "Итого PNL " + usd_signed(total), font(11, 500, fam), alpha(st["up"] if total >= 0 else st["down"], 1))
    else:
        text(img, (L, y + dp(9)), (f"== КРИПТО [{n}] ==" if term else f"Крипто · {n}"), font(11, 500, fam), alpha(st["sec"], 0.8))
    pencil(img, R - dp(8), y + dp(9), alpha(st["sec"], 0.8))
    y += dp(20)
    # columns geometry
    tickW = dp(58)
    pnlW = dp(92) if W >= 330 else dp(64)
    sparkW = dp(48) if inline else 0
    cols = []
    c1w = dp(50) if show1h else 0
    c24w = dp(52)
    c7w = dp(52) if show7 else 0
    sparkW = dp(48) if inline else 0
    flex = (R - L) - tickW - c1w - c24w - c7w - sparkW
    priceW = flex * 1.5 / 2.8
    pnlW = flex * 1.3 / 2.8
    x = L + tickW
    priceR = x + priceW - dp(4); x = priceR + dp(4)
    c1R = x + c1w; x = c1R
    c24R = x + c24w; x = c24R
    c7R = x + c7w; x = c7R
    pnlR = x + pnlW; x = pnlR
    spL = x
    hf = font(9, 300, fam)
    if n >= 3:
        hc = alpha(st["sec"], 0.65)
        text(img, (priceR - dp(4), y + dp(6)), "Цена", hf, hc, anchor="rm")
        if show1h: text(img, (c1R, y + dp(6)), "1ч", hf, hc, anchor="rm")
        text(img, (c24R, y + dp(6)), "24ч", hf, hc, anchor="rm")
        if show7: text(img, (c7R, y + dp(6)), "7д", hf, hc, anchor="rm")
        text(img, (pnlR, y + dp(6)), "PNL", hf, hc, anchor="rm")
        y += dp(13)
    bottom = y1 - dp(16)
    rh = (bottom - y) / n
    base = 14 if full else (12 if rh/S >= 26 else 11)
    for s in slots:
        a = data[s["t"]]
        ry0, ry1 = y, y + rh
        if style in ("glass", "gradient"):
            d = Layer(img)
            d.rounded_rectangle([x0 + dp(6), ry0 + dp(1), x1 - dp(6), ry1 - dp(1)], radius=dp(12), fill=alpha(WHITE, 0.10), outline=alpha(WHITE, 0.18), width=int(dp(1)))
        cy = (ry0 + ry1) / 2
        t = a["t"] if a["t"] != "PAXG" else "XAU"
        if term: t = "| " + t
        text(img, (L, cy), t, font(base, 500, fam), alpha(st["text"], 1))
        ps = price_for(a["t"], a["price"])
        text(img, (priceR - dp(4), cy), ps, fit_font(ps, priceW - dp(8), base, 400, fam), alpha(st["text"], 1), anchor="rm")
        if show1h:
            t1 = pct(a["c1"]); text(img, (c1R, cy), t1, fit_font(t1, c1w - dp(3), base - 1, 400, fam), alpha(st["up"] if a["c1"] >= 0 else st["down"], 1), anchor="rm")
        t24 = pct(a["c24"]); text(img, (c24R, cy), t24, fit_font(t24, c24w - dp(3), base - 1, 400, fam), alpha(st["up"] if a["c24"] >= 0 else st["down"], 1), anchor="rm")
        if show7:
            t7 = pct(a["c7"]); text(img, (c7R, cy), t7, fit_font(t7, c7w - dp(3), base - 1, 400, fam), alpha(st["up"] if a["c7"] >= 0 else st["down"], 1), anchor="rm")
        if s.get("pos"):
            p, pp = pnl_of(a["price"], s["pos"])
            txt = usd_signed(p) + ((" (" + pct(pp) + ")") if pnlW / S >= 110 else "")
            text(img, (pnlR, cy), txt, fit_font(txt, pnlW - dp(3), base - 1, 400, fam), alpha(st["up"] if p >= 0 else st["down"], 1), anchor="rm")
        else:
            text(img, (pnlR, cy), "—", font(base - 1, 400, fam), alpha(st["sec"], 0.7), anchor="rm")
        if inline:
            spark(img, (spL + dp(4), ry0 + dp(3), R, ry1 - dp(3)), a["k24"], st["up"], st["down"], glow=(style == "neon"))
        y += rh
    s = f"обновлено {time}"
    if term: s = f"[{s}]"
    text(img, (R, y1 - dp(8)), s, font(9, 300, fam), alpha(st["sec"], 0.8), anchor="rm")

def canvas(w_dp, h_dp, kind="dark", pad=16):
    W, H = int(dp(w_dp)), int(dp(h_dp)); p = int(dp(pad))
    return wallpaper((W + 2*p, H + 2*p), kind), p
