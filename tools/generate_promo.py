from __future__ import annotations

import functools
import math
import random
import subprocess
import sys
import time
import wave
from pathlib import Path

import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
BRAND = ROOT / "src" / "main" / "resources" / "brand"
SHOTS = ROOT / "docs" / "screenshots"
PROMO = ROOT / "promo"
ASSETS = PROMO / "assets"
AUDIO_DIR = PROMO / "audio"
for directory in (PROMO, ASSETS, AUDIO_DIR):
    directory.mkdir(parents=True, exist_ok=True)

W, H, FPS = 1920, 1080, 30
OVERLAP = 0.72

# Palette
DARK = (5, 27, 33)
DARK_2 = (8, 55, 58)
INK = (10, 35, 43)
TEAL = (20, 152, 134)
MINT = (74, 224, 194)
MINT_L = (176, 247, 228)
AMBER = (247, 178, 81)
AMBER_L = (255, 220, 155)
IVORY = (246, 251, 249)
SLATE = (53, 78, 87)
MUTED = (112, 139, 145)
WHITE = (255, 255, 255)


def clamp(x, lo=0.0, hi=1.0):
    return max(lo, min(hi, x))


def lerp(a, b, t):
    return a + (b - a) * t


def mix(c1, c2, t):
    t = clamp(t)
    return tuple(int(round(lerp(c1[i], c2[i], t))) for i in range(3))


def ease_out(t):
    t = clamp(t)
    return 1 - (1 - t) ** 3


def ease_in(t):
    t = clamp(t)
    return t ** 3


def ease_io(t):
    t = clamp(t)
    return 4 * t * t * t if t < 0.5 else 1 - ((-2 * t + 2) ** 3) / 2


def ease_back(t, s=1.35):
    t = clamp(t)
    u = t - 1
    return 1 + (s + 1) * u ** 3 + s * u ** 2


def fade_alpha(t, start, duration):
    return ease_io(clamp((t - start) / max(duration, 1e-6)))


def pulse(t, start, duration):
    x = clamp((t - start) / duration)
    return math.sin(math.pi * x) if 0 < x < 1 else 0.0


@functools.lru_cache(maxsize=256)
def font(size: int, bold=True, latin=False, light=False):
    if latin:
        path = r"C:\Windows\Fonts\bahnschrift.ttf"
    elif light:
        path = r"C:\Windows\Fonts\msyhl.ttc"
    else:
        path = r"C:\Windows\Fonts\msyhbd.ttc" if bold else r"C:\Windows\Fonts\msyh.ttc"
    return ImageFont.truetype(path, size)


def text_width(text, f):
    return int(f.getlength(text))


def draw_text(layer, xy, text, f, fill, anchor="la", alpha=1.0, shadow=False):
    if alpha <= 0.01:
        return
    d = ImageDraw.Draw(layer)
    a = int(255 * clamp(alpha))
    if shadow:
        d.text((xy[0] + 2, xy[1] + 5), text, font=f, fill=(0, 12, 18, int(a * 0.36)), anchor=anchor)
    d.text(xy, text, font=f, fill=(*fill[:3], a), anchor=anchor)


def draw_tracked_text(layer, x, y, text, f, fill, spacing=12, alpha=1.0, center=False):
    widths = [text_width(ch, f) for ch in text]
    total = sum(widths) + spacing * max(0, len(text) - 1)
    if center:
        x -= total / 2
    d = ImageDraw.Draw(layer)
    cursor = x
    a = int(255 * clamp(alpha))
    for ch, w in zip(text, widths):
        d.text((cursor, y), ch, font=f, fill=(*fill[:3], a))
        cursor += w + spacing


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255)
    return mask


def with_alpha(image: Image.Image, alpha: float):
    if alpha >= 0.999:
        return image
    out = image.copy()
    a = out.getchannel("A").point(lambda v: int(v * clamp(alpha)))
    out.putalpha(a)
    return out


def paste_transformed(base, layer, cx, cy, scale=1.0, angle=0.0, alpha=1.0):
    if alpha <= 0.005 or scale <= 0.005:
        return
    img = layer
    if abs(scale - 1.0) > 0.002:
        img = img.resize((max(1, int(img.width * scale)), max(1, int(img.height * scale))), Image.Resampling.LANCZOS)
    if abs(angle) > 0.01:
        img = img.rotate(angle, resample=Image.Resampling.BICUBIC, expand=True)
    if alpha < 0.995:
        img = with_alpha(img, alpha)
    base.paste(img, (int(round(cx - img.width / 2)), int(round(cy - img.height / 2))), img)


