#!/usr/bin/env python3
"""
Araç görsellerini (static/img/cars/c01.svg ... c20.svg ve static/img/hero.svg) üretir.

Bu görseller projeye ÖZGÜDÜR: hiçbir fotoğraf/ikon seti kullanılmaz; yan görünüş araç silüetleri
aşağıdaki yollarla (path) çizilir. Telif/lisans sorunu yoktur (proje lisansı: MIT).

Çalıştırma (depo kökünden):  python scripts/generate_car_art.py
"""
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "static" / "img"


def _rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    """a ile b renklerini karıştır (t=0 → a, t=1 → b)."""
    ra, rb = _rgb(a), _rgb(b)
    return "#%02x%02x%02x" % tuple(round(x + (y - x) * t) for x, y in zip(ra, rb))


# Gövde siluetleri (viewBox 400x240, araç sağa bakar). wheel = (merkez y, yarıçap)
BODIES = {
    "sedan": dict(
        body="M46 150C46 138 52 132 66 130L104 124C118 122 124 120 132 112C150 88 172 74 204 72L232 72"
             "C262 74 282 96 298 118L336 126C352 130 358 138 358 150L358 162L46 162Z",
        windows=["M140 114C154 92 172 80 200 78L214 78L214 114Z", "M222 78L232 78C256 80 272 98 284 114L222 114Z"],
        wheel=(160, 25), light="M338 128L352 133L352 140L336 138Z", tail="M46 136L55 134L55 146L46 148Z",
        door=214, mirror="M284 112L296 116L282 118Z"),
    "hatch": dict(
        body="M56 150C54 134 60 126 72 124L100 112C110 86 126 74 150 72L232 72C262 74 282 96 298 118L336 126"
             "C352 130 358 138 358 150L358 162L56 162Z",
        windows=["M112 112C120 90 132 80 150 78L206 78L206 112Z", "M214 78L232 78C256 80 272 98 284 114L214 114Z"],
        wheel=(160, 25), light="M338 128L352 133L352 140L336 138Z", tail="M56 134L65 130L65 144L56 148Z",
        door=206, mirror="M284 112L296 116L282 118Z"),
    "suv": dict(
        body="M48 146C48 130 54 124 66 122L98 120L104 82C106 70 114 64 128 64L238 64C262 64 280 82 296 116"
             "L334 124C350 128 356 136 356 150L356 162L48 162Z",
        windows=["M112 112L116 76C117 72 120 70 126 70L170 70L170 112Z", "M178 70L232 70L232 112L178 112Z",
                 "M240 70C258 72 270 86 284 112L240 112Z"],
        wheel=(158, 27), light="M338 126L352 131L352 139L336 137Z", tail="M48 132L57 130L57 146L48 148Z",
        door=174, mirror="M284 110L297 115L283 117Z"),
    "coupe": dict(
        body="M44 150C44 138 52 132 66 130L112 126C136 122 150 104 172 94C188 88 206 86 224 88C252 92 272 110 290 124"
             "L338 130C354 134 360 142 360 152L360 162L44 162Z",
        windows=["M152 120C166 106 180 98 198 96L222 96C242 98 258 110 270 122L152 122Z"],
        wheel=(160, 25), light="M340 132L355 137L355 144L338 142Z", tail="M44 138L54 136L54 148L44 150Z",
        door=210, mirror="M270 118L282 122L268 124Z"),
}

# (dosya, gövde tipi, renk)
CARS = [
    ("c01", "sedan", "#b9c0ca"), ("c02", "suv", "#3b4350"), ("c03", "sedan", "#1f5fa8"), ("c04", "suv", "#1c1f26"),
    ("c05", "sedan", "#b3202a"), ("c06", "suv", "#e6e9ee"), ("c07", "hatch", "#e0b21e"), ("c08", "sedan", "#25594a"),
    ("c09", "sedan", "#d9dee5"), ("c10", "suv", "#d46a1c"), ("c11", "hatch", "#c4302b"), ("c12", "hatch", "#2f6bd0"),
    ("c13", "coupe", "#e07b1a"), ("c14", "hatch", "#1f8a8a"), ("c15", "coupe", "#6f8190"), ("c16", "sedan", "#eef0f3"),
    ("c17", "suv", "#223a5e"), ("c18", "hatch", "#6b46b1"), ("c19", "sedan", "#7b8490"), ("c20", "suv", "#7a1f2e"),
]


