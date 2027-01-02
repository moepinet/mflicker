#!/usr/bin/env python3
"""Reads a slow motion film of the light check (About > Light of the display) and compares it with what the app wanted to show.

  python3 check/light.py film.mov [--fps 240]      needs ffmpeg and numpy

Use the original file with 240 pictures per second. --fps is for films that were slowed down when they were sent.
The steady steps at the start show how the camera turns light into numbers. With them, every picture of the flicker is turned
back into light. The camera cannot tell whether the steps themselves are right; that needs a light sensor.
"""
import argparse, json, subprocess
import numpy as np

STEPS = [1, 0, .1, .2, .3, .4, .5, .6, .7, .8, .9, 1, 0]       # the same numbers as in LightCheck.swift and Stimulus.swift
FREQUENCIES = [25, 30, 35, 39, 42, 45, 50, 53]
STEP, FLICKER, PAUSE, DEPTH, RATE = .5, 3., .5, .7, 120.


def read(path, fps, width=160):
    """Time and brightness of the dot (red channel, 0 to 255) for every picture."""
    info = json.loads(subprocess.check_output(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries',
                                               'stream=width,height:packet=pts_time', '-of', 'json', path]))
    times = np.array(sorted(float(p['pts_time']) for p in info['packets'] if 'pts_time' in p))
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-map', '0:v:0', '-fps_mode', 'passthrough', '-vf', f'scale={width}:{width}',
                          '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE, check=True).stdout
    red = np.frombuffer(raw, np.uint8).reshape(-1, width, width, 3)[..., 0]
    top = red[::7].max(0).astype(float)
    dot = top > top.min() + .8 * (top.max() - top.min())
    light = red[:, dot].mean(1)
    times = times[:len(light)] - times[0] if fps is None else np.arange(len(light)) / fps
    return times, light[:len(times)], int(dot.sum())


def wave(t, y, f):
    """Strength and remaining error of a sine wave of frequency f in y."""
    a = np.column_stack([np.ones_like(t), np.sin(2 * np.pi * f * t), np.cos(2 * np.pi * f * t)])
    c, *_ = np.linalg.lstsq(a, y, rcond=None)
    return c[0], np.hypot(c[1], c[2]), y - a @ c


def main():
    p = argparse.ArgumentParser()
    p.add_argument('film')
    p.add_argument('--fps', type=float)
    a = p.parse_args()
    t, y, size = read(a.film, a.fps)
    rate = 1 / np.median(np.diff(t))
    print(f'{len(t)} pictures, {rate:.1f} per second, dot of {size} pixels')
    if rate < 200:
        raise SystemExit('Too few pictures per second. Film with 240 and use the original file, or give --fps.')
    half = (y.min() + y.max()) / 2
    # The dot is steady before the sequence. The sequence is the first light after one dark second.
    dark = int(.7 * rate)
    start = next((t[i] for i in range(dark, len(y)) if y[i] > half and (y[i - dark:i - 2] < half).all()), None)
    if start is None:
        raise SystemExit('No start found. The film must show the dark second before the sequence.')
    t = t - start

    def part(a, b):
        return (t >= a) & (t < b)
    values = [np.median(y[part(i * STEP + .15, (i + 1) * STEP - .1)]) for i in range(len(STEPS))]
    curve = sorted({s: np.mean([v for v, s2 in zip(values, STEPS) if s2 == s]) for s in STEPS}.items())
    print('Camera value for each step: ' + ', '.join(f'{s:g}: {v:.0f}' for s, v in curve))
    share, number = np.array(curve).T
    if (np.diff(number) <= 1).any():
        raise SystemExit('Some steps look the same. Film again with a shorter exposure, so that the dot is not overexposed.')
    light = np.interp(y, number, share ** (1 / 2.2)) ** 2.2        # cameras use roughly this curve between the steps
    print('\n wanted    shown   strength   share of wanted   at 120-f (expected)   strongest other below 60 Hz')
    for i, f in enumerate(FREQUENCIES):
        begin = len(STEPS) * STEP + PAUSE + i * (FLICKER + PAUSE)
        k = part(begin + .1, begin + FLICKER - .1)
        tt, yy = t[k], light[k]
        near = np.arange(f - .5, f + .5, .01)
        real = near[np.argmax([wave(tt, yy, g)[1] for g in near])]
        mean, strength, rest = wave(tt, yy, real)
        mirror = wave(tt, rest, RATE - real)[1]
        others = [(wave(tt, rest, g)[1], g) for g in np.arange(2, 60, .5) if abs(g - real) > 1]
        most, where = max(others)
        print(f'{f:5d} Hz {real:6.2f} Hz {strength / mean:8.3f} {strength / mean / DEPTH:14.2f} {mirror / mean:13.3f} ({DEPTH * f / (RATE - f):.3f}) {most / mean:15.3f} at {where:.1f} Hz')
    print('\nThe camera weakens fast flicker: with an exposure of 1/240 s the share falls from 0.98 at 25 Hz to 0.92 at 53 Hz.')


if __name__ == '__main__':
    main()
