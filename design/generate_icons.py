#!/usr/bin/env python3
"""
BNU课表 图标生成脚本。

同一套几何数据（512x512 设计坐标）生成：
  - design/icon.svg                        SVG 源文件（用 SVG 设计的图标）
  - design/icon-512.png                    PNG 预览
  - app/src/main/res/drawable/ic_launcher_background.xml   自适应图标背景（108dp 矢量）
  - app/src/main/res/drawable/ic_launcher_foreground.xml   自适应图标前景（108dp 矢量）
  - app/src/main/res/drawable/ic_splash_logo.xml           开屏 Logo（108dp 矢量：蓝色圆角底 + 课表）
  - app/src/main/res/mipmap-*/ic_launcher(.round).png      Android 7.x 旧版图标（48~192px）

依赖：Pillow、numpy。运行：python design/generate_icons.py
"""
import os
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DESIGN = os.path.join(ROOT, "design")
RES = os.path.join(ROOT, "app", "src", "main", "res")

# ---------------------------------------------------------------------------
# 几何与配色（设计坐标 512x512）
# ---------------------------------------------------------------------------
CANVAS = 512.0
BG_START, BG_END = "#147BEA", "#00448F"          # 北师大蓝渐变
HEADER_START, HEADER_END = "#2F8CF2", "#0B67CE"  # 课表卡片顶栏渐变
SHEET = (132.0, 112.0, 380.0, 408.0, 40.0)       # 白色课表卡片 x0,y0,x1,y1,rx
SHADOW = (132.0, 120.0, 380.0, 416.0, 40.0, "#00214A", 0.20)
HEADER_BOTTOM = 190.0
CONTENT_CENTER = (256.0, 243.0)                  # 前景内容视觉中心（含顶部活页环）

RINGS = [(180.0, 78.0, 24.0, 56.0, 12.0), (308.0, 78.0, 24.0, 56.0, 12.0)]  # 顶部活页环
HEADER_PILL = (160.0, 140.0, 92.0, 20.0, 10.0)
HEADER_DOTS = [(332.0, 150.0, 8.0, 0.55), (356.0, 150.0, 8.0, 0.32)]

CELL_X = [160.0, 228.0, 296.0]
CELL_Y = [208.0, 270.0, 332.0]
CELL_W, CELL_H, CELL_R = 56.0, 50.0, 12.0
NEUTRAL = "#E6F0FD"
CELL_COLORS = [
    ["#2F80ED", NEUTRAL, "#FFB648"],
    [NEUTRAL, "#16B5A5", NEUTRAL],
    ["#7C6CF2", NEUTRAL, "#F472B6"],
]

BG_CIRCLES = [(430.0, 64.0, 170.0, 0.07), (40.0, 470.0, 150.0, 0.05)]
DENSITIES = [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]


def hex_rgb(value):
    v = value.lstrip("#")
    return tuple(int(v[i:i + 2], 16) for i in (0, 2, 4))


