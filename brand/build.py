"""Metridium brand assets. Single source of truth: edit geometry here, then run
`python3 brand/build.py` to regenerate every export (SVG, Android VectorDrawables, PNG).

The mark: a minimalist sea anemone — a disc and column anchored to a rock mound,
nine monoline tentacles fanning up; three of them carry the blue tint (black and
white otherwise, per DESIGN.md's monochrome palette plus one steel-blue accent).

Both emitters work from one geometry model (MARK/WORD primitives), so the SVG and
the Pillow PNG can never drift apart. PNGs need no rsvg-convert or ImageMagick.
"""
import math, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DARK, LIGHT = "#0E0E0E", "#F4F4F4"  # DESIGN.md SURFACE / ON_SURFACE
ACCENT = "#7FB3E8"                   # the blue tint: steel, one hue in an otherwise B/W mark

# ---- mark geometry (512 grid) -----------------------------------------------------------
# Disc centre; everything below hangs from it, everything above fans out of it.
DX, DY = 256, 292
DISC_RX, DISC_RY = 54, 30
COLUMN = ((256, 306), (256, 376))   # a butt-capped stroke under the disc
COLUMN_W = 56
MOUND_P = ((154, 398), (256, 358), (358, 398))  # quadratic: shallow rock under the base
MOUND_W = 18
# Tentacles: (angle in degrees, length, tip bend in degrees). The bend leans each tip
# slightly off the root's direction, so the crown waves instead of looking stiff.
TENTACLES = [
    (208, 104, -12), (223.5, 84, -9), (239, 124, -6), (255, 94, -4), (270, 138, 0),
    (285, 94, 4), (301, 124, 6), (316.5, 84, 9), (332, 104, 12),
]
TENT_W = 15
BASE_R = 44          # tentacle roots sit just outside the disc rim
BLUE_AT = {1, 4, 7}  # the centre one and the second pair carry the blue tint


def _point(p, q, r, t):
    u = 1 - t
    return (u * u * p[0] + 2 * u * t * q[0] + t * t * r[0],
            u * u * p[1] + 2 * u * t * q[1] + t * t * r[1])


def _quad_sample(p, q, r, n=32):
    return [_point(p, q, r, i / n) for i in range(n + 1)]


def tentacle_pts(angle_deg, length, bend_deg):
    """Root on the disc rim, a shoulder pushed sideways, a tip leaning by bend."""
    a = math.radians(angle_deg)
    rx, ry = DX + BASE_R * math.cos(a), DY + BASE_R * math.sin(a)
    tip_a = math.radians(angle_deg + bend_deg)
    tx, ty = rx + length * math.cos(tip_a), ry + length * math.sin(tip_a)
    mid_a = math.radians(angle_deg + bend_deg / 2)
    mx, my = rx + length * 0.55 * math.cos(mid_a), ry + length * 0.55 * math.sin(mid_a)
    side = 1 if bend_deg >= 0 else -1
    if abs(angle_deg - 270) <= 8:
        side = -side  # the near-vertical centre one curves too, or it reads as a spike
    px, py = -math.sin(mid_a) * side, math.cos(mid_a) * side
    return _quad_sample((rx, ry), (mx + 18 * px, my + 18 * py), (tx, ty))


def mark_extent():
    best = 0.0
    for angle, length, bend in TENTACLES:
        for p in tentacle_pts(angle, length, bend):
            best = max(best, math.hypot(p[0] - DX, p[1] - DY))
    return best


REACH = mark_extent()  # ~192 units

# Adaptive icon: the reach must sit inside the 33dp safe radius of a 108dp canvas.
ADAPTIVE_VP = REACH * 108 / 33


def mark_prims(accent=True):
    """The mark as primitives: ('stroke', pts, width, color) and ('fill', pts, color)."""
    fg_col = LIGHT
    col = ACCENT if accent else LIGHT
    prims = [("stroke", list(COLUMN), COLUMN_W, fg_col)]
    for i, (angle, length, bend) in enumerate(TENTACLES):
        prims.append(("stroke", tentacle_pts(angle, length, bend), TENT_W,
                      col if i in BLUE_AT else fg_col))
    prims.append(("fill_ellipse", (DX, DY, DISC_RX, DISC_RY), 0, fg_col))
    prims.append(("fill_circle", (DX, DY, 10), 0, col))
    prims.append(("stroke", _quad_sample(MOUND_P[0], MOUND_P[1], MOUND_P[2]), MOUND_W, fg_col))
    return prims


