#!/usr/bin/env python3
"""Writes src/test/resources/com/b3dgs/sc68/tone.sc68, the test music of the decoder tests.

The music is a 68000 program written for these tests (no third-party code): its init routine
starts Paula channel 0 (left) on a 32-byte square wave at period 428 (about 8,287 Hz on a PAL
Amiga, a tone of about 259 Hz), and its play routine does nothing. The file has two tracks of the
same data: track 1 lasts 100 frames at 50 Hz (2 s), track 2 lasts 50 frames (1 s).

Run: python3 -I tools/make-test-tone.py
"""

import os
import struct

HEADER = b"SC68 Music-file / (c) (BeN)jamin Gerard / SasHipA-Dev  \x00"
LOAD_ADDRESS = 0x8000
AMIGA = 1 << 2

CODE = bytes.fromhex(
    "6000000a"              # +00 bra.w init
    "4e754e71"              # +04 kill: rts, nop
    "4e754e71"              # +08 play: rts, nop
    "43fa002a"              # +0c init: lea sample(pc),a1
    "23c900dff0a0"          # +10 move.l a1,$dff0a0 (AUD0LC)
    "33fc001000dff0a4"      # +16 move.w #16,$dff0a4 (AUD0LEN, words)
    "33fc01ac00dff0a6"      # +1e move.w #428,$dff0a6 (AUD0PER)
    "33fc004000dff0a8"      # +26 move.w #64,$dff0a8 (AUD0VOL)
    "33fc820100dff096"      # +2e move.w #$8201,$dff096 (DMACON: SET, DMAEN, AUD0EN)
    "4e75"                  # +36 rts
) + bytes([100] * 16 + [256 - 100] * 16)  # +38 sample: square wave


def chunk(name, data=b""):
    return b"SC" + name.encode("ascii") + struct.pack("<I", len(data)) + data


def u32(value):
    return struct.pack("<I", value)


def build():
    body = chunk("FN", b"Test tone\x00")
    body += chunk("AN", b"b3dgs\x00")
    for frames, data in ((100, CODE), (50, None)):
        body += chunk("MU")
        body += chunk("AT", u32(LOAD_ADDRESS))
        body += chunk("TY", u32(AMIGA))
        body += chunk("FQ", u32(50))
        body += chunk("FR", u32(frames))
        body += chunk("LP", u32(1))
        if data is not None:
            body += chunk("DA", data)
    body += chunk("EF")
    return HEADER + b"SC68" + u32(len(body)) + body


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    target = os.path.join(root, "src", "test", "resources", "com", "b3dgs", "sc68", "tone.sc68")
    with open(target, "wb") as out:
        out.write(build())
    print(target)


if __name__ == "__main__":
    main()