# ---------------------------------------------------------------------------
# SVG
# ---------------------------------------------------------------------------
def build_svg():
    sheet_clip = f'<rect x="{SHEET[0]}" y="{SHEET[1]}" width="{SHEET[2]-SHEET[0]}" height="{SHEET[3]-SHEET[1]}" rx="{SHEET[4]}"/>'
    parts = [
        '<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">',
        "  <title>BNU课表 图标</title>",
        "  <defs>",
        '    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">',
        f'      <stop offset="0" stop-color="{BG_START}"/>',
        f'      <stop offset="1" stop-color="{BG_END}"/>',
        "    </linearGradient>",
        '    <linearGradient id="header" x1="0" y1="112" x2="0" y2="190" gradientUnits="userSpaceOnUse">',
        f'      <stop offset="0" stop-color="{HEADER_START}"/>',
        f'      <stop offset="1" stop-color="{HEADER_END}"/>',
        "    </linearGradient>",
        '    <clipPath id="bgClip"><rect width="512" height="512" rx="112"/></clipPath>',
        f'    <clipPath id="sheetClip">{sheet_clip}</clipPath>',
        "  </defs>",
        '  <g clip-path="url(#bgClip)">',
        '    <rect width="512" height="512" fill="url(#bg)"/>',
    ]
    for cx, cy, r, alpha in BG_CIRCLES:
        parts.append(f'    <circle cx="{cx}" cy="{cy}" r="{r}" fill="#FFFFFF" opacity="{alpha}"/>')
    parts += [
        "  </g>",
        f'  <rect x="{SHADOW[0]}" y="{SHADOW[1]}" width="{SHADOW[2]-SHADOW[0]}" height="{SHADOW[3]-SHADOW[1]}" rx="{SHADOW[4]}" fill="{SHADOW[5]}" opacity="{SHADOW[6]}"/>',
        f'  <rect x="{SHEET[0]}" y="{SHEET[1]}" width="{SHEET[2]-SHEET[0]}" height="{SHEET[3]-SHEET[1]}" rx="{SHEET[4]}" fill="#FFFFFF"/>',
        f'  <g clip-path="url(#sheetClip)"><rect x="{SHEET[0]}" y="{SHEET[1]}" width="{SHEET[2]-SHEET[0]}" height="{HEADER_BOTTOM-SHEET[1]}" fill="url(#header)"/></g>',
        f'  <rect x="{HEADER_PILL[0]}" y="{HEADER_PILL[1]}" width="{HEADER_PILL[2]}" height="{HEADER_PILL[3]}" rx="{HEADER_PILL[4]}" fill="#FFFFFF" opacity="0.95"/>',
    ]
    for cx, cy, r, alpha in HEADER_DOTS:
        parts.append(f'  <circle cx="{cx}" cy="{cy}" r="{r}" fill="#FFFFFF" opacity="{alpha}"/>')
    for x, y, w, h, rx in RINGS:
        parts.append(f'  <rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="#FFFFFF"/>')
    for row, y in enumerate(CELL_Y):
        for col, x in enumerate(CELL_X):
            parts.append(f'  <rect x="{x}" y="{y}" width="{CELL_W}" height="{CELL_H}" rx="{CELL_R}" fill="{CELL_COLORS[row][col]}"/>')
    parts.append("</svg>")
    return "\n".join(parts) + "\n"


# ---------------------------------------------------------------------------
# PNG（Pillow + numpy，4x 超采样抗锯齿）
# ---------------------------------------------------------------------------
def gradient_rgba(size, c0, c1, p0, p1):
    xs = (np.arange(size) + 0.5) * (CANVAS / size)
    grid_x, grid_y = np.meshgrid(xs, xs)
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    t = np.clip(((grid_x - p0[0]) * dx + (grid_y - p0[1]) * dy) / (dx * dx + dy * dy), 0.0, 1.0)
    col0, col1 = np.array(hex_rgb(c0), dtype=np.float32), np.array(hex_rgb(c1), dtype=np.float32)
    rgb = (col0[None, None, :] * (1.0 - t[..., None]) + col1[None, None, :] * t[..., None]).round().astype(np.uint8)
    alpha = np.full((size, size, 1), 255, dtype=np.uint8)
    return Image.fromarray(np.concatenate([rgb, alpha], axis=2), "RGBA")