@functools.lru_cache(maxsize=8)
def gradient_background(kind="dark"):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    if kind == "dark":
        top, bottom = np.array([4, 24, 31], np.float32), np.array([7, 54, 57], np.float32)
        arr = top[None, None, :] + (bottom - top)[None, None, :] * (yy / H)[..., None]
        glows = [(350, 190, 580, 460, (17, 138, 126), 0.28), (1540, 380, 650, 470, (16, 108, 112), 0.25),
                 (1260, 920, 520, 360, (247, 178, 81), 0.105), (720, 760, 430, 300, (56, 213, 187), 0.09)]
    elif kind == "light":
        top, bottom = np.array([248, 252, 250], np.float32), np.array([226, 242, 237], np.float32)
        arr = top[None, None, :] + (bottom - top)[None, None, :] * (yy / H)[..., None]
        glows = [(240, 140, 620, 500, (147, 233, 212), 0.36), (1720, 780, 640, 480, (247, 193, 105), 0.16),
                 (1450, 80, 460, 320, (31, 160, 148), 0.105)]
    elif kind == "warm":
        top, bottom = np.array([11, 31, 39], np.float32), np.array([33, 48, 45], np.float32)
        arr = top[None, None, :] + (bottom - top)[None, None, :] * (yy / H)[..., None]
        glows = [(360, 560, 620, 500, (231, 143, 58), 0.17), (1610, 250, 610, 470, (20, 152, 134), 0.18),
                 (950, 970, 580, 340, (77, 213, 186), 0.10)]
    else:  # midnight command center
        top, bottom = np.array([4, 20, 30], np.float32), np.array([8, 41, 53], np.float32)
        arr = top[None, None, :] + (bottom - top)[None, None, :] * (yy / H)[..., None]
        glows = [(980, 560, 720, 620, (18, 148, 139), 0.23), (360, 870, 500, 370, (71, 100, 220), 0.11),
                 (1630, 210, 430, 340, (247, 178, 81), 0.09)]
    for cx, cy, rx, ry, col, strength in glows:
        g = np.exp(-(((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2))
        arr += g[..., None] * np.array(col, np.float32)[None, None, :] * strength
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")


def background(kind="dark"):
    return gradient_background(kind).copy()


_rng = random.Random(20261223)
PARTICLES = [(_rng.random(), _rng.random(), _rng.random(), _rng.random(), _rng.random()) for _ in range(72)]


def draw_particles(layer, t, dark=True, count=52, drift=1.0):
    d = ImageDraw.Draw(layer)
    for i, (ux, uy, speed, size, phase) in enumerate(PARTICLES[:count]):
        x = (ux * W + math.sin(t * 0.22 * speed + phase * 6.28) * 38 * drift + t * 11 * speed) % W
        y = (uy * H - t * (6 + speed * 9) * drift) % H
        tw = 0.45 + 0.55 * (0.5 + 0.5 * math.sin(t * 1.6 + phase * 9))
        if dark:
            col = (92, 231, 204, int((22 + 42 * tw) * size))
        else:
            col = (24, 150, 136, int((18 + 30 * tw) * size))
        r = 1 + int(size * 3.4)
        d.ellipse((x - r, y - r, x + r, y + r), fill=col)


@functools.lru_cache(maxsize=4)
def raw_logo(size):
    return Image.open(BRAND / "xiaoyibang-logo.png").convert("RGBA").resize((size, size), Image.Resampling.LANCZOS)


def draw_logo_with_rings(base, t, cx, cy, size, alpha=1.0, energy=True):
    if energy:
        lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(lay)
        for j in range(3):
            r = size * (0.68 + 0.16 * j + 0.035 * math.sin(t * 1.7 + j))
            a = int((68 - j * 15) * alpha)
            box = (cx - r, cy - r, cx + r, cy + r)
            d.ellipse(box, outline=(91, 235, 207, max(0, a)), width=max(1, 3 - j))
        for j in range(2):
            r = size * (0.79 + 0.06 * j)
            start = (t * (55 if j == 0 else -38) + j * 130) % 360
            d.arc((cx - r, cy - r, cx + r, cy + r), start, start + 88, fill=(247, 190, 98, int(145 * alpha)), width=3)
        base.alpha_composite(lay)
    logo = raw_logo(size)
    paste_transformed(base, logo, cx, cy, alpha=alpha)


@functools.lru_cache(maxsize=16)
def window_layer(path_string, width, radius=22, crop_top=36, pad=42):
    src = Image.open(path_string).convert("RGB")
    if crop_top > 0 and src.height - crop_top > 400:
        src = src.crop((0, crop_top, src.width, src.height))
    height = int(round(src.height * width / src.width))
    img = src.resize((width, height), Image.Resampling.LANCZOS).convert("RGBA")
    mask = rounded_mask((width, height), radius)
    img.putalpha(mask)
    canvas = Image.new("RGBA", (width + pad * 2, height + pad * 2), (0, 0, 0, 0))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle((pad, pad + 16, pad + width, pad + height + 18), radius=radius, fill=(1, 22, 27, 105))
    shadow = shadow.filter(ImageFilter.GaussianBlur(24))
    canvas.alpha_composite(shadow)
    canvas.alpha_composite(img, (pad, pad))
    d = ImageDraw.Draw(canvas)
    d.rounded_rectangle((pad, pad, pad + width - 1, pad + height - 1), radius=radius,
                        outline=(255, 255, 255, 88), width=2)
    return canvas


def window(path, width, radius=22, crop_top=36):
    return window_layer(str(path), width, radius, crop_top)


def draw_glow_dot(layer, x, y, radius, color, alpha=1.0):
    d = ImageDraw.Draw(layer)
    for r, f in [(radius * 3.0, 0.08), (radius * 2.1, 0.14), (radius * 1.45, 0.22), (radius, 0.88)]:
        d.ellipse((x - r, y - r, x + r, y + r), fill=(*color, int(255 * f * alpha)))


# ---------------------------------------------------------------------------
# Original soundtrack: warm pads, plucked arpeggio, soft beat, risers/impacts
# ---------------------------------------------------------------------------
SR = 48000
BPM = 98.0
BEAT = 60.0 / BPM
BAR = BEAT * 4


def smooth_env(n, attack, release):
    env = np.ones(n, np.float32)
    a = min(n, max(1, int(attack * SR)))
    r = min(n, max(1, int(release * SR)))
    env[:a] *= np.sin(np.linspace(0, math.pi / 2, a, dtype=np.float32)) ** 2
    env[-r:] *= np.cos(np.linspace(0, math.pi / 2, r, dtype=np.float32)) ** 2
    return env


def build_soundtrack(duration, boundaries):
    n = int(round(duration * SR))
    pad_l = np.zeros(n, np.float32)
    pad_r = np.zeros(n, np.float32)
    plk_l = np.zeros(n, np.float32)
    plk_r = np.zeros(n, np.float32)
    mix_l = np.zeros(n, np.float32)
    mix_r = np.zeros(n, np.float32)
    rng = np.random.default_rng(20261223)

    # Uplifting D-major progression: D / Bm / G / A
    chords = [
        [146.83, 185.00, 220.00],
        [123.47, 146.83, 185.00],
        [98.00, 123.47, 146.83],
        [110.00, 138.59, 164.81],
    ]

    bar_count = int(math.ceil(duration / BAR)) + 1
    for bi in range(bar_count):
        start = bi * BAR
        if start >= duration:
            break
        length = BAR + 0.44
        count = min(n - int(start * SR), int(length * SR))
        if count <= 0:
            continue
        tt = np.arange(count, dtype=np.float32) / SR
        env = smooth_env(count, 0.36, 0.58)
        chord = chords[bi % 4]
        for note_index, freq in enumerate(chord):
            sig = np.zeros(count, np.float32)
            for detune, gain in [(-0.0027, 0.34), (0.0, 0.48), (0.0029, 0.34)]:
                f = freq * (1 + detune)
                vibrato = 1 + 0.0015 * np.sin(2 * math.pi * (4.6 + note_index * 0.25) * tt)
                phase = 2 * math.pi * f * np.cumsum(vibrato) / SR
                sig += gain * (np.sin(phase) + 0.22 * np.sin(phase * 2) + 0.07 * np.sin(phase * 3))
            sig *= env * 0.046
            pan = (-0.52, 0.0, 0.52)[note_index]
            gl, gr = math.sqrt((1 - pan) * 0.5), math.sqrt((1 + pan) * 0.5)
            i0 = int(start * SR)
            pad_l[i0:i0 + count] += sig * gl
            pad_r[i0:i0 + count] += sig * gr

        # Plucked arpeggio, eighth notes
        pattern = [0, 1, 2, 1, 0, 2, 1, 2]
        for k, idx in enumerate(pattern):
            ts = start + k * BEAT / 2
            if ts >= duration - 0.1:
                continue
            freq = chord[idx] * (2 if idx != 1 else 4)
            ln = min(n - int(ts * SR), int(0.62 * SR))
            if ln <= 0:
                continue
            t = np.arange(ln, dtype=np.float32) / SR
            phase = 2 * math.pi * freq * t
            sig = (np.sin(phase) + 0.34 * np.sin(2 * phase) + 0.12 * np.sin(3 * phase))
            sig *= np.exp(-t / 0.17) * (1 - np.exp(-t / 0.006)) * (0.077 if k % 2 else 0.064)
            pan = (-0.42 if k % 2 == 0 else 0.42)
            gl, gr = math.sqrt((1 - pan) * 0.5), math.sqrt((1 + pan) * 0.5)
            i0 = int(ts * SR)
            plk_l[i0:i0 + ln] += sig * gl
            plk_r[i0:i0 + ln] += sig * gr

    # Lush ping-pong echoes on the plucks.
    for delay, gain in [(BEAT * 0.5, 0.24), (BEAT, 0.16), (BEAT * 1.5, 0.105), (BEAT * 2, 0.065)]:
        sh = int(delay * SR)
        if sh >= n:
            continue
        mix_l[sh:] += plk_r[:-sh] * gain
        mix_r[sh:] += plk_l[:-sh] * gain
    mix_l += plk_l
    mix_r += plk_r

    # Soft electronic beat enters after the opening reveal.
    beat_index = int(math.ceil(4.55 / BEAT))
    while beat_index * BEAT < duration - 1.3:
        ts = beat_index * BEAT
        accent = 1.0 if beat_index % 4 in (1, 3) else 0.82
        ln = min(n - int(ts * SR), int(0.46 * SR))
        t = np.arange(ln, dtype=np.float32) / SR
        phase = 2 * math.pi * (45 * t + 86 * 0.045 * (1 - np.exp(-t / 0.045)))
        kick = np.sin(phase) * np.exp(-t / 0.19) * (1 - np.exp(-t / 0.002))
        click = rng.standard_normal(min(ln, 220)).astype(np.float32) * np.exp(-np.arange(min(ln, 220)) / 35.0) * 0.08
        kick[:len(click)] += click
        i0 = int(ts * SR)
        mix_l[i0:i0 + ln] += kick * 0.39 * accent
        mix_r[i0:i0 + ln] += kick * 0.39 * accent

        # Sub bass follows the chord root.
        root = chords[int(ts / BAR) % 4][0] / 2
        bs = (np.sin(2 * math.pi * root * t) + 0.16 * np.sin(2 * math.pi * root * 2 * t))
        bs *= np.exp(-t / 0.29) * (1 - np.exp(-t / 0.018)) * 0.16
        mix_l[i0:i0 + ln] += bs
        mix_r[i0:i0 + ln] += bs

        # Soft clap / snap on beats 2 and 4.
        if beat_index % 4 in (1, 3) and ts > 8.0:
            ln2 = min(n - int(ts * SR), int(0.3 * SR))
            tt = np.arange(ln2, dtype=np.float32) / SR
            noise = rng.standard_normal(ln2).astype(np.float32)
            noise = np.concatenate(([0.0], np.diff(noise))).astype(np.float32)
            clap = noise * np.exp(-tt / 0.075) * 0.12 + np.sin(2 * math.pi * 185 * tt) * np.exp(-tt / 0.055) * 0.05
            # three micro-bursts for a layered clap
            clap += np.roll(clap, int(0.018 * SR)) * 0.45
            i1 = int(ts * SR)
            mix_l[i1:i1 + ln2] += clap * 0.70
            mix_r[i1:i1 + ln2] += clap * 0.74

        # Off-beat hats, subtle 16th shimmer.
        for sub, amp in [(0.5, 0.036), (0.25, 0.013), (0.75, 0.015)]:
            hs = ts + BEAT * sub
            if hs >= duration - 1.0:
                continue
            lh = min(n - int(hs * SR), int(0.095 * SR))
            th = np.arange(lh, dtype=np.float32) / SR
            nh = rng.standard_normal(lh).astype(np.float32)
            nh = np.concatenate(([0.0], np.diff(nh))).astype(np.float32)
            hat = nh * np.exp(-th / 0.022) * amp
            ih = int(hs * SR)
            mix_l[ih:ih + lh] += hat * 0.82
            mix_r[ih:ih + lh] += hat
        beat_index += 1

    # Transition whooshes and soft impacts at scene boundaries.
    for j, boundary in enumerate(boundaries):
        if boundary <= 0.2 or boundary >= duration - 0.4:
            continue
        length = 0.82
        ln = int(length * SR)
        start = boundary - length
        i0 = max(0, int(start * SR))
        tt = np.arange(ln, dtype=np.float32) / SR
        u = tt / length
        noise = rng.standard_normal(ln).astype(np.float32)
        # moving-average removal gives a bright airy sweep
        kernel = 19
        low = np.convolve(noise, np.ones(kernel, np.float32) / kernel, mode="same")
        air = noise - low
        env = np.sin(np.linspace(0, math.pi / 2, ln, dtype=np.float32)) ** 2.2 * np.exp(-np.maximum(0, tt - 0.64) / 0.07)
        whoosh = air * env * 0.065
        # gentle stereo pan following the sweep
        pan = np.linspace(-0.45, 0.45, ln, dtype=np.float32)
        wl = whoosh * np.sqrt((1 - pan) * 0.5)
        wr = whoosh * np.sqrt((1 + pan) * 0.5)
        end = min(n, i0 + ln)
        sl = end - i0
        mix_l[i0:end] += wl[:sl]
        mix_r[i0:end] += wr[:sl]

        # low cinematic hit on alternating transitions
        if j % 2 == 0:
            li = min(n - int(boundary * SR), int(0.5 * SR))
            th = np.arange(li, dtype=np.float32) / SR
            hit = np.sin(2 * math.pi * (54 * th + 12 * 0.06 * (1 - np.exp(-th / 0.06)))) * np.exp(-th / 0.24)
            ih = int(boundary * SR)
            mix_l[ih:ih + li] += hit * 0.13
            mix_r[ih:ih + li] += hit * 0.13

    # Opening riser into first beat.
    for ts, ln_s, strength in [(0.0, 1.35, 0.045), (3.65, 1.05, 0.085)]:
        ln = int(ln_s * SR)
        tt = np.arange(ln, dtype=np.float32) / SR
        noise = rng.standard_normal(ln).astype(np.float32)
        noise -= np.convolve(noise, np.ones(17, np.float32) / 17, mode="same")
        env = (tt / ln_s) ** 2.0
        sweep = np.sin(2 * math.pi * (180 * tt + 1200 * tt * tt / (2 * ln_s))) * 0.22
        sig = (noise * 0.75 + sweep) * env * strength
        i0 = int(ts * SR)
        e = min(n, i0 + ln)
        s = e - i0
        mix_l[i0:e] += sig[:s]
        mix_r[i0:e] += sig[:s] * 0.96

    mix_l += pad_l
    mix_r += pad_r

    # Stereo width / light crossfeed and smooth master fades.
    mid = (mix_l + mix_r) * 0.5
    side = (mix_l - mix_r) * 0.5
    side *= 1.12
    mix_l = mid + side
    mix_r = mid - side
    fade_in = int(0.65 * SR)
    fade_out = int(2.2 * SR)
    mix_l[:fade_in] *= np.linspace(0, 1, fade_in, dtype=np.float32)
    mix_r[:fade_in] *= np.linspace(0, 1, fade_in, dtype=np.float32)
    mix_l[-fade_out:] *= np.cos(np.linspace(0, math.pi / 2, fade_out, dtype=np.float32)) ** 2
    mix_r[-fade_out:] *= np.cos(np.linspace(0, math.pi / 2, fade_out, dtype=np.float32)) ** 2
    peak = max(float(np.max(np.abs(mix_l))), float(np.max(np.abs(mix_r))), 1e-6)
    gain = 0.94 / peak
    mix_l *= gain
    mix_r *= gain
    stereo = np.empty(n * 2, np.float32)
    stereo[0::2] = mix_l
    stereo[1::2] = mix_r
    pcm = (np.clip(stereo, -1, 1) * 32767).astype("<i2")
    wav_path = AUDIO_DIR / "xiaoyibang_promo_original_bgm.wav"
    with wave.open(str(wav_path), "wb") as wf:
        wf.setnchannels(2)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())
    return wav_path


# ---------------------------------------------------------------------------
# Motion-graphics scenes
# ---------------------------------------------------------------------------
def scene_opening(t, dur):
    base = background("dark")
    bgfx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(bgfx, t, dark=True, count=62, drift=1.1)
    base.alpha_composite(bgfx)
    cx, cy = 960, 352 + math.sin(t * 1.15) * 5

    # Particles spiral inward before the emblem comes alive.
    spark = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(spark)
    for i in range(30):
        u = (i / 30.0 + t * 0.03) % 1.0
        angle = i * 2.399 + t * (0.24 + i * 0.004)
        r = 110 + 360 * (1 - fade_alpha(t, 0.05 + i * 0.012, 1.3))
        x = cx + math.cos(angle) * r
        y = cy + math.sin(angle) * r * 0.58
        a = int(90 * (1 - clamp((t - 1.4) / 1.0)))
        sd.ellipse((x - 2, y - 2, x + 2, y + 2), fill=(108, 242, 214, max(0, a)))
    base.alpha_composite(spark)

    logo_a = fade_alpha(t, 0.18, 0.95)
    logo_s = lerp(0.58, 1.0, ease_back(clamp((t - 0.18) / 1.1))) + 0.012 * math.sin(t * 1.4)
    logo_angle = lerp(-9, 0, ease_out(clamp((t - 0.18) / 1.15)))
    if logo_a > 0:
        draw_logo_with_rings(base, t, cx, cy, 206, logo_a, energy=t > 0.5)
        paste_transformed(base, raw_logo(300), cx, cy, scale=logo_s * 0.69, angle=logo_angle, alpha=logo_a)

    bg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    # Kinetic wordmark, character by character.
    title = "校易帮"
    f_title = font(128, True)
    gap = 22
    widths = [text_width(ch, f_title) for ch in title]
    total = sum(widths) + gap * (len(title) - 1)
    x = (W - total) / 2
    d = ImageDraw.Draw(bg)
    for i, (ch, cw) in enumerate(zip(title, widths)):
        a = fade_alpha(t, 0.86 + i * 0.1, 0.55)
        yy = 592 + (1 - ease_out(clamp((t - 0.86 - i * 0.1) / 0.7))) * 34
        d.text((x, yy), ch, font=f_title, fill=(255, 255, 255, int(255 * a)), anchor="la")
        x += cw + gap
    sub_a = fade_alpha(t, 1.32, 0.65)
    draw_tracked_text(bg, W / 2, 754, "校园闲置流转与代取协同系统", font(34, True), MINT_L, spacing=4,
                      alpha=sub_a, center=True)
    tag_a = fade_alpha(t, 1.95, 0.65)
    draw_text(bg, (W / 2, 837), "让闲置流动  ·  让信任可见", font(28, False), AMBER_L, anchor="ma", alpha=tag_a)
    foot_a = fade_alpha(t, 2.3, 0.75)
    draw_tracked_text(bg, W / 2, 948, "CAMPUS CIRCULATION  ·  TRUSTED COLLABORATION", font(18, False, latin=True),
                      (140, 192, 187), spacing=6, alpha=foot_a * 0.8, center=True)
    # Thin animated accent line.
    p = fade_alpha(t, 1.55, 1.15)
    line_w = int(240 * p)
    d.rounded_rectangle((W // 2 - line_w // 2, 708, W // 2 + line_w // 2, 712), radius=2,
                        fill=(75, 225, 196, int(210 * p)))
    base.alpha_composite(bg)
    return base


@functools.lru_cache(maxsize=3)
def problem_card(kind):
    width, height = 430, 390
    pad = 35
    layer = Image.new("RGBA", (width + pad * 2, height + pad * 2), (0, 0, 0, 0))
    shadow = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((pad, pad + 14, pad + width, pad + height + 16), radius=42,
                                            fill=(0, 16, 20, 115))
    shadow = shadow.filter(ImageFilter.GaussianBlur(24))
    layer.alpha_composite(shadow)
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = pad, pad, pad + width, pad + height
    d.rounded_rectangle((x0, y0, x1, y1), radius=42, fill=(255, 255, 255, 19), outline=(132, 224, 207, 80), width=2)
    d.rounded_rectangle((x0 + 35, y0 + 34, x0 + 145, y0 + 46), radius=6, fill=(247, 178, 81, 180))
    accent = AMBER if kind == "route" else MINT
    if kind == "book":
        # Stack of well-loved textbooks.
        for i, col in enumerate([(38, 111, 117), (45, 160, 143), (244, 175, 85)]):
            yy = y0 + 100 + i * 43
            xx = x0 + 102 + i * 7
            d.rounded_rectangle((xx, yy, xx + 220 - i * 10, yy + 34), radius=8, fill=(*col, 240))
            d.rounded_rectangle((xx + 16, yy + 6, xx + 25, yy + 28), radius=4, fill=(255, 255, 255, 150))
        d.ellipse((x0 + 252, y0 + 86, x0 + 320, y0 + 154), fill=(247, 178, 81, 55))
        d.text((x0 + 286, y0 + 121), "?", font=font(40, True), fill=(255, 215, 145, 255), anchor="mm")
        title, sub = "教材闲置", "读过的好书，不该停在角落"
    elif kind == "parcel":
        # Parcel box with a waiting clock.
        bx0, by0 = x0 + 106, y0 + 100
        d.rounded_rectangle((bx0, by0, bx0 + 190, by0 + 128), radius=14, fill=(40, 130, 123, 238))
        d.rectangle((bx0 + 82, by0, bx0 + 108, by0 + 128), fill=(255, 218, 145, 210))
        d.line((bx0, by0 + 40, bx0 + 190, by0 + 40), fill=(223, 255, 246, 90), width=3)
        clock_x, clock_y = x0 + 300, y0 + 185
        d.ellipse((clock_x - 53, clock_y - 53, clock_x + 53, clock_y + 53), fill=(247, 178, 81, 245))
        d.ellipse((clock_x - 43, clock_y - 43, clock_x + 43, clock_y + 43), fill=(28, 48, 49, 245))
        d.line((clock_x, clock_y, clock_x, clock_y - 25), fill=(255, 238, 198, 255), width=5)
        d.line((clock_x, clock_y, clock_x + 19, clock_y + 10), fill=(255, 238, 198, 255), width=5)
        title, sub = "快递滞留", "下课太晚，取件总差一步"
    else:
        # Zig-zag route with pulsing nodes.
        points = [(x0 + 84, y0 + 182), (x0 + 150, y0 + 110), (x0 + 222, y0 + 186), (x0 + 302, y0 + 104),
                  (x0 + 344, y0 + 124)]
        d.line(points, fill=(247, 184, 95, 230), width=10, joint="curve")
        for px, py in points:
            d.ellipse((px - 11, py - 11, px + 11, py + 11), fill=(255, 236, 190, 255))
        d.ellipse((points[-1][0] - 24, points[-1][1] - 24, points[-1][0] + 24, points[-1][1] + 24),
                  outline=(247, 184, 95, 100), width=4)
        title, sub = "顺路难帮", "想帮个忙，却总有顾虑"
    d.text((x0 + 50, y0 + 278), title, font=font(38, True), fill=(255, 255, 255, 245))
    d.text((x0 + 50, y0 + 332), sub, font=font(21, False), fill=(181, 211, 207, 225))
    return layer


def scene_problem(t, dur):
    base = background("warm")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=True, count=42, drift=0.8)
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.05, 0.6)
    d.rounded_rectangle((686, 76, 1234, 126), radius=25, fill=(247, 178, 81, int(36 * a0)),
                        outline=(247, 178, 81, int(110 * a0)), width=2)
    draw_text(layer, (960, 101), "校园日常  ·  三个真实瞬间", font(24, True), AMBER_L, anchor="mm", alpha=a0)
    a1 = fade_alpha(t, 0.25, 0.7)
    draw_text(layer, (960, 208), "闲置在角落，顺路却绕远。", font(72, True), WHITE, anchor="mm", alpha=a1, shadow=True)
    base.alpha_composite(layer)

    specs = [("book", 350, 526, -4.5, 0.35, -1), ("parcel", 960, 496, 2.2, 0.72, 1), ("route", 1570, 536, 4.3, 1.08, -1)]
    camera = (t - dur / 2) * 9
    for kind, cx, cy, rot, delay, direction in specs:
        a = fade_alpha(t, delay, 0.72)
        enter = ease_back(clamp((t - delay) / 0.9), 1.1)
        x = cx - camera + direction * 16 * math.sin(t * 0.7 + cx * 0.01)
        y = cy + (1 - enter) * 150 + math.sin(t * 1.25 + cx * 0.01) * 8
        ang = rot * (1 - ease_out(clamp((t - delay) / 1.05))) + direction * math.sin(t * 0.9 + cx) * 0.5
        paste_transformed(base, problem_card(kind), x, y, scale=0.95 + 0.015 * enter, angle=ang, alpha=a)

    # Insight line glides in after the three cards settle.
    pa = fade_alpha(t, 2.75, 0.62)
    if pa > 0:
        layer2 = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d2 = ImageDraw.Draw(layer2)
        width = int(990 * ease_out(clamp((t - 2.75) / 0.7)))
        x0 = W // 2 - width // 2
        d2.rounded_rectangle((x0, 840, x0 + width, 928), radius=44, fill=(3, 28, 34, int(172 * pa)),
                             outline=(105, 224, 203, int(95 * pa)), width=2)
        draw_text(layer2, (W // 2, 883), "如果，一次可信的连接就能解决？", font(39, True), MINT_L,
                  anchor="mm", alpha=pa)
        # moving light dot inside the capsule
        px = x0 + width * ((t * 0.28) % 1.0)
        d2.ellipse((px - 4, 880, px + 4, 888), fill=(255, 234, 181, int(180 * pa)))
        base.alpha_composite(layer2)
    return base


def scene_solution(t, dur):
    base = background("light")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=False, count=36, drift=0.7)
    # Soft moving aurora bands.
    d0 = ImageDraw.Draw(fx)
    for i in range(3):
        y = 720 + i * 80 + math.sin(t * 0.55 + i) * 45
        d0.ellipse((-300 + i * 150, y, 1300 + i * 260, y + 320), fill=(49, 193, 168, 13 + i * 4))
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    a0 = fade_alpha(t, 0.02, 0.55)
    draw_tracked_text(layer, 960, 74, "ONE PLATFORM  ·  TWO CAMPUS SCENARIOS", font(19, True, latin=True), TEAL,
                      spacing=6, alpha=a0, center=True)
    a1 = fade_alpha(t, 0.16, 0.68)
    draw_text(layer, (960, 151), "一个平台，连接两种校园需求", font(69, True), INK, anchor="mm", alpha=a1)
    base.alpha_composite(layer)

    # Product window floats in and keeps drifting in depth.
    win = window(ASSETS / "dashboard.jpg", 1210, radius=24, crop_top=36)
    enter = ease_out(clamp((t - 0.12) / 1.1))
    scale = lerp(0.84, 1.0, enter) + 0.012 * math.sin(t * 0.8)
    angle = lerp(-3.4, -0.6, enter) + 0.35 * math.sin(t * 0.72)
    cx = 960 + lerp(0, 18, enter) + 8 * math.sin(t * 0.6)
    cy = 571 + (1 - enter) * 92 + 9 * math.sin(t * 1.05) - (t / dur) * 8
    paste_transformed(base, win, cx, cy, scale=scale, angle=angle, alpha=enter)

    # Annotation cards with animated connector lines and travelling packets.
    panels = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dp = ImageDraw.Draw(panels)
    cards = [
        ("闲置流转", "图文发布  ·  智能筛选  ·  担保下单", 105, 350, TEAL, MINT, 1.0, -1),
        ("代取协同", "顺路接单  ·  状态推进  ·  准时履约", 1410, 628, AMBER, AMBER_L, 1.38, 1),
    ]
    for title, sub, cx, cy, col, soft, delay, direction in cards:
        a = fade_alpha(t, delay, 0.6)
        if a <= 0:
            continue
        enter_x = (1 - ease_out(clamp((t - delay) / 0.72))) * (130 * direction)
        x = cx + enter_x
        y = cy + math.sin(t * 1.2 + cx) * 6
        shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle((x - 4, y + 14, x + 384, y + 166), radius=28, fill=(0, 40, 42, 45))
        shadow = shadow.filter(ImageFilter.GaussianBlur(15))
        base.alpha_composite(shadow)
        dp.rounded_rectangle((x, y, x + 380, y + 152), radius=28, fill=(255, 255, 255, int(238 * a)),
                             outline=(*mix(col, WHITE, 0.55), int(150 * a)), width=2)
        dp.ellipse((x + 28, y + 30, x + 72, y + 74), fill=(*col, int(225 * a)))
        dp.ellipse((x + 43, y + 45, x + 57, y + 59), fill=(255, 255, 255, int(245 * a)))
        draw_text(panels, (x + 90, y + 38), title, font(31, True), INK, alpha=a)
        draw_text(panels, (x + 30, y + 98), sub, font(19, False), SLATE, alpha=a * 0.92)
        # Connector path and travelling pulse
        start_x = x + 380 if direction < 0 else x
        start_y = y + 77
        end_x = 642 if direction < 0 else 1292
        end_y = 461 if direction < 0 else 692
        line_a = fade_alpha(t, delay + 0.35, 0.5)
        if line_a > 0:
            dp.line((start_x, start_y, end_x, end_y), fill=(*col, int(100 * line_a)), width=2)
            u = (t * 0.52 + (0.2 if direction < 0 else 0.55)) % 1.0
            px = lerp(start_x, end_x, u)
            py = lerp(start_y, end_y, u)
            draw_glow_dot(panels, px, py, 4, col, line_a)
    base.alpha_composite(panels)

    # Bottom value chips rise in sequence.
    chips = [("实名可信", 668), ("担保记账", 960), ("协同流转", 1252)]
    for i, (label, cx) in enumerate(chips):
        a = fade_alpha(t, 1.65 + i * 0.19, 0.55)
        if a <= 0:
            continue
        yy = 996 - (1 - ease_out(clamp((t - 1.65 - i * 0.19) / 0.55))) * 24
        lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        dl = ImageDraw.Draw(lay)
        dl.rounded_rectangle((cx - 126, yy - 29, cx + 126, yy + 29), radius=29,
                             fill=(6, 43, 47, int(220 * a)), outline=(91, 225, 202, int(120 * a)), width=2)
        draw_text(lay, (cx, yy - 1), label, font(24, True), WHITE, anchor="mm", alpha=a)
        base.alpha_composite(lay)
    return base


