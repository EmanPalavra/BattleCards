"""Render original BattleCards audio. Requires NumPy and FFmpeg with libopus."""

import argparse
import subprocess
from pathlib import Path

import numpy as np


RATE = 48_000
RNG = np.random.default_rng(189)
OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/static/audio"


def silence(seconds):
    return np.zeros(round(seconds * RATE))


def layer(mix, sound, at=0, gain=1):
    start = round(at * RATE)
    end = min(len(mix), start + len(sound))
    mix[start:end] += sound[:end - start] * gain


def modal(seconds, pitch, partials, attack=.001, damping=1):
    time = np.arange(round(seconds * RATE)) / RATE
    onset = np.minimum(1, time / attack)
    result = silence(seconds)
    for ratio, gain, decay in partials:
        result += (gain * np.sin(2 * np.pi * (pitch * ratio * time + RNG.uniform(0, 1)))
                   * np.exp(-time * damping / decay))
    return result * onset


def noise(seconds, center, width, attack=.004, decay=.04):
    signal = RNG.standard_normal(round(seconds * RATE))
    bins = np.fft.rfftfreq(len(signal), 1 / RATE)
    shape = np.exp(-.5 * ((bins - center) / width) ** 2)
    filtered = np.fft.irfft(np.fft.rfft(signal) * shape, n=len(signal))
    time = np.arange(len(signal)) / RATE
    envelope = np.minimum(1, time / attack) * np.exp(-time / decay)
    return filtered * envelope / max(.04, np.max(np.abs(filtered)))


METAL = [(1, .78, .103), (1.59, .33, .059), (2.29, .23, .044), (3.72, .14, .026)]
GLASS = [(1, .8, .21), (2.12, .26, .11), (3.83, .12, .065), (5.23, .06, .033)]
WOOD = [(1, .9, .06), (1.76, .21, .047), (2.97, .13, .026)]


def strike(mix, at, pitch, gain=1, metal=METAL, seconds=.35):
    layer(mix, modal(seconds, pitch, metal), at, gain)


def foil(seconds, bursts, bend):
    mix = silence(seconds)
    for index, at in enumerate(bursts):
        center = 3200 + bend * index + RNG.uniform(-480, 480)
        layer(mix, noise(.052, center, 1800, .0011, .010), at, RNG.uniform(.52, 1))
        layer(mix, noise(.063, center * .55, 1000, .002, .019), at + .009, .42)
    return mix


def paper(seconds, first, after=None):
    mix = silence(seconds)
    layer(mix, noise(seconds, first, 1450, .012, .048), gain=.56)
    if after is not None:
        layer(mix, noise(.055, after, 1600, .0014, .013), .039, .62)
    layer(mix, modal(.12, 283, WOOD, attack=.002), .064, .12)
    return mix


def coin(pitch, hardness):
    mix = silence(.24)
    layer(mix, noise(.023, 5400, 2000, .0008, .0048), gain=.22 * hardness)
    strike(mix, .0006, pitch, .87, seconds=.22)
    strike(mix, .026, pitch * .89, .13, seconds=.15)
    return mix