def _arc_ellipse(cx, cy, rx, ry):
    return (f"M{cx - rx:.2f} {cy:.2f} "
            f"A{rx:.2f} {ry:.2f} 0 1 0 {cx + rx:.2f} {cy:.2f} "
            f"A{rx:.2f} {ry:.2f} 0 1 0 {cx - rx:.2f} {cy:.2f} Z")


def _arc_circle(cx, cy, r):
    return (f"M{cx - r:.2f} {cy:.2f} "
            f"A{r:.2f} {r:.2f} 0 1 0 {cx + r:.2f} {cy:.2f} "
            f"A{r:.2f} {r:.2f} 0 1 0 {cx - r:.2f} {cy:.2f} Z")


def mark(fg, accent=True):
    """The mark's SVG shapes on a 512 grid, no background. `accent=False` is monochrome."""
    prims = mark_prims(accent)
    parts = []
    for kind, data, width, color in prims:
        if kind == "stroke":
            pts = data
            d = f"M{pts[0][0]:.2f} {pts[0][1]:.2f} " + " ".join(f"L{p[0]:.2f} {p[1]:.2f}" for p in pts[1:])
            parts.append(f'<path d="{d}" fill="none" stroke="{color}" '
                         f'stroke-width="{width}" stroke-linecap="round"/>')
        elif kind == "fill_ellipse":
            cx, cy, rx, ry = data
            parts.append(f'<path d="{_arc_ellipse(cx, cy, rx, ry)}" fill="{color}"/>')
        elif kind == "fill_circle":
            cx, cy, r = data
            parts.append(f'<path d="{_arc_circle(cx, cy, r)}" fill="{color}"/>')
    return "".join(parts)


def vector_drawable(color, accent):
    """Android adaptive-icon layer: 108dp, mark scaled into the safe zone.

    VectorDrawable has no fill="none": stroke paths carry strokeColor/Width, filled
    paths carry fillColor, and each attribute is emitted only where it applies."""
    off = (ADAPTIVE_VP - 512) / 2
    parts = []
    for kind, data, width, prim_color in mark_prims(accent):
        # mark_prims speaks SVG hex; the vector wants ARGB. LIGHT maps to the call's
        # color (white fg or black mono); ACCENT stays, with alpha added.
        pc = color if prim_color == LIGHT else "#FF" + prim_color.lstrip("#")
        if kind == "stroke":
            pts = data
            d = f"M{pts[0][0]:.2f} {pts[0][1]:.2f} " + " ".join(f"L{p[0]:.2f} {p[1]:.2f}" for p in pts[1:])
            parts.append(f'<path\n        android:pathData="{d}"\n'
                         f'        android:strokeColor="{pc}"\n'
                         f'        android:strokeWidth="{width}"\n'
                         f'        android:strokeLineCap="round"/>')
        elif kind == "fill_ellipse":
            cx, cy, rx, ry = data
            parts.append(f'<path\n        android:pathData="{_arc_ellipse(cx, cy, rx, ry)}"\n'
                         f'        android:fillColor="{pc}"/>')
        elif kind == "fill_circle":
            cx, cy, r = data
            parts.append(f'<path\n        android:pathData="{_arc_circle(cx, cy, r)}"\n'
                         f'        android:fillColor="{pc}"/>')
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by brand/build.py. Do not edit by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="{ADAPTIVE_VP:.2f}" android:viewportHeight="{ADAPTIVE_VP:.2f}">
    <group android:translateX="{off:.2f}" android:translateY="{off:.2f}">
        {"".join(parts)}
    </group>