def draw_cursor(layer, x, y, alpha=1.0, press=0.0):
    if alpha <= 0.01:
        return
    a = int(255 * clamp(alpha))
    d = ImageDraw.Draw(layer)
    s = 1.0 - 0.08 * press
    pts = [(x, y), (x + 4, y + 42 * s), (x + 14 * s, y + 32 * s), (x + 24 * s, y + 52 * s),
           (x + 34 * s, y + 47 * s), (x + 24 * s, y + 28 * s), (x + 39 * s, y + 27 * s)]
    d.polygon([(px + 3, py + 5) for px, py in pts], fill=(0, 20, 25, int(90 * alpha)))
    d.polygon(pts, fill=(255, 255, 255, a), outline=(10, 38, 45, a))
    d.line(pts + [pts[0]], fill=(13, 44, 50, a), width=3)


def scene_market(t, dur):
    base = background("light")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=False, count=34, drift=0.75)
    fd = ImageDraw.Draw(fx)
    # Slow turquoise ribbon in the background.
    for j in range(3):
        yy = 700 + j * 110 + math.sin(t * 0.5 + j * 0.8) * 80
        fd.ellipse((-460 + j * 300, yy, 1500 + j * 180, yy + 300), fill=(51, 191, 166, 11 + j * 3))
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.02, 0.55)
    d.rounded_rectangle((100, 68, 342, 116), radius=24, fill=(15, 124, 113, int(28 * a0)),
                        outline=(15, 124, 113, int(100 * a0)), width=2)
    draw_text(layer, (221, 91), "01  闲置流转", font(23, True), TEAL, anchor="mm", alpha=a0)
    draw_text(layer, (98, 143), "好物不闲置，交易更安心", font(67, True), INK, alpha=fade_alpha(t, 0.12, 0.62))
    draw_text(layer, (101, 220), "从图文发布到担保确认，每一步都清晰可见", font(24, False), SLATE,
              alpha=fade_alpha(t, 0.35, 0.62))
    base.alpha_composite(layer)

    # Main product window with a slow camera push toward the purchase action.
    win = window(ASSETS / "market.jpg", 1220, radius=24, crop_top=36)
    enter = ease_out(clamp(t / 0.95))
    zoom = 1 + 0.032 * ease_io(clamp((t - 0.8) / (dur - 0.8)))
    cx = 748 + 16 * ease_io(clamp((t - 0.8) / (dur - 0.8))) + 5 * math.sin(t * 0.75)
    cy = 615 + (1 - enter) * 52 + 7 * math.sin(t * 1.03) - 4 * (t / dur)
    angle = lerp(-2.1, -0.25, ease_out(clamp(t / 1.1))) + 0.22 * math.sin(t * 0.68)
    paste_transformed(base, win, cx, cy, scale=(0.94 + 0.06 * enter) * zoom, angle=angle, alpha=enter)

    # Floating operating cursor: glide, click, ripple.
    cursor_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cur_a = fade_alpha(t, 1.05, 0.4) * (1 - fade_alpha(t, 5.35, 0.5))
    u = ease_io(clamp((t - 1.15) / 1.72))
    # Small arc toward the purchase button.
    px = lerp(910, 1162, u) + math.sin(math.pi * u) * 58
    py = lerp(842, 910, u) - math.sin(math.pi * u) * 72
    click_time = 2.98
    press = pulse(t, click_time - 0.06, 0.16)
    if t >= click_time:
        for j in range(2):
            rt = (t - click_time - j * 0.17) / 0.7
            if 0 < rt < 1:
                rr = 18 + 82 * ease_out(rt)
                ImageDraw.Draw(cursor_layer).ellipse((1162 - rr, 910 - rr, 1162 + rr, 910 + rr),
                                                    outline=(*AMBER, int(180 * (1 - rt))), width=4)
    draw_cursor(cursor_layer, px, py, cur_a, press)
    base.alpha_composite(cursor_layer)

    # Confirmation toast rises from the click.
    ta = fade_alpha(t, click_time + 0.08, 0.38)
    if ta > 0:
        ty = 820 - (1 - ease_out(clamp((t - click_time - 0.08) / 0.5))) * 22
        tl = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        td = ImageDraw.Draw(tl)
        td.rounded_rectangle((772, ty, 1152, ty + 68), radius=24, fill=(7, 49, 53, int(236 * ta)),
                             outline=(91, 225, 202, int(150 * ta)), width=2)
        td.ellipse((796, ty + 19, 826, ty + 49), fill=(73, 220, 190, int(240 * ta)))
        td.line((804, ty + 34, 811, ty + 41, 820, ty + 29), fill=(255, 255, 255, int(250 * ta)), width=3)
        draw_text(tl, (842, ty + 32), "担保付款已冻结  ¥18.00", font(25, True), WHITE, anchor="lm", alpha=ta)
        base.alpha_composite(tl)

    # Three benefit cards enter one by one and react to the purchase.
    cards = [
        ("图文发布", "教材、数码与生活好物", "01"),
        ("校区筛选", "校区 · 分类 · 关键词", "02"),
        ("担保下单", "确认收货后才放款", "03"),
    ]
    for i, (title, sub, num) in enumerate(cards):
        delay = 0.68 + i * 0.3
        a = fade_alpha(t, delay, 0.56)
        if a <= 0:
            continue
        ent = ease_out(clamp((t - delay) / 0.72))
        x = 1432 + (1 - ent) * 140
        y = 322 + i * 168 + math.sin(t * 1.15 + i * 1.4) * 4
        active = i == 2 and t > click_time - 0.08
        glow = pulse(t, click_time, 0.8) if active else 0
        overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        od = ImageDraw.Draw(overlay)
        fill = (9, 75, 77, int((222 + 20 * glow) * a)) if active else (255, 255, 255, int(232 * a))
        outline = (*AMBER, int((160 + 70 * glow) * a)) if active else (182, 218, 211, int(170 * a))
        od.rounded_rectangle((x, y, x + 384, y + 138), radius=28, fill=fill, outline=outline, width=2 + int(glow * 2))
        accent = AMBER if active or i == 2 else TEAL
        od.rounded_rectangle((x + 24, y + 25, x + 88, y + 89), radius=20, fill=(*accent, int(230 * a)))
        draw_text(overlay, (x + 56, y + 56), num, font(23, True, latin=True), (255, 255, 255), anchor="mm", alpha=a)
        draw_text(overlay, (x + 112, y + 36), title, font(29, True), WHITE if active else INK, alpha=a)
        draw_text(overlay, (x + 112, y + 82), sub, font(18, False), MINT_L if active else SLATE, alpha=a * 0.94)
        if active:
            # Pulsing status ring on the chosen benefit.
            rr = 10 + 7 * (0.5 + 0.5 * math.sin(t * 5))
            od.ellipse((x + 329 - rr, y + 48 - rr, x + 329 + rr, y + 48 + rr),
                       outline=(255, 221, 153, int(230 * a)), width=3)
            od.ellipse((x + 322, y + 41, x + 336, y + 55), fill=(255, 225, 166, int(240 * a)))
        base.alpha_composite(overlay)
    return base


