"""Prepare compact, original BattleCards shop effects from three recorded sound sheets.

Usage: python tools/prepare-shop-audio.py <source-directory>
The source directory contains the original physical, coin and rarity WAV takes.
"""
import array
import pathlib
import sys
import wave

SOURCE = pathlib.Path(sys.argv[1])
OUTPUT = pathlib.Path(__file__).resolve().parents[1] / 'src/main/resources/static/audio/shop-v2'
RATE = 32000


def read_sheet(pattern):
    paths = list(SOURCE.glob(pattern))
    if len(paths) != 1:
        raise ValueError(f'Expected a single source for {pattern}')
    with wave.open(str(paths[0]), 'rb') as source:
        if source.getsampwidth() != 2 or source.getnchannels() != 2:
            raise ValueError('Expected stereo PCM16')
        return array.array('h', source.readframes(source.getnframes())), source.getframerate()


def segment(sheet, start, end, speed=1.0, fade_in=.008, fade_out=.045):
    data, source_rate = sheet
    length = round((end-start)*RATE/speed)
    result = []
    for index in range(length):
        position = start*source_rate + index*speed*source_rate/RATE
        frame = int(position)
        fraction = position-frame
        fade = min(1, index/(RATE*fade_in), (length-index-1)/(RATE*fade_out))
        for channel in (0, 1):
            left = data[frame*2+channel]
            right = data[min((frame+1)*2+channel, len(data)-2+channel)]
            result.append((left+(right-left)*fraction)*max(0, fade))
    peak = max(1, max(map(abs, result)))
    return [v/peak for v in result]


def mix(*layers):
    length = max(round(delay*RATE)*2+len(clip) for clip, delay, _ in layers)
    result = [0.0]*length
    for clip, delay, gain in layers:
        offset = round(delay*RATE)*2
        for i, value in enumerate(clip):
            result[offset+i] += value*gain
    return result


def write(name, samples, peak=.75):
    path = OUTPUT / (name + '.wav')
    path.parent.mkdir(parents=True, exist_ok=True)
    factor = min(peak/max(1e-9, max(map(abs, samples))), 4)
    pcm = array.array('h', (round(max(-1, min(1, value*factor))*32767) for value in samples))
    with wave.open(str(path), 'wb') as target:
        target.setparams((2, 2, RATE, 0, 'NONE', ''))
        target.writeframes(pcm.tobytes())
    print(f'{name:26s} {len(pcm)/(2*RATE):4.2f}s peak {max(map(abs, pcm))/32767:.2f}')


physical = read_sheet('music-16s-*.wav')
coins = read_sheet('music-12s-*.wav')
rarity = read_sheet('music-24s-*.wav')
tear = segment(physical, 1.97, 2.68, 1.13)
separation = segment(physical, 2.26, 2.65, .92)
glint = segment(physical, 6.07, 6.98, 1.15)
turn = segment(physical, 9.97, 10.26)
place = segment(physical, 13.97, 14.28)

for i, speed in enumerate((.97, 1.07, 1.19), 1):
    write(f'packs/rustle-{i}', segment(physical, .25, .74, speed), .61)
    write(f'cards/slide-{i}', mix((segment(physical,.27,.43,speed),0,.48),
                                (segment(physical,9.97,10.24,speed),.035,.75)), .68)
    write(f'cards/flip-{i}', segment(physical,9.97,10.25,speed), .75)
write('packs/tear', tear, .88)
write('packs/separate', separation, .65)
write('packs/shimmer', glint, .61)
write('cards/stack', mix((turn,0,.72),(place,.105,.88)), .72)
write('cards/place', place, .68)

for i, (start, end) in enumerate(( (0,.34),(1.93,2.31),(3.93,4.32),(5.93,6.37) ),1):
    write(f'coins/contact-{i}', segment(coins,start,end), .79)
movement = segment(coins,7.75,8.50,1.05)
settle = segment(coins,9.97,10.65)
write('coins/movement', movement, .72)
write('coins/settle', mix((settle,0,.92),(segment(coins,3.94,4.32,.90),.10,.36)), .78)

# Every tier has its own envelope; the Ultimate cue combines two distinct source textures.
common = segment(rarity,.03,.36,1.23)
rare = segment(rarity,2.92,3.69,1.15)
super_rare = segment(rarity,5.96,6.96,1.03)
ultra = segment(rarity,8.86,10.50,1.14)
secret = segment(rarity,12.0,15.06,1.58,fade_out=.25)
ultimate = mix((segment(rarity,8.86,10.24,.91),.12,.87),
               (segment(rarity,12.10,14.73,1.35,fade_out=.28),0,.54),
               (segment(physical,6.08,6.80,.84),.37,.35))
astral = segment(rarity,18.21,21.80,1.15,fade_out=.24)
for name, clip, peak in (
    ('common',common,.55), ('rare',rare,.67), ('super-rare',super_rare,.75),
    ('ultra-rare',ultra,.82), ('secret-rare',secret,.82), ('ultimate-rare',ultimate,.87),
    ('astral-rare',astral,.9)):
    write('rarity/'+name,clip,peak)
write('interface/confirm', mix((segment(physical,6.11,6.64,1.30),0,.42),
                               (segment(coins,9.97,10.24,1.12),.08,.5)), .55)
