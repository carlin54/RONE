"""Builds the final video: slides + recorded footage (with cursor, clicks, chapter label) + narration.
Usage: python3 compose.py REC_DIR OUT.mp4
REC_DIR has screen.mkv (or screen.mp4) and events.log. Sync comes from the white flash."""
import sys, os, json, subprocess, bisect, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, '/home/user/vid')
from script import SECTIONS

REC, OUT = sys.argv[1], sys.argv[2]
W, H, FPS = 1920, 1080, 30
WORK = '/home/user/vid/work'; os.makedirs(WORK, exist_ok=True)
DUR = json.load(open('/home/user/vid/audio/durations.json'))
video = next(os.path.join(REC, f) for f in ('screen.mkv', 'screen.mp4') if os.path.exists(os.path.join(REC, f)))

def run(cmd):
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode: print(r.stderr[-3000:]); raise SystemExit(1)
    return r.stdout

# ---------- events ----------
moves, clicks, beats = [], [], {}
region, scale = None, 1.0
for line in open(os.path.join(REC, 'events.log')):
    p = line.split()
    t = int(p[0]) / 1000
    if p[1] == 'm': moves.append((t, int(p[2]), int(p[3])))
    elif p[1] == 'click': clicks.append((t, int(p[2]), int(p[3])))
    elif p[1] == 'beat': beats[p[2]] = t
    elif p[1] == 'region': region = tuple(int(v) for v in p[2:6]); scale = float(p[6])
    elif p[1] in ('flash', 'flashoff', 'end', 'start'): beats['@' + p[1]] = t
mt = [m[0] for m in moves]

# ---------- find the flash in the video (first frame whose mean brightness > 240) ----------
def find_flash():
    proc = subprocess.Popen(['ffmpeg', '-v', 'error', '-i', video, '-t', '60', '-vf', 'scale=64:36', '-f', 'rawvideo', '-pix_fmt', 'gray', '-'], stdout=subprocess.PIPE)
    i = 0
    while True:
        b = proc.stdout.read(64 * 36)
        if len(b) < 64 * 36: break
        if np.frombuffer(b, np.uint8).mean() > 235:
            proc.kill(); return i
        i += 1
    raise SystemExit('no flash found')