def render_png(size, round_icon=False, ss=4):
    s = size * ss
    k = s / CANVAS

    def px(v):
        return v * k

    def box(x0, y0, x1, y1):
        return [px(x0), px(y0), px(x1), px(y1)]

    img = gradient_rgba(s, BG_START, BG_END, (0, 0), (CANVAS, CANVAS))
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for cx, cy, r, alpha in BG_CIRCLES:
        d.ellipse(box(cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, int(round(255 * alpha))))
    img = Image.alpha_composite(img, layer)

    # 阴影与白色卡片
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box(SHADOW[0], SHADOW[1], SHADOW[2], SHADOW[3]), radius=px(SHADOW[4]),
                        fill=hex_rgb(SHADOW[5]) + (int(round(255 * SHADOW[6])),))
    img = Image.alpha_composite(img, layer)

    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box(SHEET[0], SHEET[1], SHEET[2], SHEET[3]), radius=px(SHEET[4]), fill=(255, 255, 255, 255))
    img = Image.alpha_composite(img, layer)

    # 顶栏渐变（仅保留卡片圆角范围内的部分）
    header = gradient_rgba(s, HEADER_START, HEADER_END, (0, SHEET[1]), (0, HEADER_BOTTOM))
    h_alpha = np.zeros((s, s), dtype=np.uint8)
    y0, y1 = int(round(px(SHEET[1]))), int(round(px(HEADER_BOTTOM)))
    h_alpha[y0:y1, :] = 255
    sheet_mask = Image.new("L", (s, s), 0)
    ImageDraw.Draw(sheet_mask).rounded_rectangle(box(SHEET[0], SHEET[1], SHEET[2], SHEET[3]), radius=px(SHEET[4]), fill=255)
    mask = Image.fromarray(np.minimum(np.array(sheet_mask), h_alpha), "L")
    img.paste(header, (0, 0), mask)

    # 标题条、圆点、活页环、课程格子
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box(HEADER_PILL[0], HEADER_PILL[1], HEADER_PILL[0] + HEADER_PILL[2], HEADER_PILL[1] + HEADER_PILL[3]),
                        radius=px(HEADER_PILL[4]), fill=(255, 255, 255, int(round(255 * 0.95))))
    for cx, cy, r, alpha in HEADER_DOTS:
        d.ellipse(box(cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, int(round(255 * alpha))))
    for x, y, w, h, rx in RINGS:
        d.rounded_rectangle(box(x, y, x + w, y + h), radius=px(rx), fill=(255, 255, 255, 255))
    for row, y in enumerate(CELL_Y):
        for col, x in enumerate(CELL_X):
            d.rounded_rectangle(box(x, y, x + CELL_W, y + CELL_H), radius=px(CELL_R), fill=hex_rgb(CELL_COLORS[row][col]) + (255,))
    img = Image.alpha_composite(img, layer)

    # 外轮廓：圆角方形 / 圆形
    mask = Image.new("L", (s, s), 0)
    md = ImageDraw.Draw(mask)
    if round_icon:
        md.ellipse([0, 0, s - 1, s - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, s - 1, s - 1], radius=px(112), fill=255)
    img.putalpha(mask)
    return img.resize((size, size), Image.LANCZOS)


