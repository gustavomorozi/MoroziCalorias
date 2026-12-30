"""Junta tudo num index.html só e desenha o ícone."""
import base64, io, sys
from pathlib import Path
from PIL import Image, ImageDraw
raiz = Path(__file__).parent; a = raiz / "assets"
numeros = base64.b64encode((raiz / "numeros.woff2").read_bytes()).decode()
fonte = base64.b64encode((raiz / "fonte.woff2").read_bytes()).decode()
html = f"""<!DOCTYPE html><html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none';script-src 'unsafe-inline';style-src 'unsafe-inline';img-src 'self' data:;font-src data:"><title>MoroziCalorias</title>
<style>@font-face{{font-family:'DM Sans';src:url(data:font/woff2;base64,{fonte});font-weight:100 1000}}@font-face{{font-family:'Barlow Condensed';src:url(data:font/woff2;base64,{numeros});font-weight:600}}
{(a/'estilo.css').read_text()}</style></head><body><main id="tela"></main><nav aria-label="Telas"></nav><dialog id="folha"></dialog><div id="aviso" popover="manual" role="status"></div>
<script>{(a/'calculo.js').read_text()}</script><script>{(a/'app.js').read_text()}</script></body></html>"""
(raiz / "out-assets").mkdir(exist_ok=True); (raiz / "out-assets/index.html").write_text(html)
# O ícone é a balança do app.
S = 432 * 4; u = S / 108; branco = "#F0F4EF"
def desenhar(prato, peso, linha):
    im = Image.new("RGBA", (S, S)); d = ImageDraw.Draw(im); L = lambda p, w, c: (d.line([(x*u, y*u) for x, y in p], fill=c, width=int(w*u), joint="curve"), [d.ellipse([(x-w/2)*u, (y-w/2)*u, (x+w/2)*u, (y+w/2)*u], fill=c) for x, y in p])
    L([(54, 38), (54, 74)], 3.4, linha); L([(45, 75), (63, 75)], 3.4, linha); L([(35, 33), (73, 43)], 3.4, linha)
    for x, y, c in ((35, 33, prato), (73, 43, peso)):
        L([(x, y), (x-8, y+14)], 1.1, linha); L([(x, y), (x+8, y+14)], 1.1, linha); d.pieslice([(x-11)*u, (y+3)*u, (x+11)*u, (y+25)*u], 0, 180, fill=c)
    return im.resize((432, 432), Image.LANCZOS)
im = desenhar("#FFB37F", "#CFE8DA", branco); pasta = raiz / "res/mipmap-xxxhdpi"
im.save(pasta / "fg.png"); desenhar(*["#FFFFFF"] * 3).save(pasta / "mono.png")
q = Image.new("RGBA", (432, 432), "#1E5B3E"); q.alpha_composite(im); q.crop((72, 72, 360, 360)).resize((192, 192), Image.LANCZOS).save(pasta / "ic.png")
