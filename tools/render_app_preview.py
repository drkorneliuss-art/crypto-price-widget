"""Макет экрана приложения «Крипто Виджет» (Liquid Glass) для README.
Это иллюстрация по разметке activity_main.xml, а не снимок с устройства."""
import sys, os
sys.path.insert(0, os.path.dirname(__file__))
import render_preview as rp
from PIL import Image, ImageDraw, ImageFilter

class Draw:
    """ImageDraw с корректным альфа-смешиванием (через отдельный слой)."""
    def __init__(self, img):
        self.img = img
    def __getattr__(self, name):
        def f(*a, **k):
            layer = Image.new("RGBA", self.img.size, (0,0,0,0))
            getattr(ImageDraw.Draw(layer), name)(*a, **k)
            self.img.alpha_composite(layer)
        return f


S = rp.S
dp = rp.dp

def blobs_bg(size):
    w, h = size
    img = Image.new("RGBA", size, (0x0B, 0x0C, 0x12, 255))
    b = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(b)
    d.ellipse([-w*0.3, -h*0.05, w*0.7, h*0.28], fill=(255, 122, 47, 170))
    d.ellipse([w*0.45, h*0.12, w*1.4, h*0.45], fill=(91, 108, 255, 150))
    d.ellipse([-w*0.4, h*0.45, w*0.6, h*0.8], fill=(46, 189, 133, 130))
    d.ellipse([w*0.4, h*0.7, w*1.4, h*1.05], fill=(180, 76, 255, 140))
    b = b.filter(ImageFilter.GaussianBlur(dp(45)))
    return Image.alpha_composite(img, b)

def glass(img, box, r=24, dark=0x59):
    x0, y0, x1, y1 = [int(v) for v in box]
    size = (x1-x0, y1-y0)
    border = rp.vgrad(size, (255,255,255,0x66), (255,255,255,0x14))
    m = rp.rounded_mask(size, dp(r))
    img.paste(border, (x0,y0), Image.composite(border.getchannel("A"), Image.new("L", size, 0), m))
    inner = (x0+dp(1), y0+dp(1), x1-dp(1), y1-dp(1)); isize=(inner[2]-inner[0], inner[3]-inner[1])
    base = Image.new("RGBA", isize, (0x14,0x16,0x20,dark))
    base = Image.alpha_composite(base, rp.vgrad(isize, (255,255,255,0x2E), (255,255,255,0x0A)))
    m2 = rp.rounded_mask(isize, dp(r-1))
    img.paste(base, inner[:2], Image.composite(base.getchannel("A"), Image.new("L", isize, 0), m2))

def button(img, box, label, accent=False):
    x0,y0,x1,y1 = [int(v) for v in box]; size=(x1-x0,y1-y0)
    if accent:
        g = rp.vgrad(size, (255,106,43,255), (255,162,77,255))
    else:
        g = rp.vgrad(size, (255,255,255,0x4D), (255,255,255,0x1F))
    m = rp.rounded_mask(size, dp(16))
    img.paste(g, (x0,y0), Image.composite(g.getchannel("A"), Image.new("L", size, 0), m))
    d = Draw(img)
    d.rounded_rectangle([x0,y0,x1-1,y1-1], radius=dp(16), outline=(255,255,255,0x66), width=dp(1))
    rp.text(d, ((x0+x1)/2,(y0+y1)/2), label, rp.font(15,500), anchor="mm", shadow=False)

def segments(img, box, labels, selected):
    x0,y0,x1,y1 = [int(v) for v in box]
    d = Draw(img)
    d.rounded_rectangle([x0,y0,x1-1,y1-1], radius=dp(14), fill=(255,255,255,0x1F), outline=(255,255,255,0x33), width=dp(1))
    n = len(labels); p = dp(3)
    w = (x1-x0-2*p)/n
    for i,l in enumerate(labels):
        sx0 = x0+p+i*w; sx1 = sx0+w
        if i == selected:
            d.rounded_rectangle([sx0,y0+p,sx1,y1-p], radius=dp(12), fill=(255,255,255,0x59), outline=(255,255,255,0x80), width=dp(1))
        rp.text(d, ((sx0+sx1)/2,(y0+y1)/2), l, rp.font(13,500), anchor="mm", shadow=False)

def wrap(d, text, f, maxw):
    words = text.split(); lines=[]; cur=""
    for wd in words:
        t = (cur+" "+wd).strip()
        if f.getlength(t) <= maxw: cur = t
        else: lines.append(cur); cur = wd
    if cur: lines.append(cur)
    return lines