def render_badge_png(size, ss=4):
    """开屏 Logo 预览：蓝色圆形徽章 + 白色课表卡片（与 ic_splash_logo.xml 对应）。"""
    s = size * ss
    k = s / 108.0
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    badge_mask = Image.new("L", (s, s), 0)
    ImageDraw.Draw(badge_mask).ellipse([8 * k, 8 * k, 100 * k, 100 * k], fill=255)
    scale = 0.19

    def tf(x, y):
        return 54.0 + (x - CONTENT_CENTER[0]) * scale, 54.0 + (y - CONTENT_CENTER[1]) * scale

    def pbox(x0, y0, x1, y1):
        a = tf(x0, y0)
        b = tf(x1, y1)
        return [a[0] * k, a[1] * k, b[0] * k, b[1] * k]

    # 渐变底
    xs = (np.arange(s) + 0.5) * (108.0 / s)
    gx, gy = np.meshgrid(xs, xs)
    t = np.clip(((gx - 8) + (gy - 8)) / 184.0, 0.0, 1.0)
    c0, c1 = np.array(hex_rgb("#1279E8"), dtype=np.float32), np.array(hex_rgb("#004A96"), dtype=np.float32)
    rgb = (c0[None, None, :] * (1 - t[..., None]) + c1[None, None, :] * t[..., None]).round().astype(np.uint8)
    base = Image.fromarray(np.concatenate([rgb, np.full((s, s, 1), 255, dtype=np.uint8)], axis=2), "RGBA")
    img.paste(base, (0, 0), badge_mask)

    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(pbox(SHEET[0], SHEET[1], SHEET[2], SHEET[3]), radius=(SHEET[4] * scale) * k, fill=(255, 255, 255, 255))
    header = gradient_rgba(s, HEADER_START, HEADER_END, (54, tf(0, SHEET[1])[1]), (54, tf(0, HEADER_BOTTOM)[1]))
    h_alpha = np.zeros((s, s), dtype=np.uint8)
    ya, yb = int(round(tf(0, SHEET[1])[1] * k)), int(round(tf(0, HEADER_BOTTOM)[1] * k))
    h_alpha[ya:yb, :] = 255
    sheet_mask = Image.new("L", (s, s), 0)
    ImageDraw.Draw(sheet_mask).rounded_rectangle(pbox(SHEET[0], SHEET[1], SHEET[2], SHEET[3]), radius=(SHEET[4] * scale) * k, fill=255)
    mask = Image.fromarray(np.minimum(np.array(sheet_mask), h_alpha), "L")
    img.paste(header, (0, 0), mask)

    def pill(x, y, w, h, rx, color, alpha=1.0):
        d.rounded_rectangle(pbox(x, y, x + w, y + h), radius=rx * scale * k, fill=hex_rgb(color) + (int(round(255 * alpha)),))

    pill(HEADER_PILL[0], HEADER_PILL[1], HEADER_PILL[2], HEADER_PILL[3], HEADER_PILL[4], "#FFFFFF", 0.95)
    for cx, cy, r, alpha in HEADER_DOTS:
        X, Y = tf(cx, cy)
        R = r * scale * k
        d.ellipse([X * k - R, Y * k - R, X * k + R, Y * k + R], fill=(255, 255, 255, int(round(255 * alpha))))
    for x, y, w, h, rx in RINGS:
        pill(x, y, w, h, rx, "#FFFFFF")
    for row, y in enumerate(CELL_Y):
        for col, x in enumerate(CELL_X):
            pill(x, y, CELL_W, CELL_H, CELL_R, CELL_COLORS[row][col])
    img = Image.alpha_composite(img, layer)
    # 只保留圆角方块内的内容
    alpha = np.minimum(np.array(img.getchannel("A")), np.array(badge_mask))
    img.putalpha(Image.fromarray(alpha, "L"))
    return img.resize((size, size), Image.LANCZOS)


# ---------------------------------------------------------------------------
# Android VectorDrawable
# ---------------------------------------------------------------------------
def f(v):
    text = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if text in ("-0", "") else text


def round_rect_path(tf, x0, y0, x1, y1, r):
    ax, ay = tf(x0, y0)
    bx, by = tf(x1, y1)
    rr = r * tf.scale
    return (
        f"M{f(ax + rr)},{f(ay)} H{f(bx - rr)} "
        f"A{f(rr)},{f(rr)} 0 0 1 {f(bx)},{f(ay + rr)} V{f(by - rr)} "
        f"A{f(rr)},{f(rr)} 0 0 1 {f(bx - rr)},{f(by)} H{f(ax + rr)} "
        f"A{f(rr)},{f(rr)} 0 0 1 {f(ax)},{f(by - rr)} V{f(ay + rr)} "
        f"A{f(rr)},{f(rr)} 0 0 1 {f(ax + rr)},{f(ay)} Z"
    )


def circle_path(tf, cx, cy, r):
    x, y = tf(cx, cy)
    rr = r * tf.scale
    return f"M{f(x - rr)},{f(y)} a{f(rr)},{f(rr)} 0 1,0 {f(2 * rr)},0 a{f(rr)},{f(rr)} 0 1,0 {f(-2 * rr)},0 Z"


