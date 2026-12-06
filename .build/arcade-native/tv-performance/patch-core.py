#!/usr/bin/env python3
"""Backport GLideN64's confirmed Mario Kart 64 split-screen microcode fix."""
from pathlib import Path
import sys
p=Path(sys.argv[1])/'GLideN64/src/GBI.cpp'
s=p.read_text()
anchor='    { F3D,          false,  true,   false,  false,  0xfff0637d }, // Caribbean Nights'
assert s.count(anchor)==1 and '0xf89248e1' not in s
s=s.replace(anchor,'    { F3DEX095,     false,  false,  true,   true,   0xf89248e1 }, // Mario Kart 64, F3DLX 0.95\n'+anchor)
p.write_text(s)
assert s.count('0xf89248e1')==1
print('PASS GLideN64 upstream 525625907e9c11ef1326d9775276d0bfed7beba3 backport')