def scene_task(t, dur):
    base = background("dark")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=True, count=48, drift=0.92)
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.02, 0.55)
    d.rounded_rectangle((98, 72, 354, 120), radius=24, fill=(247, 178, 81, int(35 * a0)),
                        outline=(247, 178, 81, int(120 * a0)), width=2)
    draw_text(layer, (225, 95), "02  代取协同", font(23, True), AMBER_L, anchor="mm", alpha=a0)
    draw_text(layer, (96, 153), "顺路一单，", font(65, True), WHITE, alpha=fade_alpha(t, 0.12, 0.58), shadow=True)
    draw_text(layer, (96, 235), "让互助准时抵达", font(58, True), MINT_L, alpha=fade_alpha(t, 0.25, 0.58), shadow=True)
    draw_text(layer, (100, 326), "发布、接单、取送、确认，每一步都有序可循", font(22, False), (177, 211, 208),
              alpha=fade_alpha(t, 0.42, 0.6))
    base.alpha_composite(layer)

    # Workflow rail lights up continuously.
    rail = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rail)
    steps = ["发布任务", "抢单接单", "已取件", "已送达", "确认放款"]
    x_nodes, y_first, y_gap = 154, 449, 84
    progress = ease_io(clamp((t - 0.85) / 4.15)) * (len(steps) - 1)
    rd.line((x_nodes, y_first, x_nodes, y_first + y_gap * (len(steps) - 1)), fill=(83, 132, 134, 95), width=4)
    rd.line((x_nodes, y_first, x_nodes, y_first + y_gap * progress), fill=(*MINT, 235), width=5)
    for i, label in enumerate(steps):
        yy = y_first + i * y_gap
        reached = progress >= i - 0.03
        active = reached and progress < i + 0.45
        a = fade_alpha(t, 0.48 + i * 0.12, 0.4)
        if active:
            rr = 19 + 5 * (0.5 + 0.5 * math.sin(t * 5.2))
            rd.ellipse((x_nodes - rr - 4, yy - rr - 4, x_nodes + rr + 4, yy + rr + 4),
                       outline=(*AMBER, 160), width=3)
        col = AMBER if active else MINT if reached else (80, 110, 114)
        rd.ellipse((x_nodes - 16, yy - 16, x_nodes + 16, yy + 16), fill=(*col, int(240 * a)))
        if reached and not active:
            rd.line((x_nodes - 6, yy, x_nodes - 1, yy + 6, x_nodes + 8, yy - 6), fill=(6, 46, 46, int(245 * a)), width=3)
        draw_text(rail, (x_nodes + 38, yy - 2), label, font(26, True), WHITE if reached else (147, 170, 173),
                  anchor="lm", alpha=a * (1.0 if reached else 0.78))
    # Version lock badge.
    ba = fade_alpha(t, 1.55, 0.55)
    if ba > 0:
        by = 917 + math.sin(t * 1.3) * 3
        rd.rounded_rectangle((96, by, 538, by + 74), radius=24, fill=(247, 178, 81, int(30 * ba)),
                             outline=(247, 178, 81, int(165 * ba)), width=2)
        rd.ellipse((120, by + 20, 154, by + 54), fill=(*AMBER, int(230 * ba)))
        rd.line((137, by + 29, 137, by + 43), fill=(45, 45, 35, int(240 * ba)), width=4)
        rd.arc((127, by + 22, 147, by + 42), 180, 360, fill=(45, 45, 35, int(240 * ba)), width=3)
        draw_text(rail, (173, by + 36), "version 乐观锁  ·  仅一人接单成功", font(23, True), AMBER_L,
                  anchor="lm", alpha=ba)
    base.alpha_composite(rail)

    # Task hall window dances in from the right with soft parallax.
    win = window(ASSETS / "task-hall.jpg", 1160, radius=24, crop_top=36)
    ent = ease_out(clamp(t / 0.9))
    zoom = 1 + 0.018 * ease_io(clamp((t - 0.7) / (dur - 0.7)))
    cx = 1224 + (1 - ent) * 150 + 7 * math.sin(t * 0.72)
    cy = 579 + 8 * math.sin(t * 1.06) - 5 * (t / dur)
    ang = lerp(2.2, 0.25, ent) + 0.22 * math.sin(t * 0.61)
    paste_transformed(base, win, cx, cy, scale=(0.93 + 0.07 * ent) * zoom, angle=ang, alpha=ent)

    # Three runners race toward the same task; only one succeeds.
    agents = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ad = ImageDraw.Draw(agents)
    target_x, target_y = 1198, 535
    colors = [MINT, (99, 163, 255), AMBER]
    starts = [(1810, 360), (1840, 760), (1650, 880)]
    race_u = ease_io(clamp((t - 0.95) / 1.62))
    winner = 0
    for i, ((sx, sy), col) in enumerate(zip(starts, colors)):
        a = fade_alpha(t, 0.72 + i * 0.1, 0.35)
        if a <= 0:
            continue
        if i == winner:
            u = race_u
            x = lerp(sx, target_x, u)
            y = lerp(sy, target_y, u) - math.sin(math.pi * u) * 72
            alpha = a
        else:
            # Losers stall and dissolve after the winner lands.
            u = min(race_u, 0.68 - i * 0.05)
            x = lerp(sx, target_x, u) + (1 - u) * (20 if i == 1 else -10)
            y = lerp(sy, target_y, u) - math.sin(math.pi * u) * (55 + i * 15)
            alpha = a * (1 - fade_alpha(t, 2.48 + i * 0.08, 0.45))
        if alpha > 0.01:
            rr = 16 + 3 * math.sin(t * 4 + i)
            ad.ellipse((x - rr * 1.8, y - rr * 1.8, x + rr * 1.8, y + rr * 1.8), fill=(*col, int(30 * alpha)))
            ad.ellipse((x - rr, y - rr, x + rr, y + rr), fill=(*col, int(238 * alpha)), outline=(255, 255, 255, int(170 * alpha)), width=2)
            ad.text((x, y - 1), str(i + 1), font=font(17, True, latin=True), fill=(8, 35, 41, int(240 * alpha)), anchor="mm")
    # Success halo and label.
    success = fade_alpha(t, 2.36, 0.35)
    if success > 0:
        for j in range(2):
            rt = ((t - 2.36) * 0.7 + j * 0.45) % 1.0
            rr = 24 + 58 * rt
            ad.ellipse((target_x - rr, target_y - rr, target_x + rr, target_y + rr),
                       outline=(*MINT, int(170 * (1 - rt) * success)), width=3)
        ad.rounded_rectangle((target_x + 24, target_y - 53, target_x + 224, target_y - 12), radius=20,
                             fill=(6, 54, 56, int(226 * success)), outline=(*MINT, int(170 * success)), width=2)
        ad.text((target_x + 124, target_y - 33), "接单成功  ✓", font=font(20, True), fill=(*MINT_L, int(245 * success)), anchor="mm")
    base.alpha_composite(agents)
    return base