class Transform:
    def __init__(self, cx, cy, center_x, center_y, scale):
        self.cx, self.cy = cx, cy
        self.ox, self.oy = center_x, center_y
        self.scale = scale

    def __call__(self, x, y):
        return self.cx + (x - self.ox) * self.scale, self.cy + (y - self.oy) * self.scale


VECTOR_HEAD = (
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
    '    xmlns:aapt="http://schemas.android.com/aapt"\n'
    '    android:width="108dp"\n'
    '    android:height="108dp"\n'
    '    android:viewportWidth="108"\n'
    '    android:viewportHeight="108">\n'
)


def gradient_path(path_data, start, end, c0, c1, indent="    "):
    return (
        f'{indent}<path android:pathData="{path_data}">\n'
        f'{indent}    <aapt:attr name="android:fillColor">\n'
        f'{indent}        <gradient android:type="linear"\n'
        f'{indent}            android:startX="{f(start[0])}" android:startY="{f(start[1])}"\n'
        f'{indent}            android:endX="{f(end[0])}" android:endY="{f(end[1])}">\n'
        f'{indent}            <item android:color="{c0}" android:offset="0" />\n'
        f'{indent}            <item android:color="{c1}" android:offset="1" />\n'
        f'{indent}        </gradient>\n'
        f'{indent}    </aapt:attr>\n'
        f'{indent}</path>\n'
    )


def fill_path(path_data, color, alpha=None, indent="    "):
    a = f' android:fillAlpha="{alpha}"' if alpha is not None and alpha < 1.0 else ""
    return f'{indent}<path android:fillColor="{color}"{a} android:pathData="{path_data}" />\n'


def sheet_layers(tf, indent, include_shadow=True, clip_id_note=""):
    """白色课表卡片及其内部元素（活页环、顶栏、标题条、课程格子）。"""
    out = ""
    if include_shadow:
        out += fill_path(round_rect_path(tf, SHADOW[0], SHADOW[1], SHADOW[2], SHADOW[3], SHADOW[4]), SHADOW[5], SHADOW[6], indent)
    sheet = round_rect_path(tf, SHEET[0], SHEET[1], SHEET[2], SHEET[3], SHEET[4])
    out += fill_path(sheet, "#FFFFFF", None, indent)
    hx0, hy0 = tf(SHEET[0], SHEET[1])
    hx1, hy1 = tf(SHEET[2], HEADER_BOTTOM)
    header_rect = f"M{f(hx0)},{f(hy0)} H{f(hx1)} V{f(hy1)} H{f(hx0)} Z"
    out += f'{indent}<group>\n{indent}    <clip-path android:pathData="{sheet}" />\n'
    out += gradient_path(header_rect, (hx0, hy0), (hx0, hy1), HEADER_START, HEADER_END, indent + "    ")
    out += f'{indent}</group>\n'
    out += fill_path(round_rect_path(tf, HEADER_PILL[0], HEADER_PILL[1], HEADER_PILL[0] + HEADER_PILL[2], HEADER_PILL[1] + HEADER_PILL[3], HEADER_PILL[4]), "#FFFFFF", 0.95, indent)
    for cx, cy, r, alpha in HEADER_DOTS:
        out += fill_path(circle_path(tf, cx, cy, r), "#FFFFFF", alpha, indent)
    for x, y, w, h, rx in RINGS:
        out += fill_path(round_rect_path(tf, x, y, x + w, y + h, rx), "#FFFFFF", None, indent)
    for row, y in enumerate(CELL_Y):
        for col, x in enumerate(CELL_X):
            out += fill_path(round_rect_path(tf, x, y, x + CELL_W, y + CELL_H, CELL_R), CELL_COLORS[row][col], None, indent)
    return out


