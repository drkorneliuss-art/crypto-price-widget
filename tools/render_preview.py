"""Рендер превью виджета (Liquid Glass) в том же стиле, что и разметка widget_crypto.xml.
Использует реальные данные Binance, сохранённые в tools/*.json."""
import json, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 3  # px на dp
FONT = "/usr/share/fonts/truetype/sand-box/google/Noto Sans/NotoSans-VariableFont_wdth,wght.ttf"

def font(sp, weight=400):
    f = ImageFont.truetype(FONT, int(sp * S))
    try:
        f.set_variation_by_axes([100, weight])
    except Exception:
        pass
    return f

def dp(v): return int(round(v * S))

def ru_num(v, dec):
    s = f"{v:,.{dec}f}"
    return s.replace(",", "\u00a0").replace(".", ",")

def pct(v):
    sign = "+" if v > 0 else ("−" if v < 0 else "")
    return sign + ru_num(abs(v), 2) + "%"

GREEN = (0x2E, 0xBD, 0x85)
RED = (0xF6, 0x46, 0x5D)

def vgrad(size, top, bottom):
    w, h = size
    img = Image.new("RGBA", size)
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / max(1, h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(4))
        d.line([(0, y), (w, y)], fill=c)
    return img

def rounded_mask(size, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius=r, fill=255)
    return m

def glass_card(img, box, r, border_top=(255, 255, 255, 0x73), border_bottom=(255, 255, 255, 0x0D)):
    x0, y0, x1, y1 = box
    size = (x1 - x0, y1 - y0)
    # кромка
    border = vgrad(size, border_top, border_bottom)
    img.paste(border, (x0, y0), Image.composite(border.getchannel("A"), Image.new("L", size, 0), rounded_mask(size, r)))
    inner = (x0 + dp(1), y0 + dp(1), x1 - dp(1), y1 - dp(1))
    isize = (inner[2] - inner[0], inner[3] - inner[1])
    base = Image.new("RGBA", isize, (0x10, 0x10, 0x14, 0x70))
    grad = vgrad(isize, (255, 255, 255, 0x2E), (255, 255, 255, 0x0F))
    base = Image.alpha_composite(base, grad)
    img.paste(base, inner[:2], Image.composite(base.getchannel("A"), Image.new("L", isize, 0), rounded_mask(isize, max(1, r - dp(1)))))

def pill(img, box, r=14):
    x0, y0, x1, y1 = box
    size = (x1 - x0, y1 - y0)
    border = vgrad(size, (255, 255, 255, 0x40), (255, 255, 255, 0x0D))
    img.paste(border, (x0, y0), Image.composite(border.getchannel("A"), Image.new("L", size, 0), rounded_mask(size, dp(r))))
    inner = (x0 + dp(1), y0 + dp(1), x1 - dp(1), y1 - dp(1))
    isize = (inner[2] - inner[0], inner[3] - inner[1])
    fill = vgrad(isize, (255, 255, 255, 0x24), (255, 255, 255, 0x0A))
    img.paste(fill, inner[:2], Image.composite(fill.getchannel("A"), Image.new("L", isize, 0), rounded_mask(isize, dp(r - 1))))

def chip(img, box, up):
    x0, y0, x1, y1 = box
    size = (x1 - x0, y1 - y0)
    c = GREEN if up else RED
    g = vgrad(size, c + (0x66,), c + (0x33,))
    img.paste(g, (x0, y0), Image.composite(g.getchannel("A"), Image.new("L", size, 0), rounded_mask(size, dp(9))))
    ImageDraw.Draw(img).rounded_rectangle([x0, y0, x1 - 1, y1 - 1], radius=dp(9), outline=c + (0x4D,), width=dp(1))

