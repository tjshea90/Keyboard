"""R46: take an ExecuTorch .pte apart (read only): the program header, operators, every instruction of the first execution plan, the tensors, the delegates and the named weights.

    python3 -I tools/futo/pte_dump.py <model.pte> [what]      what = summary (default) | ops | chain | values | named | delegates

The file is the official FUTO Swipe encoder (futo-org/futo-swipe, FUTO Model Weights License 1.0); it is untrusted input: parsed, never run.
"""
import os
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))  # (run with -I: the script's folder is not on the path by itself)
from fbread import Buf, Table

SCALAR = {0: 'byte', 1: 'char', 2: 'short', 3: 'int', 4: 'long', 5: 'half', 6: 'float', 7: 'double', 8: 'complex_half', 9: 'complex_float', 10: 'complex_double', 11: 'bool', 12: 'qint8', 13: 'quint8', 14: 'qint32', 15: 'bfloat16', 16: 'quint4x2', 17: 'quint2x4', 18: 'bits1x8', 19: 'bits2x4', 20: 'bits4x2', 21: 'bits8', 22: 'bits16', 23: 'float8_e5m2', 24: 'float8_e4m3fn', 25: 'float8_e5m2fnuz', 26: 'float8_e4m3fnuz', 27: 'uint16', 28: 'uint32', 29: 'uint64'}
KT = {0: 'None', 1: 'Null', 2: 'Int', 3: 'Bool', 4: 'Double', 5: 'Tensor', 6: 'String', 7: 'IntList', 8: 'BoolList', 9: 'DoubleList', 10: 'TensorList', 11: 'OptionalTensorList'}
IA = {0: 'None', 1: 'KernelCall', 2: 'DelegateCall', 3: 'MoveCall', 4: 'JumpFalseCall', 5: 'FreeCall'}


def load(path):
    d = open(path, 'rb').read()
    assert d[4:8] == b'ET12', 'not an ExecuTorch program'
    eh = None
    if d[8:12] == b'eh00':
        hl = struct.unpack_from('<I', d, 12)[0]
        prog_size, seg_base, seg_size = struct.unpack_from('<QQQ', d, 16)
        eh = (prog_size, seg_base, seg_size)
    return d, eh


class Program:
    def __init__(self, path):
        self.d, self.eh = load(path)
        prog_end = self.eh[0] if self.eh else len(self.d)
        self.buf = Buf(self.d)
        self.root = self.buf.root()
        self.seg_base = self.eh[1] if self.eh else len(self.d)
        self.version = self.root.u32(0)
        self.plans = self.root.tables(1)
        self.constants = self.root.tables(2)
        self.delegate_data = self.root.tables(3)
        self.segments = [(t.u64(0), t.u64(1)) for t in self.root.tables(4)]
        cs = self.root.table(5)
        self.named = []
        # named_data: [NamedData{key: string, segment_index: uint}] (the slot is found by looking: it is the first vector of tables with a string in slot 0 after slot 5)
        for slot in range(6, self.root.slots()):
            if self.root.has(slot):
                try:
                    ts = self.root.tables(slot)
                    if ts and ts[0].string(0) is not None:
                        self.named = [(t.string(0), t.u32(1)) for t in ts]
                        self.named_slot = slot
                        break
                except Exception:
                    pass

    def segment_bytes(self, i):
        off, size = self.segments[i]
        return self.d[self.seg_base + off:self.seg_base + off + size]

    def plan(self, i=0):
        return Plan(self, self.plans[i])