def cubic(p0, p1, p2, p3, t):
    u = 1 - t
    x = u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0]
    y = u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1]
    return x, y


def draw_bezier(d, points, fill, width=2, alpha=1.0):
    pts = [cubic(*points, i / 48.0) for i in range(49)]
    d.line(pts, fill=(*fill[:3], int(fill[3] * alpha) if len(fill) > 3 else int(255 * alpha)), width=width, joint="curve")


def scene_escrow(t, dur):
    base = background("midnight")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=True, count=54, drift=0.7)
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.02, 0.55)
    d.rounded_rectangle((790, 60, 1130, 108), radius=24, fill=(247, 178, 81, int(30 * a0)),
                        outline=(247, 178, 81, int(105 * a0)), width=2)
    draw_text(layer, (960, 84), "担保交易引擎", font(23, True), AMBER_L, anchor="mm", alpha=a0)
    draw_tracked_text(layer, 960, 126, "ESCROW  ·  TRUST  ·  TRACEABILITY", font(16, True, latin=True),
                      (107, 198, 190), spacing=5, alpha=0.8 * a0, center=True)
    draw_text(layer, (960, 204), "每一笔钱，都有清晰的去向", font(69, True), WHITE, anchor="mm",
              alpha=fade_alpha(t, 0.12, 0.6), shadow=True)
    base.alpha_composite(layer)

    # Animated flow paths.
    paths = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pd = ImageDraw.Draw(paths)
    path_pay = [(356, 575), (505, 485), (700, 490), (893, 574)]
    path_release = [(1035, 545), (1245, 350), (1430, 350), (1597, 422)]
    path_refund = [(1035, 592), (1260, 758), (1435, 770), (1597, 704)]
    pay_level = 0.20 + 0.24 * fade_alpha(t, 0.35, 0.5)
    draw_bezier(pd, path_pay, (*MINT, 255), 3, pay_level)
    rel_level = 0.10 + 0.22 * fade_alpha(t, 1.9, 0.5)
    draw_bezier(pd, path_release, (*MINT, 255), 3, rel_level)
    ref_level = 0.08 + 0.19 * fade_alpha(t, 2.9, 0.5)
    # Dashed refund path.
    pts = [cubic(*path_refund, i / 56.0) for i in range(57)]
    for i in range(0, len(pts) - 2, 3):
        pd.line(pts[i:i + 3], fill=(*AMBER, int(160 * ref_level / 0.27)), width=3)

    # Left wallet card.
    la = fade_alpha(t, 0.18, 0.58)
    lx, ly = 126, 462
    pd.rounded_rectangle((lx, ly, lx + 264, ly + 228), radius=34, fill=(255, 255, 255, int(18 * la)),
                         outline=(95, 225, 203, int(96 * la)), width=2)
    pd.ellipse((lx + 28, ly + 30, lx + 92, ly + 94), fill=(*TEAL, int(225 * la)))
    # wallet glyph
    pd.rounded_rectangle((lx + 43, ly + 50, lx + 82, ly + 79), radius=8, outline=(232, 255, 249, int(245 * la)), width=4)
    pd.ellipse((lx + 71, ly + 60, lx + 80, ly + 69), fill=(255, 222, 152, int(245 * la)))
    draw_text(paths, (lx + 112, ly + 45), "付款方", font(23, True), WHITE, alpha=la)
    draw_text(paths, (lx + 112, ly + 77), "可用 → 冻结", font(19, False), MINT_L, alpha=0.9 * la)
    draw_text(paths, (lx + 28, ly + 130), "balance", font(21, False, latin=True), (139, 186, 185), alpha=la)
    pay_done = ease_io(clamp((t - 0.55) / 1.42))
    amount = 50 * pay_done
    draw_text(paths, (lx + 215, ly + 171), f"− ¥{amount:05.2f}", font(35, True), AMBER_L, anchor="ra", alpha=la)
    draw_text(paths, (lx + 28, ly + 185), "可用余额减少", font(17, False), (154, 182, 184), alpha=la * pay_done)

    # Central escrow hub with rotating energy rings.
    ha = fade_alpha(t, 0.08, 0.66)
    hx, hy = 960, 574 + math.sin(t * 1.18) * 5
    for rr, aa, ww in [(147, 62, 2), (122, 94, 3), (96, 55, 2)]:
        pd.ellipse((hx - rr, hy - rr, hx + rr, hy + rr), outline=(91, 229, 204, int(aa * ha)), width=ww)
    for i in range(3):
        start = (t * (46 if i % 2 == 0 else -34) + i * 118) % 360
        rr = 122 + i * 14
        pd.arc((hx - rr, hy - rr, hx + rr, hy + rr), start, start + 74, fill=(*AMBER, int(188 * ha)), width=3)
    hub_pulse = 0.5 + 0.5 * math.sin(t * 3.0)
    pd.ellipse((hx - 93, hy - 93, hx + 93, hy + 93), fill=(8, 73, 74, int(225 * ha)))
    paste_transformed(paths, raw_logo(128), hx, hy - 12, scale=0.94 + 0.035 * hub_pulse, alpha=ha)
    draw_text(paths, (hx, hy + 77), "担保托管池", font(25, True), WHITE, anchor="mm", alpha=ha)
    draw_text(paths, (hx, hy + 112), "FROZEN", font(16, True, latin=True), MINT_L, anchor="mm", alpha=0.9 * ha)

    # Right outcome nodes.
    for idx, (cx, cy, title, sub, col, delay, icon) in enumerate([
        (1655, 410, "放款 RELEASE", "确认完成 · 履约到账", MINT, 1.48, "✓"),
        (1655, 715, "退款 REFUND", "取消或仲裁 · 原路退回", AMBER, 2.35, "↩"),
    ]):
        ra = fade_alpha(t, delay, 0.55)
        if ra <= 0:
            continue
        rx, ry = cx + (1 - ease_out(clamp((t - delay) / 0.65))) * 110, cy + math.sin(t * 1.25 + idx * 1.7) * 5
        pd.rounded_rectangle((rx - 190, ry - 78, rx + 190, ry + 78), radius=30, fill=(255, 255, 255, int(18 * ra)),
                             outline=(*col, int(120 * ra)), width=2)
        pd.ellipse((rx - 164, ry - 32, rx - 100, ry + 32), fill=(*col, int(225 * ra)))
        draw_text(paths, (rx - 132, ry), icon, font(31, True), (6, 42, 45), anchor="mm", alpha=ra)
        draw_text(paths, (rx - 79, ry - 30), title, font(25, True), WHITE, alpha=ra)
        draw_text(paths, (rx - 79, ry + 8), sub, font(18, False), (177, 211, 208), alpha=ra * 0.9)
    base.alpha_composite(paths)

    # Moving particles: payment coins, release and refund packets.
    flow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    if t > 0.38:
        for i in range(8):
            u = ((t - 0.38) * 0.54 + i / 8.0) % 1.0
            x, y = cubic(*path_pay, u)
            draw_glow_dot(flow, x, y, 7, AMBER if i % 3 == 0 else MINT_L, 0.92)
            if i % 3 == 0:
                ImageDraw.Draw(flow).text((x, y - 1), "¥", font=font(13, True), fill=(43, 50, 40, 245), anchor="mm")
    if t > 1.95:
        for i in range(6):
            u = ((t - 1.95) * 0.42 + i / 6.0) % 1.0
            x, y = cubic(*path_release, u)
            draw_glow_dot(flow, x, y, 5, MINT, 0.92)
    if t > 2.95:
        for i in range(5):
            u = ((t - 2.95) * 0.33 + i / 5.0) % 1.0
            x, y = cubic(*path_refund, u)
            draw_glow_dot(flow, x, y, 5, AMBER, 0.88)
    # Hub absorption pulse.
    ping = pulse(t, 0.52, 0.8) + pulse(t, 1.28, 0.8)
    if ping > 0:
        rr = 104 + 62 * ping
        ImageDraw.Draw(flow).ellipse((hx - rr, hy - rr, hx + rr, hy + rr),
                                     outline=(121, 240, 215, int(150 * ping)), width=4)
    base.alpha_composite(flow)

    # Technical assurance strip.
    bottom = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bottom)
    tags = [("条件互斥", 540, TEAL), ("版本幂等", 960, AMBER), ("流水可追溯", 1380, (94, 155, 255))]
    for i, (text, cx, col) in enumerate(tags):
        a = fade_alpha(t, 3.55 + i * 0.2, 0.55)
        if a <= 0:
            continue
        cy = 947 - (1 - ease_out(clamp((t - 3.55 - i * 0.2) / 0.55))) * 22
        w = 258 if i != 2 else 288
        bd.rounded_rectangle((cx - w // 2, cy - 34, cx + w // 2, cy + 34), radius=34,
                             fill=(5, 37, 43, int(210 * a)), outline=(*col, int(130 * a)), width=2)
        bd.ellipse((cx - w // 2 + 24, cy - 6, cx - w // 2 + 36, cy + 6), fill=(*col, int(240 * a)))
        draw_text(bottom, (cx + 10, cy - 1), text, font(23, True), WHITE, anchor="mm", alpha=a)
    draw_text(bottom, (960, 884), "WHERE escrow_status = FROZEN AND pay_version = ?", font(18, False, latin=True),
              (120, 180, 179), anchor="mm", alpha=fade_alpha(t, 3.15, 0.65) * 0.72)
    base.alpha_composite(bottom)
    return base


def scene_consumption(t, dur):
    base = background("light")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=False, count=32, drift=0.62)
    fd = ImageDraw.Draw(fx)
    for j in range(2):
        yy = 680 + j * 130 + math.sin(t * 0.46 + j) * 70
        fd.ellipse((-300 + j * 460, yy, 1600 + j * 120, yy + 310), fill=(73, 196, 169, 10 + j * 3))
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.02, 0.55)
    d.rounded_rectangle((98, 66, 390, 114), radius=24, fill=(15, 124, 113, int(28 * a0)),
                        outline=(15, 124, 113, int(105 * a0)), width=2)
    draw_text(layer, (244, 90), "04  个人消费仪表盘", font(22, True), TEAL, anchor="mm", alpha=a0)
    draw_text(layer, (96, 142), "看见趋势，读懂每一次校园消费", font(62, True), INK,
              alpha=fade_alpha(t, 0.12, 0.58))
    base.alpha_composite(layer)

    # Full app window enters with depth; camera then pushes into the live dashboard.
    win = window(ASSETS / "profile.jpg", 1390, radius=24, crop_top=36)
    ent = ease_out(clamp(t / 0.9))
    push = ease_io(clamp((t - 0.72) / 2.45))
    scale = (0.92 + 0.08 * ent) * lerp(1.0, 1.135, push)
    cx = lerp(978, 690, push) + 5 * math.sin(t * 0.72)
    cy = lerp(625, 579, push) + 6 * math.sin(t * 1.02) - 3 * (t / dur)
    angle = lerp(2.1, 0.15, ent) + lerp(-0.55, 0.18, push)
    paste_transformed(base, win, cx, cy, scale=scale, angle=angle, alpha=ent)

    # Light sweep travels across the dashboard after the push-in.
    sweep_u = ease_io(clamp((t - 2.65) / 1.05))
    if 0 < sweep_u < 1:
        sheen = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sheen)
        x = lerp(360, 1700, sweep_u)
        sd.polygon([(x, 185), (x + 115, 185), (x + 265, 940), (x + 150, 940)], fill=(255, 255, 255, 32))
        base.alpha_composite(sheen)

    # Three callout cards stack in the right margin and respond to the camera move.
    callouts = [
        ("近 30 天支出", "¥18.00", "担保消费透明汇总", AMBER, 0.95),
        ("7 天消费趋势", "动态柱状图", "消费起伏一眼看清", TEAL, 1.52),
        ("消费构成", "闲置 / 任务", "每一笔去向可追溯", (93, 141, 232), 2.08),
    ]
    for i, (title, value, sub, col, delay) in enumerate(callouts):
        a = fade_alpha(t, delay, 0.52)
        if a <= 0:
            continue
        ent_x = ease_out(clamp((t - delay) / 0.68))
        x = 1604 + (1 - ent_x) * 140
        y = 293 + i * 172 + math.sin(t * 1.25 + i * 1.4) * 4
        lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(lay)
        # connector to the dashboard
        ld.line((x, y + 62, x - 82, y + 62), fill=(*col, int(105 * a)), width=2)
        pulse_x = lerp(x, x - 82, (t * 0.65 + i * 0.27) % 1)
        ld.ellipse((pulse_x - 4, y + 58, pulse_x + 4, y + 66), fill=(*col, int(225 * a)))
        ld.rounded_rectangle((x, y, x + 274, y + 128), radius=28, fill=(255, 255, 255, int(235 * a)),
                             outline=(*mix(col, WHITE, 0.44), int(172 * a)), width=2)
        ld.rounded_rectangle((x + 20, y + 20, x + 28, y + 108), radius=4, fill=(*col, int(225 * a)))
        draw_text(lay, (x + 46, y + 21), title, font(20, True), SLATE, alpha=a)
        draw_text(lay, (x + 46, y + 48), value, font(31, True), INK, alpha=a)
        draw_text(lay, (x + 46, y + 91), sub, font(17, False), MUTED, alpha=a)
        base.alpha_composite(lay)
    return base