def car_group(kind, color, uid, dark=False):
    b = BODIES[kind]
    cy, r = b["wheel"]
    top, bottom = mix(color, "#ffffff", 0.28), mix(color, "#000000", 0.30)
    glass_a, glass_b = ("#2a3a46", "#16212a") if dark else ("#e9f3fa", "#aecbdc")
    sill = mix(color, "#000000", 0.55)
    wheels = "".join(
        f'<circle cx="{cx}" cy="{cy}" r="{r + 5}" fill="#0f1217"/>'
        f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="#1b1f26"/>'
        f'<circle cx="{cx}" cy="{cy}" r="{round(r * 0.58)}" fill="#cfd5dc"/>'
        f'<circle cx="{cx}" cy="{cy}" r="{round(r * 0.58)}" fill="none" stroke="#8b939c" stroke-width="2"/>'
        f'<circle cx="{cx}" cy="{cy}" r="{round(r * 0.2)}" fill="#59616b"/>'
        for cx in (108, 292))
    windows = "".join(f'<path d="{w}" fill="url(#g{uid})"/>' for w in b["windows"])
    return f"""
  <defs>
    <linearGradient id="b{uid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{top}"/><stop offset="1" stop-color="{bottom}"/></linearGradient>
    <linearGradient id="g{uid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{glass_a}"/><stop offset="1" stop-color="{glass_b}"/></linearGradient>
  </defs>
  <path d="{b['body']}" fill="url(#b{uid})"/>
  <path d="M60 154L346 154L346 162L60 162Z" fill="{sill}" opacity=".55"/>
  {windows}
  <path d="M{b['door']} 118L{b['door']} 156" stroke="{bottom}" stroke-width="1.6" opacity=".55" fill="none"/>
  <rect x="{b['door'] + 8}" y="124" width="16" height="3.2" rx="1.6" fill="{bottom}" opacity=".6"/>
  <path d="{b['mirror']}" fill="{bottom}"/>
  <path d="{b['light']}" fill="#fff4c2"/>
  <path d="{b['tail']}" fill="#d63a3a"/>
  <path d="M70 134C140 128 250 128 336 134" stroke="#fff" stroke-opacity=".28" stroke-width="2" fill="none" stroke-linecap="round"/>
  {wheels}"""


def card_svg(name, kind, color):
    bg_a, bg_b = mix(color, "#ffffff", 0.90), mix(color, "#ffffff", 0.74)
    ground = mix(color, "#ffffff", 0.80)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 240" role="img" aria-label="Araç çizimi">
  <defs><linearGradient id="bg{name}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{bg_a}"/><stop offset="1" stop-color="{bg_b}"/></linearGradient></defs>
  <rect width="400" height="240" fill="url(#bg{name})"/>
  <rect y="196" width="400" height="44" fill="{ground}"/>
  <ellipse cx="200" cy="198" rx="176" ry="9" fill="#000" opacity=".16"/>
  <g transform="translate(200 128) scale(1.12) translate(-202 -125)">{car_group(kind, color, name)}</g>
</svg>
"""


def hero_svg():
    car = car_group("sedan", "#1d2a35", "hero", dark=True)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1600 1000" preserveAspectRatio="xMidYMid slice" role="img" aria-label="Araç servisi">
  <defs>
    <radialGradient id="glow" cx=".55" cy=".42" r=".55"><stop offset="0" stop-color="#00adef" stop-opacity=".45"/><stop offset="1" stop-color="#00adef" stop-opacity="0"/></radialGradient>
    <linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0a0f14"/><stop offset="1" stop-color="#16222d"/></linearGradient>
  </defs>
  <rect width="1600" height="1000" fill="url(#sky)"/>
  <rect width="1600" height="1000" fill="url(#glow)"/>
  <g stroke="#00adef" stroke-opacity=".12" stroke-width="2" fill="none">
    <path d="M0 600H1600M0 665H1600M0 750H1600M0 860H1600"/>
    <path d="M800 545L-300 1000M800 545L200 1000M800 545L800 1000M800 545L1400 1000M800 545L1900 1000"/>
  </g>
  <rect y="545" width="1600" height="455" fill="#0b1117" opacity=".7"/>
  <ellipse cx="800" cy="553" rx="430" ry="20" fill="#000" opacity=".55"/>
  <g transform="translate(315 99) scale(2.4)">{car}
  </g>
</svg>
"""


def main():
    (OUT / "cars").mkdir(parents=True, exist_ok=True)
    for name, kind, color in CARS:
        (OUT / "cars" / f"{name}.svg").write_text(card_svg(name, kind, color), encoding="utf-8")
    (OUT / "hero.svg").write_text(hero_svg(), encoding="utf-8")
    print(f"{len(CARS)} araç görseli + hero.svg yazıldı: {OUT}")


if __name__ == "__main__":
    main()