def spark(img, box, values):
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = x1 - x0, y1 - y0
    if len(values) < 2 or w < 4: return
    up = values[-1] >= values[0]
    c = GREEN if up else RED
    pad = 2.5 * S
    mn, mx = min(values), max(values)
    rng = mx - mn if mx > mn else 1
    xs = [pad + i * (w - 2 * pad) / (len(values) - 1) for i in range(len(values))]
    ys = [pad + (1 - (v - mn) / rng) * (h - 2 * pad) for v in values]
    # сглаживание как cubicTo в приложении
    pts = []
    for i in range(len(xs) - 1):
        mxp = (xs[i] + xs[i + 1]) / 2
        for k in range(12):
            t = k / 12
            x = (1 - t) ** 3 * xs[i] + 3 * (1 - t) ** 2 * t * mxp + 3 * (1 - t) * t ** 2 * mxp + t ** 3 * xs[i + 1]
            y = (1 - t) ** 3 * ys[i] + 3 * (1 - t) ** 2 * t * ys[i] + 3 * (1 - t) * t ** 2 * ys[i + 1] + t ** 3 * ys[i + 1]
            pts.append((x, y))
    pts.append((xs[-1], ys[-1]))
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    poly = pts + [(pts[-1][0], h), (pts[0][0], h)]
    fillmask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(fillmask).polygon(poly, fill=255)
    grad = Image.new("RGBA", (w, h))
    gd = ImageDraw.Draw(grad)
    for y in range(h):
        a = int(0x70 * (1 - y / h))
        gd.line([(0, y), (w, y)], fill=c + (a,))
    layer.paste(grad, (0, 0), fillmask)
    ld.line(pts, fill=c + (255,), width=int(1.6 * S), joint="curve")
    r = 3.6 * S
    ld.ellipse([xs[-1] - r, ys[-1] - r, xs[-1] + r, ys[-1] + r], fill=c + (0x55,))
    r = 2.0 * S
    ld.ellipse([xs[-1] - r, ys[-1] - r, xs[-1] + r, ys[-1] + r], fill=c + (255,))
    img.alpha_composite(layer, (x0, y0))

def text(d, xy, s, f, fill=(255, 255, 255, 255), anchor="lm", shadow=True):
    if shadow:
        d.text((xy[0], xy[1] + dp(1)), s, font=f, fill=(0, 0, 0, 0x66), anchor=anchor)
    d.text(xy, s, font=f, fill=fill, anchor=anchor)

def wallpaper(size, kind="dark"):
    w, h = size
    img = Image.new("RGBA", size)
    d = ImageDraw.Draw(img)
    if kind == "dark":
        top, bot = (0x14, 0x1A, 0x33), (0x3A, 0x1E, 0x3C)
    else:
        top, bot = (0xF3, 0xE9, 0xDC), (0xCF, 0xDD, 0xF0)
    for y in range(h):
        t = y / h
        d.line([(0, y), (w, y)], fill=tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)) + (255,))
    blobs = Image.new("RGBA", size, (0, 0, 0, 0))
    bd = ImageDraw.Draw(blobs)
    if kind == "dark":
        bd.ellipse([w * 0.5, -h * 0.2, w * 1.2, h * 0.5], fill=(255, 122, 47, 120))
        bd.ellipse([-w * 0.3, h * 0.5, w * 0.4, h * 1.2], fill=(91, 108, 255, 110))
    else:
        bd.ellipse([w * 0.5, -h * 0.2, w * 1.2, h * 0.5], fill=(255, 170, 120, 150))
        bd.ellipse([-w * 0.3, h * 0.5, w * 0.4, h * 1.2], fill=(140, 200, 180, 150))
    blobs = blobs.filter(ImageFilter.GaussianBlur(dp(40)))
    return Image.alpha_composite(img, blobs)

def load():
    t = {o["symbol"]: o for o in json.load(open("tools/tickers.json"))}
    coins = []
    for c, dec in [("BTC", 2), ("ETH", 2), ("XRP", 4), ("SOL", 2)]:
        o = t[c + "USDT"]
        k24 = [float(k[4]) for k in json.load(open(f"tools/k24_{c}.json"))]
        k7 = [float(k[4]) for k in json.load(open(f"tools/k7d_{c}.json"))]
        coins.append(dict(t=c, dec=dec, price=float(o["lastPrice"]), chg=float(o["priceChangePercent"]), k24=k24, k7=k7))
    return coins