class Plan:
    def __init__(self, prog, t):
        self.prog = prog
        self.t = t
        self.name = t.string(0)
        self.values = t.tables(2)
        self.inputs = t.scalars(3, 'i')
        self.outputs = t.scalars(4, 'i')
        self.chains = t.tables(5)
        self.operators = [(o.string(0), o.string(1)) for o in t.tables(6)]
        self.delegates = t.tables(7)

    def value(self, i):
        e = self.values[i]
        kt, tab = e.union_table(0, 1)
        return KT.get(kt, kt), tab

    def tensor_info(self, i):
        k, tab = self.value(i)
        if k != 'Tensor':
            return k, tab
        return k, dict(dtype=SCALAR.get(tab.i8(0), tab.i8(0)), sizes=tab.scalars(2, 'i'), dim_order=tab.scalars(3, 'B'), data_buffer_idx=tab.u32(5), storage_offset=tab.i32(1), shape_dynamism=tab.i8(8))

    def describe_value(self, i):
        k, info = self.tensor_info(i)
        if k == 'Tensor':
            c = ' const#%d' % info['data_buffer_idx'] if info['data_buffer_idx'] else ''
            return 'v%d:%s%s%s' % (i, info['dtype'], info['sizes'], c)
        if k in ('Int', 'Bool', 'Double'):
            tab = self.value(i)[1]
            slot = 0
            return 'v%d:%s(%s)' % (i, k, getattr(tab, {'Int': 'i64', 'Bool': 'bool', 'Double': 'f64'}[k])(0))
        if k == 'IntList':
            tab = self.value(i)[1]
            return 'v%d:IntList%s' % (i, self.int_list(tab))
        return 'v%d:%s' % (i, k)

    def int_list(self, tab):
        # IntList { items: [long] } (the items are EValue indices)
        return tab.scalars(0, 'q') if tab is not None else None


def main():
    path = sys.argv[1]
    what = sys.argv[2] if len(sys.argv) > 2 else 'summary'
    p = Program(path)
    pl = p.plan(0)
    if what == 'summary':
        print('file bytes', len(p.d), 'extended header (program_size, segment_base, segment_size)', p.eh)
        print('version', p.version, 'plans', len(p.plans), 'constant buffers', len(p.constants), 'delegate data', len(p.delegate_data), 'segments', p.segments[:6], '... total', len(p.segments))
        print('root slots', p.root.slots(), 'named entries', len(p.named))
        print('plan', pl.name, 'values', len(pl.values), 'inputs', pl.inputs, 'outputs', pl.outputs, 'chains', len(pl.chains), 'operators', len(pl.operators), 'delegates', len(pl.delegates))
        for i in pl.inputs:
            print('  input', pl.describe_value(i))
        for i in pl.outputs:
            print('  output', pl.describe_value(i))
    elif what == 'ops':
        for i, (n, o) in enumerate(pl.operators):
            print(i, n, o or '')
    elif what == 'named':
        for k, s in p.named:
            print(s, p.segments[s], k[:70])
    elif what == 'delegates':
        for i, dl in enumerate(pl.delegates):
            ref = dl.table(1)
            loc = ref.i8(0) if ref else None
            idx = ref.u32(1) if ref else None
            specs = dl.tables(2)
            print(i, dl.string(0), 'location', loc, 'index', idx, 'compile_specs', len(specs))
    elif what == 'chain':
        ch = pl.chains[0]
        print('chain inputs', ch.scalars(0, 'i'), 'outputs', ch.scalars(1, 'i'))
        for n, ins in enumerate(ch.tables(2)):
            kt, tab = ins.union_table(0, 1)
            if IA.get(kt) == 'KernelCall':
                oi = tab.i32(0)
                args = tab.scalars(1, 'i')
                print(n, 'KERNEL', pl.operators[oi][0], 'args', [pl.describe_value(a) for a in args])
            elif IA.get(kt) == 'DelegateCall':
                args = tab.scalars(1, 'i')
                print(n, 'DELEGATE', tab.i32(0), 'args', [pl.describe_value(a) for a in args])
            else:
                print(n, IA.get(kt, kt), tab and [tab.i32(0)])
    elif what == 'values':
        for i in range(len(pl.values)):
            print(pl.describe_value(i))


if __name__ == '__main__':
    main()