def scene_governance(t, dur):
    base = background("dark")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=True, count=46, drift=0.65)
    base.alpha_composite(fx)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a0 = fade_alpha(t, 0.02, 0.5)
    d.rounded_rectangle((704, 61, 1216, 109), radius=24, fill=(94, 155, 255, int(26 * a0)),
                        outline=(112, 173, 255, int(105 * a0)), width=2)
    draw_text(layer, (960, 85), "管理端  ·  全链路治理", font(23, True), (180, 214, 255), anchor="mm", alpha=a0)
    draw_text(layer, (960, 170), "让每一次互助，都有秩序", font(70, True), WHITE, anchor="mm",
              alpha=fade_alpha(t, 0.12, 0.6), shadow=True)
    base.alpha_composite(layer)

    # Rotating command radar.
    radar = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(radar)
    cx, cy = 565, 588 + math.sin(t * 1.1) * 4
    ra = fade_alpha(t, 0.12, 0.65)
    for rr in (126, 194, 262):
        rd.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), outline=(78, 205, 190, int(58 * ra)), width=2)
    for ang in range(0, 360, 30):
        r1, r2 = 122, 262
        a = math.radians(ang + t * 4)
        rd.line((cx + math.cos(a) * r1, cy + math.sin(a) * r1, cx + math.cos(a) * r2, cy + math.sin(a) * r2),
                fill=(84, 160, 170, int(34 * ra)), width=1)
    sweep = (t * 72) % 360
    for k in range(16):
        a1 = math.radians(sweep - k * 2.0)
        a2 = math.radians(sweep - (k + 1) * 2.0)
        pts = [(cx, cy), (cx + math.cos(a1) * 260, cy + math.sin(a1) * 260),
               (cx + math.cos(a2) * 260, cy + math.sin(a2) * 260)]
        rd.polygon(pts, fill=(76, 224, 196, int((18 - k) * 1.25 * ra)))
    rd.line((cx, cy, cx + math.cos(math.radians(sweep)) * 260, cy + math.sin(math.radians(sweep)) * 260),
            fill=(*MINT, int(155 * ra)), width=3)
    # Orbiting supervised objects.
    orbit_cols = [TEAL, AMBER, (94, 155, 255), (155, 128, 244), MINT]
    for i, col in enumerate(orbit_cols):
        rr = 194 if i % 2 == 0 else 262
        ang = math.radians(i * 72 + t * (28 if i % 2 == 0 else -22))
        px, py = cx + math.cos(ang) * rr, cy + math.sin(ang) * rr
        rd.ellipse((px - 18, py - 18, px + 18, py + 18), fill=(*col, int(42 * ra)))
        rd.ellipse((px - 8, py - 8, px + 8, py + 8), fill=(*col, int(242 * ra)), outline=(255, 255, 255, int(130 * ra)), width=1)
    # Center shield emblem.
    hub = 0.5 + 0.5 * math.sin(t * 2.8)
    rd.ellipse((cx - 91, cy - 91, cx + 91, cy + 91), fill=(8, 65, 70, int(238 * ra)))
    rd.ellipse((cx - 91, cy - 91, cx + 91, cy + 91), outline=(*MINT, int((115 + 80 * hub) * ra)), width=3)
    paste_transformed(radar, raw_logo(126), cx, cy - 1, scale=0.95 + 0.03 * hub, alpha=ra)
    base.alpha_composite(radar)

    # Four governance capabilities fan out as living interface cards.
    entries = [
        ("用户管理", "启用 / 禁用 · 信任分", "01", TEAL, 1202, 344, 0.62),
        ("内容审核", "违规物品 / 任务下架", "02", AMBER, 1570, 344, 0.83),
        ("投诉仲裁", "退款 / 放款 / 信用裁定", "03", (94, 155, 255), 1202, 560, 1.04),
        ("日志审计", "资金 / 信任 / 管理留痕", "04", (155, 128, 244), 1570, 560, 1.25),
    ]
    for title, sub, num, col, cx0, cy0, delay in entries:
        a = fade_alpha(t, delay, 0.54)
        if a <= 0:
            continue
        ent = ease_out(clamp((t - delay) / 0.66))
        x = cx0 + (1 - ent) * 120
        y = cy0 + math.sin(t * 1.18 + cx0 * 0.013) * 5
        lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(lay)
        ld.rounded_rectangle((x - 162, y - 83, x + 162, y + 83), radius=31, fill=(255, 255, 255, int(19 * a)),
                             outline=(*mix(col, WHITE, 0.28), int(122 * a)), width=2)
        ld.rounded_rectangle((x - 137, y - 52, x - 69, y + 16), radius=21, fill=(*col, int(225 * a)))
        draw_text(lay, (x - 103, y - 17), num, font(25, True, latin=True), (255, 255, 255), anchor="mm", alpha=a)
        draw_text(lay, (x - 48, y - 52), title, font(28, True), WHITE, alpha=a)
        draw_text(lay, (x - 48, y - 10), sub, font(18, False), (184, 211, 216), alpha=a * 0.93)
        # animated activity bars
        for k in range(3):
            bar = 34 + 30 * (0.5 + 0.5 * math.sin(t * (2.2 + k * 0.4) + k * 1.7 + cx0))
            ld.rounded_rectangle((x - 137 + k * 22, y + 48 - bar, x - 125 + k * 22, y + 48), radius=4,
                                 fill=(*col, int((165 + 60 * math.sin(t * 2 + k)) * a)))
        ld.ellipse((x + 118, y + 39, x + 130, y + 51), fill=(*MINT, int((150 + 100 * hub) * a)))
        base.alpha_composite(lay)

    footer = fade_alpha(t, 2.05, 0.62)
    draw_tracked_text(base, W / 2, 925, "权限校验  ·  过程留痕  ·  争议可仲裁", font(27, True), MINT_L,
                      spacing=2, alpha=footer, center=True)
    return base