def rarity_assets():
    common = silence(.22)
    layer(common, paper(.14, 1250, 3200), gain=.45)
    strike(common, .032, 530, .32, WOOD, .16)
    yield "common", common, .39

    rare = silence(.40)
    strike(rare, .005, 1030, .52, seconds=.35)
    strike(rare, .034, 1710, .27, seconds=.30)
    layer(rare, noise(.11, 6000, 1470, .014, .034), .06, .09)
    yield "rare", rare, .55

    super_rare = silence(.62)
    for at, pitch, gain in [(0, 662, .55), (.072, 997, .28), (.17, 1322, .22)]:
        strike(super_rare, at, pitch, gain, GLASS, .43)
    layer(super_rare, noise(.44, 5410, 1910, .063, .13), .055, .12)
    yield "super-rare", super_rare, .60

    ultra = silence(.93)
    strike(ultra, 0, 96, .42, WOOD, .24)
    layer(ultra, noise(.21, 880, 550, .005, .076), gain=.20)
    for at, pitch, gain in [(.057, 492, .60), (.119, 744, .37), (.24, 990, .25)]:
        strike(ultra, at, pitch, gain, METAL, .55)
    strike(ultra, .34, 1240, .19, GLASS, .55)
    yield "ultra-rare", ultra, .65

    secret = silence(1.23)
    layer(secret, noise(.7, 4930, 2170, .105, .22), .02, .12)
    for index, pitch in enumerate([440, 587, 659, 880, 1175, 1568]):
        at = index * .102
        strike(secret, at, pitch, .37 - index * .017, GLASS, .7)
        strike(secret, at + .031, pitch * 1.013, .084, GLASS, .6)
    yield "secret-rare", secret, .64

    ultimate = silence(1.49)
    strike(ultimate, 0, 86, .82, WOOD, .41)
    layer(ultimate, noise(.38, 720, 540, .005, .105), .019, .32)
    for pitch in (146.83, 220, 293.66):
        layer(ultimate, modal(.96, pitch, [(1,.9,.27),(2,.18,.2),(3,.16,.16),(4,.06,.11)], attack=.073), .14, .16)
    strike(ultimate, .285, 641, .45, METAL, .70)
    strike(ultimate, .61, 1468, .28, GLASS, .78)
    yield "ultimate-rare", ultimate, .67

    astral = silence(2.24)
    layer(astral, noise(.86, 1950, 1090, .145, .31), gain=.22)
    layer(astral, modal(.78, 55, [(1,1,.29),(2,.22,.20)], attack=.19), .014, .26)
    strike(astral, .19, 108, .57, WOOD, .43)
    for pitch in (196, 293.66, 392):
        layer(astral, modal(1.5, pitch, [(1,.8,.44),(2,.21,.31),(3,.08,.23)], attack=.145), .21, .18)
    for at, pitch, gain in [(.24, 784,.42),(.36, 988,.31),(.54,1175,.25),(.74,1568,.19),(.96,1047,.18)]:
        strike(astral, at, pitch, gain, GLASS, 1.13)
        strike(astral, at + .115, pitch * .996, gain * .26, GLASS, 1.03)
    layer(astral, noise(1.05, 5950, 1920, .19, .31), .76, .08)
    yield "astral-rare", astral, .66


def render(ffmpeg, path, samples, peak):
    samples[-min(720, len(samples)):] *= np.linspace(1, 0, min(720, len(samples)))
    samples *= peak / max(.001, np.max(np.abs(samples)))
    file = OUTPUT / (path + ".ogg")
    file.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-f", "f32le", "-ar", str(RATE),
         "-ac", "1", "-i", "pipe:0", "-c:a", "libopus", "-b:a", "40k", "-application", "audio", str(file)],
        input=samples.astype("<f4").tobytes(), check=True
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ffmpeg", default="ffmpeg")
    args = parser.parse_args()
    for index, bend in enumerate((180, -220, 90), 1):
        render(args.ffmpeg, f"packs/rustle-{index}", foil(.26, [.0,.023,.059,.081,.117,.166], bend), .55)
        render(args.ffmpeg, f"cards/slide-{index}", paper(.22, 1150+index*280), .40)
        render(args.ffmpeg, f"cards/flip-{index}", paper(.19, 2150+index*220, 3860-index*210), .62)
    render(args.ffmpeg, "packs/tear", foil(.36, [0,.018,.031,.058,.079,.101,.119,.149,.183,.219], 130), .72)
    render(args.ffmpeg, "packs/separate", foil(.29, [0,.042,.068,.119,.168], -370), .43)
    shimmer = silence(.31)
    strike(shimmer, .018, 1420, .22, seconds=.23)
    layer(shimmer, noise(.19, 4750, 1850, .025, .070), 0, .20)
    render(args.ffmpeg, "packs/shimmer", shimmer, .31)
    render(args.ffmpeg, "cards/stack", paper(.30, 1250, 1650), .53)
    render(args.ffmpeg, "cards/place", paper(.16, 1480, 2450), .40)
    for name, samples, peak in rarity_assets():
        render(args.ffmpeg, "rarity/" + name, samples, peak)
    for index, (pitch, hardness) in enumerate(((1420, .76), (1880, 1), (1176, .85), (2140, .93)), 1):
        render(args.ffmpeg, f"coins/contact-{index}", coin(pitch, hardness), .63)
    movement = silence(.29)
    for index, pitch in enumerate((1740, 2190, 1360)):
        layer(movement, coin(pitch, .78), index * .032, .30 - index * .05)
    layer(movement, noise(.152, 2220, 900, .013, .049), .019, .13)
    render(args.ffmpeg, "coins/movement", movement, .42)
    settle = coin(1330, 1)
    layer(settle, modal(.15, 199, WOOD), .008, .16)
    render(args.ffmpeg, "coins/settle", settle, .63)
    confirm = silence(.27)
    strike(confirm, .001, 656, .40, WOOD, .17)
    strike(confirm, .036, 994, .18, METAL, .21)
    render(args.ffmpeg, "interface/confirm", confirm, .40)


if __name__ == "__main__":
    main()
