"""Turns the prototype's icons.js (Lucide paths) into core/ui OkIcons.kt. Usage: gen_icons.py icons.js out.kt"""
import re, json, sys
src, out = sys.argv[1], sys.argv[2]
s = open(src, encoding='utf-8').read()
i = s.index('const PI=') + 9
d = 0
for j in range(i, len(s)):
    if s[j] == '{': d += 1
    elif s[j] == '}':
        d -= 1
        if d == 0: break
icons = json.loads(s[i:j + 1])
hue = dict(re.findall(r'(\w+):"(\w)"', s[s.index('const HUE='):]))
def f(x):
    x = float(x); return ('%g' % x)
def attrs(t): return dict(re.findall(r'([\w-]+)="([^"]*)"', t))
def circle(a):
    cx, cy, r = float(a['cx']), float(a['cy']), float(a['r'])
    return 'M%s %sa%s %s 0 1 0 %s 0a%s %s 0 1 0 %s 0' % (f(cx - r), f(cy), f(r), f(r), f(2 * r), f(r), f(r), f(-2 * r))
def rect(a):
    x, y, w, h = (float(a.get(k, 0)) for k in ('x', 'y', 'width', 'height'))
    r = float(a.get('rx', a.get('ry', 0)))
    if r == 0: return 'M%s %sh%sv%sh%sz' % (f(x), f(y), f(w), f(h), f(-w))
    return ('M%s %sh%sa%s %s 0 0 1 %s %sv%sa%s %s 0 0 1 %s %sh%sa%s %s 0 0 1 %s %sv%sa%s %s 0 0 1 %s %sz' % (
        f(x + r), f(y), f(w - 2 * r), f(r), f(r), f(r), f(r), f(h - 2 * r), f(r), f(r), f(-r), f(r),
        f(-(w - 2 * r)), f(r), f(r), f(-r), f(-r), f(-(h - 2 * r)), f(r), f(r), f(r), f(-r)))
def parts(svg):
    res = []
    for m in re.finditer(r'<(\w+)([^>]*?)/?>', svg):
        tag, a = m.group(1), attrs(m.group(2))
        if tag == 'path': dd = a['d']
        elif tag == 'circle': dd = circle(a)
        elif tag == 'rect': dd = rect(a)
        elif tag == 'line': dd = 'M%s %sL%s %s' % (a['x1'], a['y1'], a['x2'], a['y2'])
        elif tag == 'polyline':
            p = a['points'].replace(',', ' ').split(); dd = 'M' + 'L'.join('%s %s' % (p[k], p[k + 1]) for k in range(0, len(p), 2))
        else: raise SystemExit('unknown ' + tag)
        kind = 'Solid' if a.get('fill') == 'currentColor' else 'Soft' if a.get('class') == 'tn' else 'Line'
        res.append((kind, dd))
    return res
extra = {
    'menu': '<path d="M4 6h16"/><path d="M4 12h16"/><path d="M4 18h16"/>',
    'back': '<path d="m15 18-6-6 6-6"/>',
    'next': '<path d="m9 18 6-6-6-6"/>',
    'search': '<circle cx="11" cy="11" r="8" class="tn"/><path d="m21 21-4.3-4.3"/>',
    'help': '<path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"/><path d="M12 17h.01"/>',
}
icons.update(extra)
names = {'x': 'Close', 'bat': 'Battery', 'scr': 'Screen', 'cam': 'Camera', 'pic': 'Picture', 'abc': 'Letters', 'calc': 'Calculator',
         'cal': 'Calendar', 'dist': 'Distance', 'temp': 'Temperature', 'full': 'FullScreen', 'log': 'Log', 'ask': 'Ask', 'gear': 'Settings'}
def kname(k): return names.get(k, k[0].upper() + k[1:])
def lit(dd, indent):
    chunks = [dd[k:k + 96] for k in range(0, len(dd), 96)]
    return (' +\n' + indent).join('"%s"' % c for c in chunks)
o = ['package com.shahaabapps.core.ui.icons', '',
     'import androidx.compose.ui.graphics.vector.ImageVector', '',
     '// Generated from the Okiddo prototype\'s icons.js by tools/design/gen_icons.py. Do not edit by hand.',
     '// Icons: Lucide (ISC licence), drawn as a line with one softly filled shape.', '',
     '/** The app\'s icons. Each is a 24 dp line drawing; tint it with `Icon(tint = …)`. */',
     '@Suppress("LargeClass")',
     'object OkIcons {']
for k in icons:
    if k == 'bird': continue
    ps = parts(icons[k])
    o.append('    val %s: ImageVector by lazy {' % kname(k))
    o.append('        okIcon(')
    o.append('            "%s",' % kname(k))
    for kind, dd in ps:
        o.append('            %s(\n                %s,\n            ),' % (kind, lit(dd, '                    ')))
    o.append('        )')
    o.append('    }')
o.append('}')
o.append('')
open(out, 'w', encoding='utf-8', newline='\n').write('\n'.join(o))
print(len(icons), 'icons;', 'hues:', sorted(set(hue.values())))