def scene_closing(t, dur):
    base = background("dark")
    fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw_particles(fx, t, dark=True, count=62, drift=0.9)
    base.alpha_composite(fx)
    cx, cy = 960, 300 + math.sin(t * 1.05) * 4
    # Soft halo behind the emblem.
    halo = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    for rr, aa in [(230, 12), (190, 18), (150, 24)]:
        hd.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), fill=(70, 222, 195, aa))
    base.alpha_composite(halo)
    logo_a = fade_alpha(t, 0.1, 0.8)
    logo_s = lerp(0.68, 1.0, ease_back(clamp((t - 0.1) / 1.0))) + 0.015 * math.sin(t * 1.4)
    draw_logo_with_rings(base, t, cx, cy, 205, logo_a, energy=True)
    paste_transformed(base, raw_logo(300), cx, cy, scale=logo_s * 0.69, angle=lerp(-7, 0, ease_out(clamp((t - 0.1) / 1.0))), alpha=logo_a)
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    a_title = fade_alpha(t, 0.68, 0.62)
    draw_tracked_text(layer, W / 2, 493 + (1 - ease_out(clamp((t - 0.68) / 0.72))) * 34,
                      "校易帮", font(104, True), WHITE, spacing=18, alpha=a_title, center=True)
    a_tag = fade_alpha(t, 1.12, 0.62)
    draw_text(layer, (W / 2, 660 + (1 - ease_out(clamp((t - 1.12) / 0.68))) * 22),
              "让校园互助，更可信。", font(62, True), MINT_L, anchor="mm", alpha=a_tag, shadow=True)
    a_sub = fade_alpha(t, 1.56, 0.62)
    draw_text(layer, (W / 2, 747), "闲置流转  ·  代取协同  ·  担保记账  ·  信用沉淀", font(28, False), AMBER_L,
              anchor="mm", alpha=a_sub)
    base.alpha_composite(layer)

    # Website CTA arrives as a glowing capsule.
    ca = fade_alpha(t, 2.05, 0.58)
    if ca > 0:
        cyy = 865 + math.sin(t * 1.35) * 3
        lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(lay)
        width = 560
        ld.rounded_rectangle((W // 2 - width // 2, cyy - 43, W // 2 + width // 2, cyy + 43), radius=43,
                             fill=(11, 73, 74, int(214 * ca)), outline=(*MINT, int((130 + 70 * (0.5 + 0.5 * math.sin(t * 2.8))) * ca)), width=2)
        draw_text(lay, (W // 2, cyy - 1), "cnsendyun.com", font(34, True, latin=True), WHITE, anchor="mm", alpha=ca)
        # small orbit dot around the CTA
        ang = t * 1.7
        px = W // 2 + math.cos(ang) * (width // 2 + 14)
        py = cyy + math.sin(ang) * 31
        draw_glow_dot(lay, px, py, 4, AMBER, ca)
        base.alpha_composite(lay)
    return base


# ---------------------------------------------------------------------------
# Seamless motion transitions + final compositing
# ---------------------------------------------------------------------------
@functools.lru_cache(maxsize=1)
def coordinate_grid():
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    return xx, yy


def cover_scaled(image: Image.Image, scale: float) -> Image.Image:
    if abs(scale - 1.0) < 0.001:
        return image
    nw, nh = int(round(W * scale)), int(round(H * scale))
    resized = image.resize((nw, nh), Image.Resampling.BICUBIC)
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    canvas.paste(resized, ((W - nw) // 2, (H - nh) // 2))
    return canvas


def transition(a: Image.Image, b: Image.Image, p: float, kind: str) -> Image.Image:
    p = clamp(p)
    e = ease_io(p)
    if kind == "push_left":
        offset = int(round(e * W))
        out = Image.new("RGBA", (W, H), (0, 0, 0, 255))
        out.paste(a, (-offset, 0))
        out.paste(b, (W - offset, 0))
        seam = W - offset
        fx = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        fd = ImageDraw.Draw(fx)
        strength = math.sin(math.pi * p)
        for i in range(4):
            fd.rectangle((seam - 28 + i * 8, 0, seam + 28 - i * 8, H),
                         fill=(255, 229, 141, int(7 * strength)))
        out.alpha_composite(fx)
        return out
    if kind == "zoom_through":
        out_a = cover_scaled(a, 1.0 + 0.18 * e)
        out_b = cover_scaled(b, 1.10 - 0.10 * e)
        out = Image.blend(out_a, out_b, ease_io(p))
        flash = math.sin(math.pi * p) ** 1.4
        if flash > 0.01:
            veil = Image.new("RGBA", (W, H), (255, 237, 174, int(58 * flash)))
            out.alpha_composite(veil)
            halo = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            hd = ImageDraw.Draw(halo)
            rr = 90 + 520 * e
            for k in range(3):
                r = rr + k * 38
                hd.ellipse((W / 2 - r, H / 2 - r * .63, W / 2 + r, H / 2 + r * .63),
                           outline=(255, 235, 160, int((52 - k * 12) * flash)), width=8 - k * 2)
            out.alpha_composite(halo)
        return out
    if kind == "light_wipe":
        xx, yy = coordinate_grid()
        boundary = (-0.22 + 1.44 * e) * W
        diagonal = xx + (yy - H * 0.5) * 0.19
        d = boundary - diagonal
        mask = np.clip(d / 190.0 + 0.5, 0, 1)[..., None]
        arr_a = np.asarray(a, dtype=np.float32)
        arr_b = np.asarray(b, dtype=np.float32)
        arr = arr_a * (1 - mask) + arr_b * mask
        glow = np.exp(-(d / 105.0) ** 2) * math.sin(math.pi * p) * 0.52
        warm = np.array([255, 239, 178, 255], np.float32)
        arr = arr * (1 - glow[..., None]) + warm[None, None, :] * glow[..., None]
        return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")
    # iris / energy portal reveal
    xx, yy = coordinate_grid()
    dx = xx - W * 0.5
    dy = (yy - H * 0.53) / 0.63
    dist = np.sqrt(dx * dx + dy * dy)
    radius = e * 1160
    mask = np.clip((radius - dist) / 115.0 + 0.5, 0, 1)[..., None]
    arr_a = np.asarray(a, dtype=np.float32)
    arr_b = np.asarray(b, dtype=np.float32)
    arr = arr_a * (1 - mask) + arr_b * mask
    glow = np.exp(-((dist - radius) / 62.0) ** 2) * math.sin(math.pi * p) * 0.60
    warm = np.array([255, 228, 132, 255], np.float32)
    arr = arr * (1 - glow[..., None]) + warm[None, None, :] * glow[..., None]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA")


SCENE_SPECS = [
    ("opening", 5.5, scene_opening, None),
    ("problem", 5.4, scene_problem, "zoom_through"),
    ("solution", 6.5, scene_solution, "light_wipe"),
    ("market", 7.2, scene_market, "push_left"),
    ("task", 7.2, scene_task, "zoom_through"),
    ("escrow", 7.4, scene_escrow, "zoom_through"),
    ("consumption", 6.8, scene_consumption, "iris"),
    ("governance", 5.6, scene_governance, "light_wipe"),
    ("closing", 6.5, scene_closing, "iris"),
]


def build_timeline():
    cursor = 0.0
    timeline = []
    for i, (name, duration, renderer, transition_in) in enumerate(SCENE_SPECS):
        if i > 0:
            cursor -= OVERLAP
        timeline.append({"name": name, "duration": duration, "renderer": renderer,
                         "transition": transition_in, "start": cursor, "end": cursor + duration})
        cursor += duration
    return timeline, cursor


TIMELINE, TOTAL_DURATION = build_timeline()


def compose_frame(t: float) -> Image.Image:
    active = [s for s in TIMELINE if s["start"] <= t < s["end"]]
    if not active:
        active = [TIMELINE[-1] if t >= TIMELINE[-1]["end"] else TIMELINE[0]]
    if len(active) == 1:
        s = active[0]
        frame = s["renderer"](t - s["start"], s["duration"])
    else:
        a, b = active[0], active[1]
        p = (t - b["start"]) / max(1e-6, a["end"] - b["start"])
        fa = a["renderer"](t - a["start"], a["duration"])
        fb = b["renderer"](t - b["start"], b["duration"])
        frame = transition(fa, fb, p, b["transition"])
    # Gentle global fade-in / fade-out.
    alpha = 1.0
    if t < 0.38:
        alpha = ease_io(t / 0.38)
    if t > TOTAL_DURATION - 0.9:
        alpha = max(alpha, 0.0)
        alpha = min(alpha, clamp((TOTAL_DURATION - t) / 0.9))
    if alpha < 0.995:
        arr = np.asarray(frame.convert("RGB"), dtype=np.float32) * alpha
        return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
    return frame


def render_preview(times):
    preview = PROMO / "preview"
    preview.mkdir(exist_ok=True)
    for t in times:
        start = time.time()
        frame = compose_frame(t).convert("RGB")
        path = preview / f"frame-{t:05.2f}.jpg"
        frame.save(path, quality=93)
        print(f"preview {t:.2f}s -> {path.name} ({time.time() - start:.2f}s)", flush=True)


def render_video(soundtrack: Path) -> Path:
    output = PROMO / "校易帮_商业级品牌宣传片_1080p.mp4"
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    args = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "warning",
        "-f", "rawvideo", "-vcodec", "rawvideo", "-pix_fmt", "rgb24",
        "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
        "-i", str(soundtrack),
        "-c:v", "libx264", "-preset", "medium", "-crf", "18",
        "-pix_fmt", "yuv420p", "-profile:v", "high", "-level", "4.2",
        "-c:a", "aac", "-b:a", "192k", "-ar", str(SR), "-ac", "2",
        "-shortest", "-movflags", "+faststart",
        "-metadata", "title=校易帮 · 商业级品牌宣传片",
        "-metadata", "artist=校易帮项目组",
        str(output),
    ]
    proc = subprocess.Popen(args, stdin=subprocess.PIPE)
    frames = int(round(TOTAL_DURATION * FPS))
    started = time.time()
    last_report = started
    try:
        for i in range(frames):
            t = i / FPS
            frame = compose_frame(t).convert("RGB")
            proc.stdin.write(frame.tobytes())
            if time.time() - last_report >= 8:
                elapsed = time.time() - started
                fps = (i + 1) / max(elapsed, 0.01)
                print(f"render {i + 1}/{frames}  {t:5.1f}s  {fps:4.1f} fps  elapsed {elapsed:5.1f}s", flush=True)
                last_report = time.time()
    finally:
        if proc.stdin:
            proc.stdin.close()
        code = proc.wait()
    if code != 0:
        raise RuntimeError(f"ffmpeg failed with exit code {code}")
    print(f"video rendered: {output} ({output.stat().st_size / 1024 / 1024:.1f} MB)", flush=True)
    return output


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "--preview":
        times = [float(x) for x in sys.argv[2:]] if len(sys.argv) > 2 else [
            1.4, 3.8, 5.45, 8.0, 12.0, 16.5, 20.2, 25.5, 29.5, 34.5, 39.2, 43.4, 48.1, 51.4,
        ]
        render_preview(times)
        return
    print(f"timeline {TOTAL_DURATION:.2f}s / {int(round(TOTAL_DURATION * FPS))} frames", flush=True)
    boundaries = [s["start"] for s in TIMELINE[1:]]
    print("synthesizing original soundtrack...", flush=True)
    wav = build_soundtrack(TOTAL_DURATION + 0.15, boundaries)
    print(f"soundtrack: {wav} ({wav.stat().st_size / 1024 / 1024:.1f} MB)", flush=True)
    output = render_video(wav)
    # Export a poster from the opening scene.
    compose_frame(2.35).convert("RGB").save(PROMO / "校易帮_宣传片封面.jpg", quality=94)
    print("done:", output, flush=True)


if __name__ == "__main__":
    main()
