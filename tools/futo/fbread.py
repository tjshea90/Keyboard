"""A minimal, dependency-free FlatBuffers reader (just enough to take an ExecuTorch .pte apart; R46). Read-only, never executes anything from the file.

Run with python3 -I (isolated): the files it reads are untrusted data.
"""
import struct


class Buf:
    def __init__(self, data, base=0):
        self.d = data
        self.base = base

    def u8(self, o): return self.d[self.base + o]
    def i8(self, o): return struct.unpack_from('<b', self.d, self.base + o)[0]
    def u16(self, o): return struct.unpack_from('<H', self.d, self.base + o)[0]
    def i32(self, o): return struct.unpack_from('<i', self.d, self.base + o)[0]
    def u32(self, o): return struct.unpack_from('<I', self.d, self.base + o)[0]
    def i64(self, o): return struct.unpack_from('<q', self.d, self.base + o)[0]
    def u64(self, o): return struct.unpack_from('<Q', self.d, self.base + o)[0]
    def f32(self, o): return struct.unpack_from('<f', self.d, self.base + o)[0]
    def f64(self, o): return struct.unpack_from('<d', self.d, self.base + o)[0]

    def root(self):
        return Table(self, self.u32(0))


class Table:
    def __init__(self, buf, pos):
        self.b = buf
        self.pos = pos
        self.vt = pos - buf.i32(pos)
        self.vsize = buf.u16(self.vt)

    def off(self, slot):
        o = 4 + 2 * slot
        if o >= self.vsize:
            return 0
        return self.b.u16(self.vt + o)

    def has(self, slot): return self.off(slot) != 0
    def slots(self): return (self.vsize - 4) // 2

    def _sc(self, slot, fn, default=0):
        o = self.off(slot)
        return default if o == 0 else fn(self.pos + o)

    def u8(self, slot, d=0): return self._sc(slot, self.b.u8, d)
    def i8(self, slot, d=0): return self._sc(slot, self.b.i8, d)
    def u32(self, slot, d=0): return self._sc(slot, self.b.u32, d)
    def i32(self, slot, d=0): return self._sc(slot, self.b.i32, d)
    def u64(self, slot, d=0): return self._sc(slot, self.b.u64, d)
    def i64(self, slot, d=0): return self._sc(slot, self.b.i64, d)
    def f32(self, slot, d=0.0): return self._sc(slot, self.b.f32, d)
    def f64(self, slot, d=0.0): return self._sc(slot, self.b.f64, d)
    def bool(self, slot, d=False): return bool(self._sc(slot, self.b.u8, int(d)))

    def table(self, slot):
        o = self.off(slot)
        if o == 0:
            return None
        p = self.pos + o
        return Table(self.b, p + self.b.u32(p))

    def string(self, slot):
        o = self.off(slot)
        if o == 0:
            return None
        p = self.pos + o
        s = p + self.b.u32(p)
        n = self.b.u32(s)
        return bytes(self.b.d[self.b.base + s + 4:self.b.base + s + 4 + n]).decode('utf-8', 'replace')

    def vec(self, slot):
        """(start offset of the first element, length) or None."""
        o = self.off(slot)
        if o == 0:
            return None
        p = self.pos + o
        s = p + self.b.u32(p)
        return s + 4, self.b.u32(s)

    def tables(self, slot):
        v = self.vec(slot)
        if v is None:
            return []
        st, n = v
        out = []
        for i in range(n):
            p = st + 4 * i
            out.append(Table(self.b, p + self.b.u32(p)))
        return out

    def strings(self, slot):
        v = self.vec(slot)
        if v is None:
            return []
        st, n = v
        out = []
        for i in range(n):
            p = st + 4 * i
            s = p + self.b.u32(p)
            ln = self.b.u32(s)
            out.append(bytes(self.b.d[self.b.base + s + 4:self.b.base + s + 4 + ln]).decode('utf-8', 'replace'))
        return out

    def scalars(self, slot, fmt):
        v = self.vec(slot)
        if v is None:
            return []
        st, n = v
        size = struct.calcsize('<' + fmt)
        return list(struct.unpack_from('<%d%s' % (n, fmt), self.b.d, self.b.base + st)) if n else []

    def bytes_(self, slot):
        v = self.vec(slot)
        if v is None:
            return b''
        st, n = v
        return bytes(self.b.d[self.b.base + st:self.b.base + st + n])

    def union_table(self, type_slot, val_slot):
        """(type id, Table) of a union field (the value slot follows the type slot)."""
        t = self.u8(type_slot)
        if t == 0:
            return 0, None
        return t, self.table(val_slot)