</vector>
'''


def svg(w, h, body, vb=None):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="{vb or f"0 0 {w} {h}"}">{body}</svg>\n')


def icon(rx=112):
    """App tile: the anemone on the dark surface. rx=0 for platforms that round it themselves."""
    return svg(512, 512, f'<rect width="512" height="512" rx="{rx}" fill="{DARK}"/>' + mark(LIGHT))


def adaptive_fg(fg=LIGHT, accent=True):
    """Android adaptive-icon foreground as SVG: mark scaled into the 66dp safe zone."""
    s = 108 / ADAPTIVE_VP * 4  # SVG canvas is 432 like upstream's
    off = (432 - 512 * s) / 2
    return svg(432, 432,
               f'<g transform="translate({off:.2f} {off:.2f}) scale({s:.4f})">{mark(fg, accent)}</g>')


# ---- wordmark: lowercase geometric monoline, drawn (no font dependency) ----------------
XH, SW, TRACK = 120, 28, 24
TOP = -XH / 2  # x-height centre (baseline at 0)


def wordmark_prims(fg):
    """('stroke', pts, width, color) | ('ring', (cx,cy,r), 0, color) | ('dot', ...) + width."""
    prims, x = [], 0.0

    def seg(pts):
        prims.append(("stroke", pts, SW, fg))

    def ring(cx, cy, r):
        prims.append(("ring", (cx, cy, r), SW, fg))

    def dot(cx, cy, r):
        prims.append(("dot", (cx, cy, r), 0, fg))

    def m():
        nonlocal x
        a, r = 72, 36
        for i in range(3):
            seg([(x + i * a, 0), (x + i * a, -XH + r)])
        seg([(x, -XH + r), (x + 8, -XH), (x + a - 8, -XH), (x + a, -XH + r)])
        seg([(x + a, -XH + r), (x + a + 8, -XH), (x + 2 * a - 8, -XH), (x + 2 * a, -XH + r)])
        x += 2 * a + SW + TRACK

    def e():
        nonlocal x
        cx = x + XH / 2
        ring(cx, TOP, (XH - SW) / 2)
        seg([(x + 14, TOP), (cx + 24, TOP)])
        x += XH + TRACK

    def t():
        nonlocal x
        stem = x + 16
        seg([(stem, 0), (stem, -XH * 1.62)])
        seg([(x - 10, -XH), (x + 46, -XH)])
        x += 62 + TRACK

    def r():
        nonlocal x
        stem = x + 14
        seg([(stem, 0), (stem, -XH + 14)])
        seg([(stem, -XH + 14), (stem + 10, -XH + 2), (stem + 24, -XH),
             (stem + 34, -XH + 48)])
        x += 66 + TRACK

    def i():
        nonlocal x
        seg([(x + 14, 0), (x + 14, -XH)])
        dot(x + 14, -158, 15)
        x += 44 + TRACK

    def d():
        nonlocal x
        cx = x + XH / 2 + 14
        ring(cx, TOP, (XH - SW) / 2)
        seg([(cx + (XH - SW) / 2, 0), (cx + (XH - SW) / 2, -XH * 1.62)])
        x += XH + 28 + TRACK

    def u():
        nonlocal x
        l, r_, a = x + 14, x + 72, 29
        seg([(l, -XH), (l, -44 - a), (l + 6, -44 - a + 12), (x + 43, -44),
             (r_ - 6, -44 - a + 12), (r_, -44 - a), (r_, 0)])
        x += 86 + TRACK

    for letter in "metridium":
        {"m": m, "e": e, "t": t, "r": r, "i": i, "d": d, "u": u}[letter]()
    return prims, x - TRACK


WORD_PRIMS, WORD_WIDTH = wordmark_prims(LIGHT)


def wordmark(fg):
    prims, width = wordmark_prims(fg)
    top = XH * 1.62
    parts = []
    for kind, data, width_, color in prims:
        if kind == "stroke":
            pts = data
            d = f"M{pts[0][0]:.2f} {pts[0][1]:.2f} " + " ".join(f"L{p[0]:.2f} {p[1]:.2f}" for p in pts[1:])
            parts.append(f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{width_}" '
                         f'stroke-linecap="round" stroke-linejoin="round"/>')
        elif kind == "ring":
            cx, cy, r = data
            parts.append(f'<path d="{_arc_circle(cx, cy, r)}" fill="none" stroke="{color}" '
                         f'stroke-width="{width_}"/>')
        elif kind == "dot":
            cx, cy, r = data
            parts.append(f'<path d="{_arc_circle(cx, cy, r)}" fill="{color}"/>')
    return svg(round(width), round(top), f'<g transform="translate(0 {top})">{"".join(parts)}</g>')


def lockup(fg, tile=False):
    """Mark + wordmark side by side; height 512 grid."""
    prims, width = wordmark_prims(fg)
    scale = 1.42
    gap = 44
    mark_svg = (f'<rect width="512" height="512" rx="112" fill="{DARK}"/>' + mark(LIGHT)) if tile else mark(fg)
    total = 512 + gap + width * scale
    ty = 262 + XH * scale / 2
    return svg(round(total), 512,
               mark_svg + f'<g transform="translate({512 + gap} {ty:.1f}) scale({scale})">'
               + _wordmark_svg_inner(prims) + '</g>')


def _wordmark_svg_inner(prims):
    parts = []
    for kind, data, width_, color in prims:
        if kind == "stroke":
            pts = data
            d = f"M{pts[0][0]:.2f} {pts[0][1]:.2f} " + " ".join(f"L{p[0]:.2f} {p[1]:.2f}" for p in pts[1:])
            parts.append(f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{width_}" '
                         f'stroke-linecap="round" stroke-linejoin="round"/>')
        elif kind == "ring":
            cx, cy, r = data
            parts.append(f'<path d="{_arc_circle(cx, cy, r)}" fill="none" stroke="{color}" '
                         f'stroke-width="{width_}"/>')
        elif kind == "dot":
            cx, cy, r = data
            parts.append(f'<path d="{_arc_circle(cx, cy, r)}" fill="{color}"/>')
    return "".join(parts)


def social_preview():
    """GitHub social preview, 1280x640."""
    prims, width = wordmark_prims(LIGHT)
    ws = 0.80
    mx, my, ms = 140, 196, 248 / 512
    tx = mx + 248 + 64
    sans = "Roboto, 'Noto Sans', sans-serif"
    return svg(1280, 640,
               f'<rect width="1280" height="640" fill="{DARK}"/>'
               f'<g transform="translate({mx} {my}) scale({ms})">'
               f'<rect width="512" height="512" rx="112" fill="#1B1B1B"/>{mark(LIGHT)}</g>'
               f'<g transform="translate({tx} {my + 132}) scale({ws})">{_wordmark_svg_inner(prims)}</g>'
               f'<text x="{tx}" y="{my + 196}" font-family="{sans}" font-size="38" fill="#ABABAB">'
               f'Instagram, anchored to the rock you choose.</text>'
               f'<text x="{tx}" y="{my + 242}" font-family="{sans}" font-size="26" fill="#757575">'
               f'No feed, Reels or ads. Free and open source, for Android.</text>')


# ---- PNG rendering (Pillow) --------------------------------------------------------------

def _pil_stroke(draw, pts, w, color):
    """A round-capped stroke: discs stamped along the path plus a connecting line."""
    for p in pts:
        r = w / 2
        draw.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=color)
    draw.line(pts, fill=color, width=max(1, round(w)))


def _pil_ring(draw, cx, cy, r, w, color):
    n = 90
    pts = [(cx + r * math.cos(2 * math.pi * i / n), cy + r * math.sin(2 * math.pi * i / n))
           for i in range(n + 1)]
    _pil_stroke(draw, pts, w, color)


def _pil_wordmark(draw, tx, ty, s, fg, prims=None):
    for kind, data, width, color in (prims or wordmark_prims(fg)[0]):
        c = color
        if kind == "stroke":
            _pil_stroke(draw, [(tx + p[0] * s, ty + p[1] * s) for p in data], width * s, c)
        elif kind == "ring":
            cx, cy, r = data
            _pil_ring(draw, tx + cx * s, ty + cy * s, r * s, width * s, c)
        elif kind == "dot":
            cx, cy, r = data
            draw.ellipse([tx + (cx - r) * s, ty + (cy - r) * s,
                          tx + (cx + r) * s, ty + (cy + r) * s], fill=c)


def _pil_mark(draw, tx, ty, s, fg, accent=True):
    for kind, data, width, color in mark_prims(accent):
        if kind == "stroke":
            _pil_stroke(draw, [(tx + p[0] * s, ty + p[1] * s) for p in data], width * s, color)
        elif kind == "fill_ellipse":
            cx, cy, rx, ry = data
            draw.ellipse([tx + (cx - rx) * s, ty + (cy - ry) * s,
                          tx + (cx + rx) * s, ty + (cy + ry) * s], fill=color)
        elif kind == "fill_circle":
            cx, cy, r = data
            draw.ellipse([tx + (cx - r) * s, ty + (cy - r) * s,
                          tx + (cx + r) * s, ty + (cy + r) * s], fill=color)


def _hex(color):
    color = color.lstrip("#")
    return tuple(int(color[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def render_png(w, h=None, dark_tile=True, lockup=False, taglines=None):
    """The exports we actually need: tile / lockup / social preview, supersampled."""
    from PIL import Image, ImageDraw, ImageFont
    ss = 2
    W, H = w * ss, (h or w) * ss
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    s = W / 512.0
    if lockup:
        # tile on the left 512x512, wordmark beside it, transparent elsewhere
        draw.rounded_rectangle([0, 0, 512 * s, 512 * s], radius=112 * s, fill=_hex(DARK))
        _pil_mark(draw, 0, 0, s, LIGHT)
        gap = 44 * s
        scale = 1.42 * s
        ty = (262 + XH * 1.42 / 2) * s
        _pil_wordmark(draw, 512 * s + gap, ty, scale, LIGHT)
        return img.resize((w, h or w), Image.LANCZOS)
    if dark_tile:
        draw.rounded_rectangle([0, 0, W - 1, H - 1], radius=112 * s, fill=_hex(DARK))
        _pil_mark(draw, 0, 0, s, LIGHT)
    if taglines:
        _pil_mark(draw, 140 * ss, 196 * ss, 248 / 512 * ss, LIGHT)
        _pil_wordmark(draw, (140 + 248 + 64) * ss, (196 + 132) * ss, 0.80 * ss, LIGHT)
        font_big = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 38 * ss)
        font_small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 26 * ss)
        tx = (140 + 248 + 64) * ss
        draw.text((tx, (196 + 196 - 38) * ss), taglines[0], font=font_big, fill=_hex("#ABABAB"))
        draw.text((tx, (196 + 242 - 26) * ss), taglines[1], font=font_small, fill=_hex("#757575"))
        return img.resize((w, h or w), Image.LANCZOS)
    return img.resize((w, h or w), Image.LANCZOS)


def write(rel, text):
    p = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w").write(text)
    return p


def save_png(img, dst):
    out = os.path.join(ROOT, dst)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)
    return out


if __name__ == "__main__":
    B = "brand"
    res = "patches/src/main/resources/metridium-icon"
    write(f"{res}/drawable/metridium_ic_launcher_foreground.xml", vector_drawable("#FFF4F4F4", True))
    write(f"{res}/drawable/metridium_ic_launcher_monochrome.xml", vector_drawable("#FF000000", False))
    write(f"{res}/drawable/metridium_ic_launcher_background.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by brand/build.py. Do not edit by hand. -->
<color xmlns:android="http://schemas.android.com/apk/res/android" android:color="#FF{DARK[1:]}"/>
''')
    write(f"{res}/mipmap-anydpi-v26/metridium_ic_launcher.xml", '''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by brand/build.py. Do not edit by hand. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/metridium_ic_launcher_background"/>
    <foreground android:drawable="@drawable/metridium_ic_launcher_foreground"/>
    <monochrome android:drawable="@drawable/metridium_ic_launcher_monochrome"/>
</adaptive-icon>
''')
    write(f"{B}/mark.svg", svg(512, 512, mark(LIGHT)))
    write(f"{B}/mark-dark.svg", svg(512, 512, mark(DARK)))
    write(f"{B}/icon.svg", icon())
    write(f"{B}/icon-square.svg", icon(rx=0))
    write(f"{B}/icon-adaptive-foreground.svg", adaptive_fg())
    write(f"{B}/icon-adaptive-monochrome.svg", adaptive_fg("#000000", accent=False))
    write(f"{B}/wordmark.svg", wordmark(LIGHT))
    write(f"{B}/wordmark-dark.svg", wordmark(DARK))
    write(f"{B}/lockup.svg", lockup(LIGHT))
    write(f"{B}/lockup-dark.svg", lockup(DARK))
    write("docs/assets/img/favicon.svg", icon())
    save_png(render_png(256), "docs/assets/img/icon-256.png")
    save_png(render_png(180), "docs/assets/img/apple-touch-icon.png")
    save_png(render_png(512), f"{B}/icon-512.png")
    save_png(render_png(1200, 512, lockup=True), f"{B}/lockup.png")
    save_png(render_png(1280, 640, dark_tile=False,
                        taglines=("Instagram, anchored to the rock you choose.",
                                  "No feed, Reels or ads. Free and open source, for Android.")),
             "assets/social-preview.png")
    # the lockup's tile+wordmark needs its own layout: draw the rounded tile only on the left
    print("ok, reach =", round(REACH, 1), "adaptive viewport =", round(ADAPTIVE_VP, 1))
