#!/usr/bin/env python3
"""Renders the bundled demo video: Offstream covers swiping past in time with the demo song, over tangerine level bars.

Everything is drawn here from the app's own look (OffstreamColors, CoverArt, OffstreamLogo), so there is no third-party
license. Needs Pillow, numpy and ffmpeg. Usage: make_demo_video.py <song.mp3> <out.mp4>
"""
import os
import subprocess
import sys
from multiprocessing import Pool

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H, FPS, SECONDS, SS = 1280, 720, 30, 20, 2  # SS: supersampling, for smooth edges
RATE = 44_100

# OffstreamColors (ui/theme/Color.kt)
BACKGROUND = (0x0D, 0x0D, 0x10)
ACCENT = (0xFF, 0x7A, 0x3D)
ON_ACCENT = (0x1A, 0x0B, 0x03)
EMBER, COBALT, TEAL = (0xE2, 0x54, 0x3B), (0x3D, 0x6B, 0xFF), (0x1F, 0x9E, 0x89)
ORCHID, MUSTARD, BLUSH = (0xC0, 0x4B, 0xD8), (0xE7, 0xB4, 0x16), (0xFF, 0x8F, 0xB1)
COVERS = [MUSTARD, ORCHID, TEAL, EMBER, COBALT, BLUSH, MUSTARD, ORCHID, TEAL]
FIRST = 1             # the cover in the middle at the start
SECONDS_PER_COVER = 4  # two chords of the song
SWIPE = 0.7           # seconds a swipe takes

COVER, SPACING, CENTER_Y = 372, 400, 300
BARS, BAR_W, BAR_GAP, BAR_BASE, BAR_MAX = 41, 10, 10, 654, 104


def mix(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def ease(t):
    t = min(max(t, 0.0), 1.0)
    return t * t * (3 - 2 * t)


def cover_art(color, size):
    """CoverArt.kt: a solid color, a soft disc off the bottom-right corner and a ring near the top left."""
    layer = Image.new("RGBA", (size, size), color + (255,))
    shapes = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(shapes)
    r = size * 0.32
    c = size * 1.14 - r
    d.ellipse((c - r, c - r, c + r, c + r), fill=(255, 255, 255, 51))
    o, r = size * 0.14, size * 0.15
    d.ellipse((o, o, o + 2 * r, o + 2 * r), outline=(255, 255, 255, 89), width=max(2, round(size * 0.007)))
    layer = Image.alpha_composite(layer, shapes)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=round(size * 0.035), fill=255)
    layer.putalpha(mask)
    return layer