def main():
    coins = rp.load()
    W = dp(390); H = dp(1180)
    img = blobs_bg((W, H))
    # размытие фона (как RenderEffect на Android 12+)
    img = img.filter(ImageFilter.GaussianBlur(dp(6)))
    d = Draw(img)
    x = dp(16); r = W - dp(16)
    y = dp(44)
    rp.text(d, (x, y+dp(18)), "Крипто Виджет", rp.font(30,300), shadow=False)
    y += dp(44)
    rp.text(d, (x, y+dp(8)), "BTC · ETH · XRP · SOL — цены Binance на главном экране", rp.font(14), (217,217,217,255), shadow=False)
    y += dp(34)
    rp.text(d, (x, y+dp(10)), "Предпросмотр виджета", rp.font(17,500))
    y += dp(30)
    ph = dp(270)
    pos = {"BTC": (0.02, 45000.0, True), "SOL": (10.0, 62.0, False)}
    rp.draw_widget(img, (x, y, r, y+ph), coins, positions=pos, time_str="10:15")
    y += ph + dp(10)
    button(img, (x, y, r, y+dp(48)), "Обновить сейчас")
    y += dp(48) + dp(16)
    # интервал
    ch = dp(190)
    glass(img, (x, y, r, y+ch))
    d = Draw(img)
    rp.text(d, (x+dp(16), y+dp(28)), "Интервал обновления", rp.font(17,500))
    rp.text(d, (x+dp(16), y+dp(54)), "Как часто обновлять цены, PNL и графики. Изменение применяется сразу.", rp.font(13), (217,217,217,255), shadow=False)
    segments(img, (x+dp(16), y+dp(76), r-dp(16), y+dp(122)), ["30 сек","1 мин","2 мин","5 мин","10 мин"], 1)
    rp.text(d, (x+dp(16), y+dp(146)), "Сейчас: каждые 1 мин. Графики 24ч обновляются на каждом", rp.font(12), (217,217,217,255), shadow=False)
    rp.text(d, (x+dp(16), y+dp(164)), "тике, 7д — не чаще раза в 5 минут.", rp.font(12), (217,217,217,255), shadow=False)
    y += ch + dp(16)
    # PNL
    ch = dp(470)
    glass(img, (x, y, r, y+ch))
    d = Draw(img)
    rp.text(d, (x+dp(16), y+dp(28)), "PNL по позициям", rp.font(17,500))
    desc = "Для каждой монеты укажите количество, цену входа в $ и направление (Long/Short), затем включите «Позиция открыта». Можно писать дробную часть через точку или запятую. Данные хранятся только на телефоне."
    yy = y+dp(52)
    for line in wrap(d, desc, rp.font(13), r-x-dp(32)):
        rp.text(d, (x+dp(16), yy), line, rp.font(13), (217,217,217,255), shadow=False); yy += dp(19)
    yy += dp(6)
    cards = [("BTC", True, "0.02", "45000", True, "PNL +$50,02 (+5,56%)"),
             ("ETH", False, "", "", True, ""),
             ("SOL", True, "10", "62", False, "PNL +$26,20 (+4,23%)")]
    for t, opened, qty, entry, is_long, pnl in cards:
        cyy = yy; chh = dp(118)
        rp.pill(img, (x+dp(16), cyy, r-dp(16), cyy+chh))
        d = Draw(img)
        rp.text(d, (x+dp(28), cyy+dp(20)), t, rp.font(16,500))
        rp.text(d, (r-dp(84), cyy+dp(20)), "Позиция открыта", rp.font(12), (217,217,217,255), anchor="rm", shadow=False)
        # switch
        sw0 = r-dp(72); sw1 = r-dp(28); swy = cyy+dp(20)
        d.rounded_rectangle([sw0, swy-dp(11), sw1, swy+dp(11)], radius=dp(11), fill=(255,138,61,255) if opened else (255,255,255,0x33))
        kx = sw1-dp(11) if opened else sw0+dp(11)
        d.ellipse([kx-dp(9), swy-dp(9), kx+dp(9), swy+dp(9)], fill=(255,255,255,255))
        # inputs
        iw = (r-x-dp(32)-dp(8)-dp(24))/2
        for i,(val,hint) in enumerate([(qty,"Количество"),(entry,"Цена входа, $")]):
            ix0 = x+dp(28)+i*(iw+dp(8)); ix1 = ix0+iw
            d.rounded_rectangle([ix0, cyy+dp(38), ix1, cyy+dp(78)], radius=dp(12), fill=(255,255,255,0x26), outline=(255,255,255,0x40), width=dp(1))
            if val: rp.text(d, (ix0+dp(12), cyy+dp(58)), val, rp.font(15), shadow=False)
            else: rp.text(d, (ix0+dp(12), cyy+dp(58)), hint, rp.font(15), (128,128,128,255), shadow=False)
        # direction
        dx0 = x+dp(28); dx1 = dx0+dp(150)
        d.rounded_rectangle([dx0, cyy+dp(84), dx1, cyy+dp(112)], radius=dp(12), fill=(255,255,255,0x1A))
        mid = (dx0+dx1)/2
        if is_long:
            d.rounded_rectangle([dx0+dp(2), cyy+dp(86), mid, cyy+dp(110)], radius=dp(10), fill=(46,189,133,0x66))
        else:
            d.rounded_rectangle([mid, cyy+dp(86), dx1-dp(2), cyy+dp(110)], radius=dp(10), fill=(246,70,93,0x66))
        rp.text(d, ((dx0+mid)/2, cyy+dp(98)), "Long", rp.font(13,500), anchor="mm", shadow=False)
        rp.text(d, ((mid+dx1)/2, cyy+dp(98)), "Short", rp.font(13,500), anchor="mm", shadow=False)
        if pnl:
            rp.text(d, (r-dp(28), cyy+dp(98)), pnl, rp.font(12,500), (0x7B,0xE3,0xBB,255), anchor="rm", shadow=False)
        yy += chh + dp(10)
    y = yy + dp(2)
    button(img, (x+dp(16), y, r-dp(16), y+dp(48)), "Сохранить позиции", accent=True)
    img = img.crop((0, 0, W, min(H, int(y + dp(48) + dp(24)))))
    img.convert("RGB").save("docs/app_preview.png")
    print("saved docs/app_preview.png")

if __name__ == "__main__":
    main()