vfps = float(eval(run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=r_frame_rate', '-of', 'csv=p=0', video]).strip()))
flash_frame = find_flash()
# video time (s from file start) = wall - offset
offset = beats['@flash'] - flash_frame / vfps
print('flash at frame', flash_frame, 'fps', vfps)

def to_px(x, y):
    return (x - region[0]) * scale, (y - region[1]) * scale

def pos_at(t):
    i = bisect.bisect_left(mt, t)
    if i <= 0: return to_px(*moves[0][1:])
    if i >= len(moves): return to_px(*moves[-1][1:])
    t0, x0, y0 = moves[i - 1]; t1, x1, y1 = moves[i]
    a = 0 if t1 == t0 else (t - t0) / (t1 - t0)
    return to_px(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a)

# ---------- sprites ----------
def cursor_sprite(s=1.6):
    pts = [(0, 0), (0, 17), (4, 13), (7, 20), (10, 19), (7, 12), (12, 12)]
    k = 4 * s
    im = Image.new('RGBA', (int(16 * k), int(24 * k)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    P = [(x * k + 2 * s, y * k + 2 * s) for x, y in pts]
    d.polygon(P, fill=(255, 255, 255, 255), outline=(0, 0, 0, 255), width=int(1.6 * s * 2))
    im = im.resize((im.width // 4, im.height // 4), Image.LANCZOS)
    return np.asarray(im).astype(np.float32) / 255
CUR = cursor_sprite()

def blend(frame, spr, x, y):
    h, w = spr.shape[:2]
    x, y = int(round(x)), int(round(y))
    x0, y0 = max(0, x), max(0, y); x1, y1 = min(W, x + w), min(H, y + h)
    if x0 >= x1 or y0 >= y1: return
    s = spr[y0 - y:y1 - y, x0 - x:x1 - x]
    a = s[..., 3:4]
    region_ = frame[y0:y1, x0:x1].astype(np.float32)
    frame[y0:y1, x0:x1] = (region_ * (1 - a) + s[..., :3] * 255 * a).astype(np.uint8)

ring_cache = {}
def ring(r, alpha):
    key = (int(r), int(alpha * 20))
    if key not in ring_cache:
        sz = int(r * 2 + 8)
        im = Image.new('RGBA', (sz * 4, sz * 4), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        c = sz * 2
        d.ellipse([c - r * 4, c - r * 4, c + r * 4, c + r * 4], outline=(255, 214, 102, int(255 * alpha)), width=12)
        d.ellipse([c - r * 4 + 6, c - r * 4 + 6, c + r * 4 - 6, c + r * 4 - 6], fill=(255, 214, 102, int(70 * alpha)))
        ring_cache[key] = np.asarray(im.resize((sz, sz), Image.LANCZOS)).astype(np.float32) / 255
    return ring_cache[key]

def label_sprite(text):
    f = ImageFont.truetype('/usr/share/fonts/truetype/inter/Inter-SemiBold.ttf' if os.path.exists('/usr/share/fonts/truetype/inter/Inter-SemiBold.ttf') else 'DejaVuSans-Bold.ttf', 26)
    tw = int(f.getlength(text))
    im = Image.new('RGBA', ((tw + 48) * 2, 52 * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, im.width - 1, im.height - 1], radius=26 * 2, fill=(14, 26, 43, 225))
    d.rounded_rectangle([0, 0, 10, im.height - 1], radius=4, fill=(255, 214, 102, 255))
    f2 = ImageFont.truetype(f.path, 52)
    d.text((48, 18), text, font=f2, fill=(255, 255, 255, 255))
    return np.asarray(im.resize((im.width // 2, im.height // 2), Image.LANCZOS)).astype(np.float32) / 255

# ---------- render a footage segment [w0, w1) wall-clock with overlays ----------
def footage(name, w0, w1, label, segbeats=None):
    out = f'{WORK}/{name}.mp4'
    v0 = w0 - offset
    # Time map: within each beat, play at 1x while the narration runs, then fast-forward
    # any long wait (a live search loading) into at most 2.5 s.
    pieces = []  # (out_len, wall_start, wall_len)
    if segbeats:
        bounds = [w0] + [beats[b] for b in segbeats[1:]] + [w1]
        for k, b in enumerate(segbeats):
            a, z = bounds[k], bounds[k + 1]
            keep = (beats[b] - a) + DUR[b] + 1.2
            tail = 4.5
            if z - a > keep + tail + 3.0:
                mid = z - a - keep - tail
                pieces.append((keep, a, keep)); pieces.append((1.5, a + keep, mid)); pieces.append((tail, z - tail, tail))
            else:
                pieces.append((z - a, a, z - a))
    else:
        pieces.append((w1 - w0, w0, w1 - w0))
    def wall(u):
        for ol, ws, wl in pieces:
            if u < ol: return ws + u * wl / ol
            u -= ol
        return w1
    def out_time(t):
        acc = 0
        for ol, ws, wl in pieces:
            if t < ws + wl: return acc + (t - ws) * ol / wl
            acc += ol
        return acc
    n = int(round(sum(p[0] for p in pieces) * FPS))
    lab = label_sprite(label) if label else None
    cw, ch = int(region[2] * scale), int(region[3] * scale)
    vf = f'crop={cw}:{ch}:0:0,scale={W}:{H}:flags=lanczos,fps={FPS}' if (cw, ch) != (W, H) else f'fps={FPS}'
    dec = subprocess.Popen(['ffmpeg', '-v', 'error', '-ss', f'{v0:.3f}', '-i', video, '-t', f'{w1 - w0 + 0.5:.3f}', '-vf', vf, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE)
    enc = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-c:v', 'libx264', '-preset', 'medium', '-crf', '16', '-pix_fmt', 'yuv420p', out], stdin=subprocess.PIPE)
    sx = W / cw
    last = None; src_i = -1
    for i in range(n):
        t = wall(i / FPS)
        want = int((t - w0) * FPS)
        while src_i < want:
            b = dec.stdout.read(W * H * 3)
            if len(b) < W * H * 3: break
            last = np.frombuffer(b, np.uint8).reshape(H, W, 3); src_i += 1
        if last is None: break
        fr = last.copy()
        for (ct, cx, cy) in clicks:
            if 0 <= t - ct < 0.45:
                a = (t - ct) / 0.45
                px, py = to_px(cx, cy)
                r = 10 + 26 * a
                spr = ring(r, 1 - a)
                blend(fr, spr, px * sx - spr.shape[1] / 2, py * sx - spr.shape[0] / 2)
        x, y = pos_at(t)
        blend(fr, CUR, x * sx - 2, y * sx - 2)
        if lab is not None:
            alpha = min(1, (t - w0) / 0.4)
            blend(fr, lab * np.array([1, 1, 1, alpha], np.float32), W - lab.shape[1] - 28, 24)
        enc.stdin.write(fr.tobytes())
    enc.stdin.close(); enc.wait(); dec.kill()
    return out, n / FPS, out_time

# ---------- slides ----------
def slide(id_, dur):
    out = f'{WORK}/slide_{id_}.mp4'
    if not os.path.exists(out):
        run(['node', '/home/user/vid/slides/render.js', 'video', id_, f'{dur:.3f}', out])
    return out, dur

# ---------- timeline ----------
SLIDE_BEATS = {'i1', 'i4', 'i5', 's1', 's2', 's3', 's4', 's5', 'g3', 'g4', 'w1', 'w2', 'w3', 'o1'}
MONTAGE = {'i2': ('p1', 'p3'), 'i3': ('j2', 'j5')}
LABELS = {'tables': 'Import, sort and select', 'plugins': 'Search eight databases', 'join': 'Join tables', 'garuda': 'Share with Garuda gadgets'}
order = [b for _, _, bs in SECTIONS for b, _ in bs]
footage_beats = [b for b in order if b in beats]
def beat_end(b):
    i = footage_beats.index(b)
    return beats[footage_beats[i + 1]] if i + 1 < len(footage_beats) else beats.get('@end', beats[b] + DUR[b] + 1)

clips = []   # (file, duration, [(audio_id, offset_in_clip)])
c, d = slide('title', 4.0); clips.append((c, d, []))
chap = 1
for sec, title, bs in SECTIONS:
    if sec != 'intro':
        chap += 1
        c, d = slide(f'ch{chap}', 3.0); clips.append((c, d, []))
    # group consecutive footage beats into one segment
    seg = []
    def flush():
        if not seg: return
        w0, w1 = beats[seg[0]] - 0.3, beat_end(seg[-1])
        f, d, ot = footage(f'seg_{seg[0]}', w0, w1, LABELS.get(sec), list(seg))
        clips.append((f, d, [(b, ot(beats[b])) for b in seg]))
        seg.clear()
    for b, _ in bs:
        if b in footage_beats and b not in MONTAGE:
            seg.append(b); continue
        flush()
        if b in MONTAGE:
            a, z = MONTAGE[b]
            dur = DUR[b] + 0.8
            w0 = beats[a]; span = beat_end(z) - w0
            f, _, _ = footage(f'mont_{b}_src', w0, w0 + span, None)
            speed = span / dur
            out = f'{WORK}/mont_{b}.mp4'
            run(['ffmpeg', '-v', 'error', '-y', '-i', f, '-vf', f'setpts=PTS/{speed:.4f},fps={FPS},fade=in:0:8,fade=out:st={dur-0.3:.2f}:d=0.3', '-t', f'{dur:.3f}', '-an', '-c:v', 'libx264', '-crf', '16', '-pix_fmt', 'yuv420p', out])
            clips.append((out, dur, [(b, 0.4)]))
        else:
            dur = DUR[b] + 1.0
            f, d = slide(b, dur); clips.append((f, d, [(b, 0.4)]))
    flush()

# ---------- concat video ----------
with open(f'{WORK}/list.txt', 'w') as fh:
    for f, d, _ in clips: fh.write(f"file '{f}'\n")
run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', f'{WORK}/list.txt', '-c', 'copy', f'{WORK}/video.mp4'])

# ---------- audio track ----------
SR = 24000
total = sum(d for _, d, _ in clips)
track = np.zeros(int(total * SR) + SR, np.float32)
import soundfile as sf
t = 0.0; chapters = []
for f, d, aud in clips:
    for b, off in aud:
        s, sr = sf.read(f'/home/user/vid/audio/{b}.wav', dtype='float32')
        i = int((t + off) * SR); track[i:i + len(s)] += s
    t += d
peak = np.abs(track).max(); track = track / peak * 0.89
sf.write(f'{WORK}/narration.wav', track, SR)
run(['ffmpeg', '-v', 'error', '-y', '-i', f'{WORK}/video.mp4', '-i', f'{WORK}/narration.wav', '-c:v', 'libx264', '-preset', 'slow', '-crf', '21', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-af', 'loudnorm=I=-16:TP=-1.5:LRA=11', '-shortest', '-movflags', '+faststart', OUT])

# chapter times
t = 0.0; marks = []
names = {'title': 'Why RONE'}
for f, d, _ in clips:
    base = os.path.basename(f)
    if base.startswith('slide_ch'):
        marks.append((t, int(base[8:-4])))
    t += d
json.dump({'total': total, 'chapters': marks}, open(f'{WORK}/chapters.json', 'w'))
print('done', total, marks)