def logo(size):
    """OffstreamLogo.kt, on its 40-unit grid."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d, u = ImageDraw.Draw(img), size / 40
    d.ellipse((0, 0, size - 1, size - 1), fill=ACCENT + (255,))
    for x, y, h in ((11, 16, 10), (18, 10, 20), (25, 14, 13)):
        d.rounded_rectangle((x * u, y * u, (x + 4) * u, (y + h) * u), radius=2 * u, fill=ON_ACCENT + (255,))
    return img


def levels(song):
    """Bar heights (0..1) for every frame, from the song's spectrum: low notes in the middle, high notes outside."""
    raw = subprocess.run(
        ["ffmpeg", "-v", "error", "-i", song, "-t", str(SECONDS), "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
        check=True, capture_output=True,
    ).stdout
    pcm = np.frombuffer(raw, np.float32)
    n, half = 8192, BARS // 2 + 1
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    edges = np.geomspace(95, 1300, half + 1)
    window, out, prev = np.hanning(n), [], np.zeros(half)
    padded = np.concatenate([np.zeros(n // 2), pcm, np.zeros(n)])
    for f in range(FPS * SECONDS):
        start = int(f / FPS * RATE)
        spectrum = np.abs(np.fft.rfft(padded[start:start + n] * window))
        bands = np.array([spectrum[(freqs >= lo * 0.97) & (freqs <= hi * 1.03)].max() for lo, hi in zip(edges, edges[1:])])
        bands = np.convolve(np.pad(bands, 1, mode="edge"), [0.25, 0.5, 0.25], "valid")
        prev = np.maximum(bands, prev * 0.88)  # quick rise, slow fall
        out.append(prev.copy())
    out = np.sqrt(np.array(out))
    out = np.clip(out / np.percentile(out, 99), 0, 1)
    return np.concatenate([out[:, :0:-1], out], axis=1)


def prepare():
    """Draws the parts every frame shares, once per worker process."""
    global arts, mark, shadow, noise, down
    s = SS
    arts = {c: cover_art(c, COVER * s) for c in set(COVERS)}
    mark = logo(44 * s)
    pad = 60 * s
    shadow = Image.new("L", (COVER * s + 2 * pad,) * 2, 0)
    ImageDraw.Draw(shadow).rounded_rectangle((pad, pad, pad + COVER * s, pad + COVER * s), radius=14 * s, fill=150)
    shadow = shadow.filter(ImageFilter.GaussianBlur(22 * s))
    noise = np.random.default_rng(7).uniform(-0.5, 0.5, (H, W, 1))  # hides banding in the dark gradient
    down = np.linspace(0, 1, H)[:, None, None]


def frame(job):
    f, bars = job
    s = SS
    t = f / FPS
    step = int(t // SECONDS_PER_COVER)
    swipe = ease((t % SECONDS_PER_COVER - (SECONDS_PER_COVER - SWIPE)) / SWIPE) if t < SECONDS - SECONDS_PER_COVER else 0
    pos = FIRST + step + swipe

    # Now Playing's background: the cover color, darkened, fading down into the app background.
    i = int(pos)
    tint = mix(COVERS[i], COVERS[i + 1], pos - i)
    top = np.array(mix(tint, (0, 0, 0), 0.55))
    bg = top + (np.array(BACKGROUND) - top) * np.clip(down / 0.85, 0, 1) + noise
    img = Image.fromarray(np.clip(np.broadcast_to(bg, (H, W, 3)), 0, 255).astype(np.uint8)).resize((W * s, H * s))

    beat = np.exp(-5 * (t % 1))  # a light pulse on every arpeggio
    for k in sorted(range(len(COVERS)), key=lambda k: -abs(k - pos)):  # the middle cover on top
        off = k - pos
        if abs(off) > 2.2:
            continue
        near = 1 - min(abs(off), 1)
        size = round(COVER * s * (0.72 + 0.28 * near + 0.012 * beat * near))
        art = arts[COVERS[k]].resize((size, size), Image.LANCZOS)
        dark = Image.new("RGBA", art.size, BACKGROUND + (255,))
        art = Image.composite(Image.blend(art, dark, 0.55 * (1 - near)), Image.new("RGBA", art.size), art.getchannel("A"))
        cx, cy = W * s / 2 + off * SPACING * s, CENTER_Y * s
        sh = shadow.resize((round(shadow.width * size / (COVER * s)),) * 2)
        img.paste((0, 0, 0), (round(cx - sh.width / 2), round(cy - sh.height / 2 + 14 * s)), sh)
        img.paste(art, (round(cx - size / 2), round(cy - size / 2)), art)

    d = ImageDraw.Draw(img)
    left = (W - BARS * BAR_W - (BARS - 1) * BAR_GAP) / 2
    for b, level in enumerate(bars):
        edge = abs(b - BARS // 2) / (BARS // 2)
        h = 8 + (BAR_MAX - 8) * level * (1 - 0.35 * edge)
        x = left + b * (BAR_W + BAR_GAP)
        d.rounded_rectangle(
            (x * s, (BAR_BASE - h) * s, (x + BAR_W) * s, BAR_BASE * s), radius=BAR_W * s / 2,
            fill=tuple(round(v) for v in mix(ACCENT, BACKGROUND, 0.55 * edge)),
        )
    img.paste(mark, (40 * s, 36 * s), mark)

    img = img.resize((W, H), Image.BOX)
    fade = min(1, t / 0.4, (SECONDS - t) / 0.8)
    if fade < 1:
        img = Image.blend(Image.new("RGB", (W, H), BACKGROUND), img, ease(fade))
    return img.tobytes()


def main(song, target):
    ffmpeg = subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
         "-i", song, "-t", str(SECONDS), "-af", f"afade=t=out:st={SECONDS - 2}:d=2",
         "-c:v", "libx264", "-preset", "slow", "-crf", "20", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "128k",
         "-movflags", "+faststart", "-metadata", "title=Demo video", target],
        stdin=subprocess.PIPE,
    )
    with Pool(max(1, (os.cpu_count() or 2) // 2), prepare) as pool:
        for data in pool.imap(frame, enumerate(levels(song)), chunksize=8):
            ffmpeg.stdin.write(data)
    ffmpeg.stdin.close()
    if ffmpeg.wait():
        sys.exit("ffmpeg failed")


if __name__ == "__main__":
    main(*sys.argv[1:3])
