"""Leitor e escritor mínimo de NBT (formato das estruturas do Minecraft), sem dependências."""
import gzip
import struct

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


class Tag:
    """Valor com tipo explícito, para quando o tipo não dá para adivinhar (ex.: Byte, Float)."""
    def __init__(self, kind, value):
        self.kind, self.value = kind, value


def Byte(v): return Tag(BYTE, v)
def Float(v): return Tag(FLOAT, v)
def Double(v): return Tag(DOUBLE, v)
def Int(v): return Tag(INT, v)


def List_(kind, items): return Tag(LIST, (kind, items))


def _kind(v):
    if isinstance(v, Tag): return v.kind
    if isinstance(v, bool): return BYTE
    if isinstance(v, int): return INT
    if isinstance(v, float): return DOUBLE
    if isinstance(v, str): return STRING
    if isinstance(v, dict): return COMPOUND
    if isinstance(v, list): return LIST
    raise TypeError(type(v))


def _write(out, kind, v):
    if isinstance(v, Tag): v = v.value
    if kind == BYTE: out += struct.pack(">b", int(v))
    elif kind == SHORT: out += struct.pack(">h", v)
    elif kind == INT: out += struct.pack(">i", v)
    elif kind == LONG: out += struct.pack(">q", v)
    elif kind == FLOAT: out += struct.pack(">f", v)
    elif kind == DOUBLE: out += struct.pack(">d", v)
    elif kind == STRING:
        b = v.encode("utf-8"); out += struct.pack(">H", len(b)) + b
    elif kind == LIST:
        if isinstance(v, tuple): ek, items = v
        else:
            items = v; ek = _kind(items[0]) if items else END
        out += struct.pack(">bi", ek, len(items))
        for it in items: _write(out, ek, it)
    elif kind == COMPOUND:
        for k, val in v.items():
            vk = _kind(val)
            out += struct.pack(">b", vk); _write(out, STRING, k); _write(out, vk, val)
        out += b"\x00"
    elif kind == INT_ARRAY:
        out += struct.pack(">i", len(v)) + b"".join(struct.pack(">i", x) for x in v)
    else:
        raise ValueError(kind)


def save(path, root):
    out = bytearray(b"\x0a"); _write(out, STRING, ""); _write(out, COMPOUND, root)
    with gzip.open(path, "wb") as f: f.write(bytes(out))


def load(data):
    data = gzip.decompress(data); pos = [0]
    def rd(fmt):
        v = struct.unpack_from(fmt, data, pos[0]); pos[0] += struct.calcsize(fmt); return v[0]
    def rs():
        n = rd(">H"); s = data[pos[0]:pos[0] + n].decode(); pos[0] += n; return s
    def rv(k):
        if k == BYTE: return rd(">b")
        if k == SHORT: return rd(">h")
        if k == INT: return rd(">i")
        if k == LONG: return rd(">q")
        if k == FLOAT: return rd(">f")
        if k == DOUBLE: return rd(">d")
        if k == STRING: return rs()
        if k == BYTE_ARRAY: n = rd(">i"); b = data[pos[0]:pos[0] + n]; pos[0] += n; return list(b)
        if k == LIST: ek = rd(">b"); n = rd(">i"); return [rv(ek) for _ in range(n)]
        if k == COMPOUND:
            d = {}
            while True:
                t = rd(">b")
                if t == 0: return d
                name = rs(); d[name] = rv(t)
        if k == INT_ARRAY: n = rd(">i"); return [rd(">i") for _ in range(n)]
        if k == LONG_ARRAY: n = rd(">i"); return [rd(">q") for _ in range(n)]
    rd(">b"); rs(); return rv(COMPOUND)
