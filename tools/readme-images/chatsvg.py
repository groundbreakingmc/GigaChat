"""Draws Minecraft-chat mock-ups as SVG, in the look of the GikyMessage wiki images.

Text is written with & codes: &0-&f, &#rrggbb, &l &o &n &m &r, a gradient as <#a-#b>text</>,
a text shadow as $#rrggbb (until &r), and {head} or {head:alex} for a player head. Glyphs are embedded as paths, so the picture needs no font.
"""
import re
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from skins import FACES

INTER = '/usr/share/fonts/opentype/inter/Inter-%s.otf'
DEJAVU = '/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf'
CAP = 4.3
LINE = 9.5
PITCH = 8.9
COLORS = dict(zip('0123456789abcdef', [
    '#000000', '#0000aa', '#00aa00', '#00aaaa', '#aa0000', '#aa00aa', '#ffaa00', '#aaaaaa',
    '#555555', '#5555ff', '#55ff55', '#55ffff', '#ff5555', '#ff55ff', '#ffff55', '#ffffff']))


class Face:
    def __init__(self, path):
        self.font = TTFont(path)
        self.cmap = self.font.getBestCmap()
        self.glyphs = self.font.getGlyphSet()
        self.scale = None

    def has(self, ch):
        return ord(ch) in self.cmap


class Fonts:
    def __init__(self):
        self.faces = {}
        for style, inter, dejavu in (('g', 'Regular', ''), ('b', 'Bold', '-Bold'),
                                     ('i', 'Italic', '-Oblique'), ('z', 'BoldItalic', '-BoldOblique')):
            main, fallback = Face(INTER % inter), Face(DEJAVU % dejavu)
            main.scale = CAP / main.font['OS/2'].sCapHeight
            # The fallback is sized to the main face's x-height, so symbols sit level with letters.
            fallback.scale = CAP / 1493  # DejaVu's cap height in its 2048 units
            self.faces[style] = (main, fallback)

    def glyph(self, ch, style):
        for face in self.faces[style]:
            if face.has(ch):
                name = face.cmap[ord(ch)]
                pen = SVGPathPen(face.glyphs, lambda v: ('%.3f' % v).rstrip('0').rstrip('.'))
                face.glyphs[name].draw(TransformPen(pen, (face.scale, 0, 0, -face.scale, 0, 0)))
                return pen.getCommands(), face.glyphs[name].width * face.scale
        return self.glyph('?', style)


FONTS = Fonts()
TOKEN = re.compile(r'&#([0-9a-fA-F]{6})|&([0-9a-fk-or])|<(#[0-9a-fA-F]{6}(?:-#[0-9a-fA-F]{6})+)>|</>|\{head(?::(\w+))?\}|\$#([0-9a-fA-F]{6})')


def lerp(stops, t):
    rgb = [[int(s[i:i + 2], 16) for i in (1, 3, 5)] for s in stops]
    pos = t * (len(rgb) - 1)
    i = min(int(pos), len(rgb) - 2)
    f = pos - i
    return '#%02x%02x%02x' % tuple(round(rgb[i][k] + (rgb[i + 1][k] - rgb[i][k]) * f) for k in range(3))


def parse(text, base='#ffffff'):
    """Returns cells: [char, color, bold, italic, underline, strike, gradient, shadow]; a head's char is 'HEAD:<skin>'."""
    cells, color, bold, italic, under, strike = [], base, False, False, False, False
    at, gradient, shadow = 0, None, None
    for m in TOKEN.finditer(text):
        for ch in text[at:m.start()]:
            cells.append([ch, color, bold, italic, under, strike, gradient, shadow])
        at = m.end()
        if m.group(0).startswith('{head'):
            cells.append(['HEAD:' + (m.group(4) or 'steve'), color, False, False, False, False, None, None])
        elif m.group(5):
            shadow = '#' + m.group(5).lower()
        elif m.group(0) == '</>':
            gradient = None
        elif m.group(3):
            gradient = (m.group(3).split('-'), len(cells))
        elif m.group(1):
            color, bold, italic, under, strike = '#' + m.group(1).lower(), False, False, False, False
        else:
            code = m.group(2).lower()
            if code in COLORS:
                color, bold, italic, under, strike = COLORS[code], False, False, False, False
            elif code == 'l': bold = True
            elif code == 'o': italic = True
            elif code == 'n': under = True
            elif code == 'm': strike = True
            elif code == 'r': color, bold, italic, under, strike, shadow = base, False, False, False, False, None
    for ch in text[at:]:
        cells.append([ch, color, bold, italic, under, strike, gradient, shadow])
    # Gradients color each visible character of their run.
    runs = {}
    for i, cell in enumerate(cells):
        if cell[6]: runs.setdefault(cell[6][1], []).append(i)
    for start, indexes in runs.items():
        stops = cells[indexes[0]][6][0]
        for n, i in enumerate(indexes):
            cells[i][1] = lerp(stops, n / max(1, len(indexes) - 1))
    return cells