def draw_widget(img, box, coins, positions=None, time_str="10:15", show7d=True, show24h=True):
    x0, y0, x1, y1 = box
    glass_card(img, box, dp(24))
    d = ImageDraw.Draw(img)
    W = (x1 - x0) / S
    H = (y1 - y0) / S
    L = x0 + dp(1 + 8); R = x1 - dp(1 + 8)
    top = y0 + dp(1 + 6)
    header_h = dp(16)
    footer_h = dp(18)
    # колонки: padding строки 8 слева, 4 справа
    rowL = L; rowR = R
    tx = rowL + dp(8)
    col_ticker_w = dp(36)
    priceL = tx + col_ticker_w
    pctW = dp(62)
    innerR = rowR - dp(4)
    priceR = priceL + dp(98)
    rest = innerR - priceR - pctW - dp(6)
    cols = (1.1 if show24h else 0) + (1.1 if show7d else 0)
    unit = rest / cols if cols else 0
    pctL = priceR + dp(3); pctR = pctL + pctW
    c24L = pctR + dp(3) + dp(2)
    if show7d and show24h:
        c24R = c24L + unit * 1.1 - dp(4)
        c7L = c24R + dp(4)
        c7R = innerR
    elif show24h:
        c24R = innerR; c7L = c7R = None
    else:
        c24L = c24R = None; c7L = c7R = None
    sec = (204, 204, 204, 255)
    hy = top + header_h / 2
    text(d, (tx, hy), "КРИПТО", font(9, 500), (255, 255, 255, 0xCC))
    text(d, ((pctL + pctR) / 2, hy), "24ч %", font(9), (255, 255, 255, 0xCC), anchor="mm", shadow=False)
    if show24h:
        text(d, ((c24L + c24R) / 2, hy), "24ч", font(9), (255, 255, 255, 0xCC), anchor="mm", shadow=False)
    if show7d:
        text(d, ((c7L + c7R) / 2, hy), "7д", font(9), (255, 255, 255, 0xCC), anchor="mm", shadow=False)
    rows_top = top + header_h
    rows_bot = y1 - dp(1 + 5) - footer_h
    rh = (rows_bot - rows_top) / 4
    total = 0.0; npos = 0
    for i, c in enumerate(coins):
        ry0 = rows_top + i * rh + dp(2)
        ry1 = rows_top + (i + 1) * rh - dp(2)
        pill(img, (rowL, int(ry0), rowR, int(ry1)))
        d = ImageDraw.Draw(img)
        cy = (ry0 + ry1) / 2
        pos = positions.get(c["t"]) if positions else None
        if pos:
            qty, entry, is_long = pos
            pnl = (c["price"] - entry) * qty if is_long else (entry - c["price"]) * qty
            ppct = pnl / (entry * qty) * 100
            total += pnl; npos += 1
            text(d, (tx, cy - dp(8)), c["t"], font(13, 500))
            text(d, (priceL, cy - dp(8)), "$" + ru_num(c["price"], c["dec"]), font(14, 500))
            sign = "+" if pnl > 0 else ("−" if pnl < 0 else "")
            s = f"PNL {sign}${ru_num(abs(pnl), 2)} ({pct(ppct)})"
            col = (0x7B, 0xE3, 0xBB, 255) if pnl >= 0 else (0xFF, 0x9B, 0xAA, 255)
            text(d, (priceL, cy + dp(9)), s, font(9), col)
        else:
            text(d, (tx, cy), c["t"], font(13, 500))
            text(d, (priceL, cy), "$" + ru_num(c["price"], c["dec"]), font(14, 500))
        ch = dp(18)
        chip(img, (int(pctL), int(cy - ch / 2), int(pctR), int(cy + ch / 2)), c["chg"] >= 0)
        d = ImageDraw.Draw(img)
        text(d, ((pctL + pctR) / 2, cy), pct(c["chg"]), font(11, 500), anchor="mm", shadow=False)
        if show24h:
            spark(img, (c24L, ry0 + dp(4), c24R, ry1 - dp(4)), c["k24"])
        if show7d:
            spark(img, (c7L, ry0 + dp(4), c7R, ry1 - dp(4)), c["k7"])
    fy = rows_bot + footer_h / 2
    d = ImageDraw.Draw(img)
    st = f"обновлено {time_str}"
    text(d, (rowR - dp(4), fy), st, font(10, 300), (255, 255, 255, 0xCC), anchor="rm", shadow=False)
    if npos:
        sign = "+" if total > 0 else ("−" if total < 0 else "")
        col = (0x7B, 0xE3, 0xBB, 255) if total >= 0 else (0xFF, 0x9B, 0xAA, 255)
        text(d, (rowL + dp(6), fy), f"Итого PNL {sign}${ru_num(abs(total), 2)}", font(11, 500), col)

def main():
    coins = load()
    out = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/drawable-nodpi/widget_preview.png"
    import os; os.makedirs(os.path.dirname(out), exist_ok=True)
    W, H = dp(330), dp(250)
    pad = dp(10)
    img = wallpaper((W + 2 * pad, H + 2 * pad), "dark")
    draw_widget(img, (pad, pad, pad + W, pad + H), coins)
    img.save(out)
    print("saved", out)

if __name__ == "__main__":
    main()