def build_launcher_background_xml():
    tf = Transform(0.0, 0.0, 0.0, 0.0, 108.0 / 512.0)
    out = VECTOR_HEAD
    out += (
        '    <path android:pathData="M0,0 H108 V108 H0 Z">\n'
        '        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="linear"\n'
        '                android:startX="0" android:startY="0"\n'
        '                android:endX="108" android:endY="108">\n'
        f'                <item android:color="{BG_START}" android:offset="0" />\n'
        f'                <item android:color="{BG_END}" android:offset="1" />\n'
        '            </gradient>\n'
        '        </aapt:attr>\n'
        '    </path>\n'
    )
    for cx, cy, r, alpha in BG_CIRCLES:
        out += fill_path(circle_path(tf, cx, cy, r), "#FFFFFF", alpha)
    out += "</vector>\n"
    return out


def build_launcher_foreground_xml():
    # 108dp 画布，内容缩放 0.19 并以 (54,54) 为视觉中心（位于 66dp 安全区内）
    tf = Transform(54.0, 54.0, CONTENT_CENTER[0], CONTENT_CENTER[1], 0.19)
    out = VECTOR_HEAD
    out += sheet_layers(tf, "    ", include_shadow=True)
    out += "</vector>\n"
    return out


def build_splash_logo_xml():
    # Android 12+ 的系统开屏会把图标裁成圆形，所以开屏 Logo 直接设计为圆形蓝色徽章
    tf = Transform(54.0, 54.0, CONTENT_CENTER[0], CONTENT_CENTER[1], 0.19)
    out = VECTOR_HEAD
    out += (
        '    <path android:pathData="M8,54 a46,46 0 1,0 92,0 a46,46 0 1,0 -92,0 Z">\n'
        '        <aapt:attr name="android:fillColor">\n'
        '            <gradient android:type="linear"\n'
        '                android:startX="8" android:startY="8"\n'
        '                android:endX="100" android:endY="100">\n'
        '                <item android:color="#1279E8" android:offset="0" />\n'
        '                <item android:color="#004A96" android:offset="1" />\n'
        '            </gradient>\n'
        '        </aapt:attr>\n'
        '    </path>\n'
    )
    out += sheet_layers(tf, "    ", include_shadow=False)
    out += "</vector>\n"
    return out


def main():
    os.makedirs(DESIGN, exist_ok=True)
    # 1. SVG 源文件 + PNG 预览
    with open(os.path.join(DESIGN, "icon.svg"), "w", encoding="utf-8") as fp:
        fp.write(build_svg())
    render_png(512).save(os.path.join(DESIGN, "icon-512.png"))
    render_badge_png(256).save(os.path.join(DESIGN, "splash-logo-preview.png"))

    # 2. Android 矢量图
    drawable_dir = os.path.join(RES, "drawable")
    with open(os.path.join(drawable_dir, "ic_launcher_background.xml"), "w", encoding="utf-8") as fp:
        fp.write(build_launcher_background_xml())
    with open(os.path.join(drawable_dir, "ic_launcher_foreground.xml"), "w", encoding="utf-8") as fp:
        fp.write(build_launcher_foreground_xml())
    with open(os.path.join(drawable_dir, "ic_splash_logo.xml"), "w", encoding="utf-8") as fp:
        fp.write(build_splash_logo_xml())

    # 3. 旧版 PNG 图标（API 24/25）
    for density, size in DENSITIES:
        folder = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)
        for old in ("ic_launcher.webp", "ic_launcher.png", "ic_launcher_round.webp", "ic_launcher_round.png"):
            old_path = os.path.join(folder, old)
            if os.path.exists(old_path):
                os.remove(old_path)
        render_png(size, round_icon=False).save(os.path.join(folder, "ic_launcher.png"))
        render_png(size, round_icon=True).save(os.path.join(folder, "ic_launcher_round.png"))
    print("Icons generated.")


if __name__ == "__main__":
    main()
