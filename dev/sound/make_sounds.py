#!/usr/bin/env python3
"""Makes quick gun sounds from the CC0 Free Firearm Sound Library, plus two synthesised ones.

Usage: make_sounds.py LIBRARY_DIR SOUNDS_DIR
"""
import glob, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
import numpy as np

LIB, OUT, R = sys.argv[1], sys.argv[2], 44100


def load(name):
    path = glob.glob(f'{LIB}/**/{name}', recursive=True)[0]
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-ac', '1', '-ar', str(R), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32)


def shots(a, seconds):
    """Every clean, isolated shot in a recording."""
    n = 441
    e = np.abs(a[:len(a) // n * n].reshape(-1, n)).max(1)
    top, found, last = e.max(), [], -99
    for i in range(1, len(e)):
        if e[i] > top * .35 and i - last > 20 and e[max(0, i - 15):i].max() < top * .25:
            last, s = i, max(0, (i - 1) * n)
            w = np.abs(a[s:s + 3 * n])
            s += max(0, int(np.argmax(w > w.max() * .25)) - 60)
            x = a[s:s + int(seconds * R)].copy()
            if len(x) == int(seconds * R): found.append(x / np.abs(x).max())
    return found


def save(name, x, bass=6, punch=True, peak=.89):
    k = min(len(x) // 2, int(.3 * R))
    x = x.copy(); x[-k:] *= np.linspace(1, 0, k) ** 2; x[:30] *= np.linspace(0, 1, 30)
    chain = f'bass=g={bass}:f=110,' + ('acompressor=threshold=-24dB:ratio=4:attack=1:release=90:makeup=5,' if punch else '') + f'alimiter=limit={peak}:level=false'
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '1', '-i', '-', '-af', chain, '-ac', '1', '-map_metadata', '-1',
                    '-c:a', 'libvorbis', '-q:a', '5', f'{OUT}/{name}.ogg'], input=(x * .6).astype(np.float32).tobytes(), check=True)


def gun(name, sources, seconds, count, thump, drive=3.0, action=None):
    """Builds shots that sound like they're in your hands.

    Only use close-microphone takes. In the distant ones the echo is as loud as the shot, which sounds
    far away however loudly it's played. thump is (start Hz, seconds, level) of the added low punch.
    """
    pool = [s for f in sources for s in shots(load(f), seconds)]
    t = np.arange(int(seconds * R)) / R
    hz, length, level = thump
    for i in range(count):
        x = pool[i % len(pool)].copy()
        sweep = 42 + (hz * (1 + .04 * i) - 42) * np.exp(-t / (length * .45))
        punch = np.sin(2 * np.pi * np.cumsum(sweep) / R) * np.exp(-t / length)
        # The blast is the mid-range roar that carries on small speakers. Too much punch without it is a muffled thud.
        blast = smooth(noise(seconds, 50 + i), 4)[:len(t)] * np.exp(-t / (length * .6))
        x += .3 * level * punch + level * blast / np.abs(blast).max()
        x = np.tanh(drive * x)  # squashes the peaks, so the whole shot is loud and not just its first instant
        x *= np.minimum(1, np.exp(-(t - length * 1.5) / (seconds * .22)))
        if action is not None:  # work the pump or bolt after the shot
            at = int(.38 * R); y = action[:len(x) - at]; x[at:at + len(y)] += y * .35
        save(f'{name}_{i + 1}', x, 2, False, .95)
    return f'{name}: {len(pool)} usable shots'


def noise(seconds, seed):
    return np.random.default_rng(seed).normal(0, 1, int(seconds * R))


def smooth(x, n):
    return np.convolve(x, np.ones(n) / n, 'same')


def rocket():
    t = np.linspace(0, 1, int(1.1 * R))
    x = smooth(noise(1.1, 1), 14) * np.exp(-3.2 * t) + .8 * smooth(noise(1.1, 2), 90) * np.exp(-2 * t) * 4
    x[:int(.05 * R)] += 2.5 * smooth(noise(.05, 3), 40) * 5
    save('rocket_launch', x / np.abs(x).max(), 8)
    return 'rocket_launch: synthesised'


def spin():
    t = np.arange(int(1.0 * R)) / R
    f = 40 + 190 * np.minimum(1, t / .8)
    phase = 2 * np.pi * np.cumsum(f) / R
    x = (np.sign(np.sin(phase)) * .25 + np.sin(phase * 2) * .3 + smooth(noise(1.0, 4), 6) * .5) * np.minimum(1, t / .25)
    save('gatling_spin', x / np.abs(x).max(), 0, False, .4)
    return 'gatling_spin: synthesised'


pump = np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', f'{LIB}/extra/shotguncock_0.wav', '-ac', '1', '-ar', str(R), '-f', 'f32le', '-'], capture_output=True, check=True).stdout, np.float32)
pump = pump / np.abs(pump).max()
jobs = [lambda: gun('pistol_fire', ['X_39P.wav', 'A_42P.wav'], .5, 3, (170, .07, .9)), lambda: gun('revolver_fire', ['V_27P.wav'], .7, 2, (150, .09, 1.2), 3.5),
        lambda: gun('pump_shotgun_fire', ['O_21P.wav', 'N_30P.wav'], 1.1, 2, (130, .11, 1.4), 4, pump), lambda: gun('smg_fire', ['G_31P.wav', 'P_30P.wav'], .3, 3, (180, .045, .7)),
        lambda: gun('assault_rifle_fire', ['C_28P.wav'], .4, 3, (160, .07, 1.0), 3.5), lambda: gun('sniper_rifle_fire', ['M_21P.wav', 'T_27P.wav'], 1.2, 2, (120, .12, 1.4), 4, pump),
        lambda: gun('gatling_gun_fire', ['P_30P.wav', 'G_31P.wav'], .2, 3, (150, .04, .8)),
        rocket, spin, lambda: (save('shell_in', pump[int(.24 * R):int(.38 * R)], 0, False, .6), 'shell_in: from the pump recording')[1]]


def splats():
    for i, n in enumerate((1, 3, 5, 7), 1):
        x = load(f'impactsplat0{n}.mp3.flac'); at = max(0, int(np.argmax(np.abs(x) > np.abs(x).max() * .15)) - 200)
        x = x[at:at + int(.7 * R)]; save(f'splat_{i}', x / np.abs(x).max(), 4, False, .85)
    return 'splat: 4 of the 8 recordings'




def goggles():
    t = np.arange(int(.7 * R)) / R
    for name, f in (('goggles_on', 500 + 4200 * np.minimum(1, t / .5) ** 1.6), ('goggles_off', 3200 * np.exp(-t * 6) + 180)):
        x = np.sin(2 * np.pi * np.cumsum(f) / R) * np.minimum(1, t / .02) * np.exp(-t * (2.2 if name == 'goggles_on' else 6)); x[:300] += np.linspace(1.5, 0, 300) * noise(300 / R, 9)
        save(name, x / np.abs(x).max(), 0, False, .35)
    return 'goggles: synthesised'


jobs.append(splats)
jobs.append(goggles)
jobs.append(lambda: (save('mob_aim', pump[int(.05 * R):int(.44 * R)], 0, False, .9), 'mob_aim: the pump recording')[1])
with ThreadPoolExecutor(6) as pool:
    for line in pool.map(lambda job: job(), jobs): print(line)