def shade(color):
    return '#%02x%02x%02x' % tuple(int(color[i:i + 2], 16) // 4 for i in (1, 3, 5))


class Canvas:
    def __init__(self):
        self.defs, self.body = {}, []

    def text(self, cells, x, y):
        """Draws cells with the baseline at y; returns the x after the last one and each cell's x."""
        starts = []
        for ch, color, bold, italic, under, strike, _, shadow in cells:
            starts.append(x)
            if ch.startswith('HEAD:'):
                self.head(x, y, ch[5:])
                x += 9
                continue
            style = 'z' if bold and italic else 'b' if bold else 'i' if italic else 'g'
            path, advance = FONTS.glyph(ch, style)
            if ch != ' ':
                gid = '%s%x' % (style, ord(ch))
                self.defs[gid] = path
                self.body.append('<use href="#%s" x="%.3f" y="%.2f" fill="%s"/>' % (gid, x + 0.62, y + 0.62, shadow or shade(color)))
                self.body.append('<use href="#%s" x="%.3f" y="%.2f" fill="%s"/>' % (gid, x, y, color))
            for on, dy in ((under, 0.75), (strike, -1.85)):
                if on:
                    self.body.append('<rect x="%.3f" y="%.2f" width="%.3f" height="0.5" fill="%s"/>' % (x - 0.1, y + dy, advance + 0.2, color))
            x += advance
        starts.append(x)
        return x, starts

    def head(self, x, y, skin='steve'):
        """A face of skins.py, 8 by 8 chat pixels, as the game draws it in a line."""
        rows = FACES.get(skin, FACES['steve'])
        # On whole screen pixels and without smoothing, so no seams show between the squares.
        left, top = round(x * 3) / 3, round((y - 6.15) * 3) / 3
        self.body.append('<g transform="translate(%.4f %.4f)" shape-rendering="crispEdges">' % (left, top))
        for r, row in enumerate(rows):
            colors, c = row.split(), 0
            while c < 8:
                end = c
                while end < 8 and colors[end] == colors[c]: end += 1
                self.body.append('<rect x="%d" y="%d" width="%d" height="1" fill="#%s"/>' % (c, r, end - c, colors[c]))
                c = end
        self.body.append('</g>')

    def rect(self, x, y, w, h, fill, extra=''):
        self.body.append('<rect x="%.3f" y="%.3f" width="%.3f" height="%.3f" fill="%s"%s/>' % (x, y, w, h, fill, extra))


def measure(cells):
    return Canvas().text(cells, 0, 0)[0]


def render(lines, tooltip=None, hover=None, caption=None, actionbar=None, min_width=0):
    """
    lines: chat lines, bottom one last. tooltip: lines of a hover box. hover: (line index, text to
    point at). caption: (text, monospace text) under the chat. actionbar: a line shown centered above.
    """
    parsed = [parse(line) for line in lines]
    tip = [parse(line) for line in (tooltip or [])]
    widths = [measure(cells) for cells in parsed]
    chat_w = max(widths + [0]) + 2.4
    tip_w = max([measure(cells) for cells in tip] + [0]) + 5.4
    tip_h = PITCH * len(tip) + 3 if tip else 0
    hover_line = hover[0] if hover else len(lines) - 1
    # Where the pointer rests: the middle of the hovered text.
    pointer = None
    if hover:
        plain = ''.join(c[0] if len(c[0]) == 1 else '\x00' for c in parsed[hover_line])
        start = plain.index(hover[1])
        probe = Canvas()
        _, xs = probe.text(parsed[hover_line], 4.5, 0)
        pointer = (xs[start] + xs[start + len(hover[1])]) / 2
    bar_h = 12 if actionbar else 0
    above = LINE * hover_line
    if caption:
        min_width = max(min_width, 46 + 6.5 * len(caption[0]) + 7.6 * len(caption[1] if len(caption) > 1 else ''))
    # As in the game, the box floats next to the pointer, over whatever is behind it: up and to the
    # right, or to the left of the pointer where the right side would widen the picture. Its bottom
    # is level with the tip of the pointer.
    mouse = above + 4.6
    top = (max(1.5, tip_h + 1.5 - mouse) if tip else 1.5) + bar_h
    width = max(chat_w + 6.6, min_width / 3)
    tip_x = 0
    if tip:
        tip_x = pointer + 3
        if tip_x + tip_w + 3 > width and pointer - tip_w - 1 > 2:
            tip_x = pointer - tip_w - 1
        width = max(width, tip_x + tip_w + 3)
    chat_w = width - 6.6
    canvas = Canvas()
    if actionbar:
        cells = parse(actionbar)
        canvas.text(cells, (width - measure(cells)) / 2, top - 5)
    for i, cells in enumerate(parsed):
        y = top + LINE * i
        canvas.rect(3.3, y, chat_w, LINE, 'rgba(0,0,0,0.38)')
        canvas.text(cells, 4.5, y + 6.9)
    bottom = top + LINE * len(lines)
    if tip:
        y1 = top + mouse
        y0 = y1 - tip_h
        canvas.rect(tip_x, y0 + 0.6, tip_w, tip_h - 1.2, '#100010', ' fill-opacity="0.94"')
        canvas.rect(tip_x + 0.6, y0, tip_w - 1.2, tip_h, '#100010', ' fill-opacity="0.94"')
        canvas.rect(tip_x + 0.6, y0 + 0.6, tip_w - 1.2, 0.6, '#5000ff', ' fill-opacity="0.6"')
        canvas.rect(tip_x + 0.6, y1 - 1.2, tip_w - 1.2, 0.6, '#28007f', ' fill-opacity="0.6"')
        canvas.rect(tip_x + 0.6, y0 + 1.2, 0.6, tip_h - 2.4, 'url(#tipb)')
        canvas.rect(tip_x + tip_w - 1.2, y0 + 1.2, 0.6, tip_h - 2.4, 'url(#tipb)')
        for i, cells in enumerate(tip):
            canvas.text(cells, tip_x + 2.4, y0 + 8.2 + PITCH * i)
    foot = 30 if caption else 8
    w_px, h_px = round(width * 3), round(bottom * 3 + foot + 4)
    out = ['<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d">' % (w_px, h_px, w_px, h_px),
           '<defs><linearGradient id="tipb" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#5000ff" stop-opacity="0.6"/>'
           '<stop offset="1" stop-color="#28007f" stop-opacity="0.6"/></linearGradient>']
    out += ['<path id="%s" d="%s"/>' % item for item in canvas.defs.items()]
    out.append('</defs>')
    out.append('<rect x="0.5" y="0.5" width="%d" height="%d" rx="7" fill="#1d1f24" stroke="#3a3f47"/>' % (w_px - 1, h_px - 1))
    out.append('<g transform="scale(3)">')
    out += canvas.body
    out.append('</g>')
    if pointer is not None:
        out.append('<path transform="translate(%.1f %.1f) scale(1.15)" d="M0 0 L0 15 L4 11 L7 17 L9.5 16 L6.6 10 L12 10 Z" '
                   'fill="#ffffff" stroke="#000000" stroke-width="1.1" stroke-linejoin="round"/>' % (pointer * 3, (top + mouse) * 3))
    if caption:
        y = h_px - 12
        sans = "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif"
        mono = "ui-monospace, SFMono-Regular, Menlo, Consolas, 'Liberation Mono', monospace"
        out.append('<g transform="translate(14 %d)" fill="none" stroke="#aab1bb" stroke-width="1.4"><rect x="1" y="0.5" width="9" height="13" rx="4.5"/>'
                   '<line x1="5.5" y1="0.5" x2="5.5" y2="5"/></g>' % (y - 11))
        tail = '<tspan font-family="%s" fill="#e6edf3" xml:space="preserve">%s</tspan>' % (mono, esc(caption[1])) if len(caption) > 1 and caption[1] else ''
        out.append('<text x="32" y="%d" font-family="%s" font-size="12.5" fill="#aab1bb">%s%s</text>' % (y, sans, esc(caption[0]), tail))
    out.append('</svg>')
    return '\n'.join(out) + '\n'


def esc(text):
    return text.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
