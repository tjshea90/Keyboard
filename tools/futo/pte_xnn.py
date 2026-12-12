"""R46: open the XNNPACK delegate pieces of an ExecuTorch .pte (read only) and print their operations, tensors and named weights.

    python3 -I tools/futo/pte_xnn.py <model.pte> [delegate index ...]      (no index: every delegate, one line per node)

Format: executorch/schema/program.fbs, executorch/backends/xnnpack/serialization/runtime_schema.fbs (ExecuTorch 1.6 wheel). Untrusted input: parsed, never run.
"""
import os
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fbread import Buf, Table
from pte_dump import Program

NODE_NAMES = ['NONE', 'Add', 'FullyConnected', 'Softmax', 'Sigmoid', 'StaticTranspose', 'Clamp', 'Conv2d', 'Div', 'StaticResizeBilinear2D', 'StaticConstantPad', 'AvgPooling2d', 'Minimum', 'DepthwiseConv2d', 'MaxPooling2d', 'Multiply', 'Subtract', 'Floor', 'Convert', 'GlobalAvgPooling2d', 'StaticReshape', 'ArgMaxPooling2d', 'SquareRoot', 'Ceiling', 'Hardswish', 'LeakyReLU', 'Maximum', 'Negate', 'Square', 'ELU', 'Abs', 'PReLU', 'Concatenate2', 'Concatenate3', 'Concatenate4', 'StaticSlice', 'ScaledDotProductAttention', 'BatchMatrixMultiply', 'Concatenate5', 'ConvTranspose2d', 'ReciprocalSquareRoot', 'Log', 'Gelu', 'Tanh', 'Exp', 'Sin', 'Copy', 'Cos', 'ApproxGelu']
N2X1 = ['input1_id', 'input2_id', 'output_id', 'flags']
N1X1 = ['input_id', 'output_id', 'flags']
CONV = ['padding_top', 'padding_right', 'padding_bottom', 'padding_left', 'kernel_height', 'kernel_width', 'subsampling_height', 'subsampling_width', 'dilation_height', 'dilation_width', 'group_input_channels', 'group_output_channels', 'groups', 'adjustment_height', 'adjustment_width', 'input1_id', 'filter_id', 'bias_id', 'output_id', 'flags']
POOL = ['padding_top', 'padding_right', 'padding_bottom', 'padding_left', 'pooling_height', 'pooling_width', 'stride_height', 'stride_width', 'dilation_height', 'dilation_width', 'input_id', 'output_id', 'flags']
CAT = ['axis', 'input1_id', 'input2_id', 'input3_id', 'input4_id', 'output_id', 'flags', 'input5_id']
# fields: name -> kind ('u' = uint, 'f' = float, 'U' = [uint])
SCHEMA = {
    'Add': N2X1, 'Div': N2X1, 'Minimum': N2X1, 'Multiply': N2X1, 'Subtract': N2X1, 'Maximum': N2X1, 'PReLU': N2X1, 'BatchMatrixMultiply': N2X1,
    'Softmax': N1X1, 'Sigmoid': N1X1, 'Clamp': N1X1, 'Floor': N1X1, 'Convert': N1X1, 'GlobalAvgPooling2d': N1X1, 'SquareRoot': N1X1, 'Ceiling': N1X1, 'Hardswish': N1X1,
    'Negate': N1X1, 'Square': N1X1, 'Abs': N1X1, 'ReciprocalSquareRoot': N1X1, 'Log': N1X1, 'Gelu': N1X1, 'Tanh': N1X1, 'Exp': N1X1, 'Sin': N1X1, 'Copy': N1X1, 'Cos': N1X1, 'ApproxGelu': N1X1,
    'Conv2d': CONV, 'DepthwiseConv2d': CONV, 'ConvTranspose2d': CONV,
    'AvgPooling2d': POOL, 'MaxPooling2d': POOL,
    'Concatenate2': CAT, 'Concatenate3': CAT, 'Concatenate4': CAT, 'Concatenate5': CAT,
    'FullyConnected': ['input1_id', 'filter_id', 'bias_id', 'output_id', 'flags'],
}
SPECIAL = {
    'StaticTranspose': [('num_dims', 'u'), ('perm', 'U'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'StaticReshape': [('num_dims', 'u'), ('new_shape', 'U'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'StaticSlice': [('num_dims', 'u'), ('offsets', 'U'), ('sizes', 'U'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'StaticConstantPad': [('pre_paddings', 'U'), ('post_paddings', 'U'), ('padding_value', 'f'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'LeakyReLU': [('negative_slope', 'f'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'ELU': [('alpha', 'f'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
    'StaticResizeBilinear2D': [('new_height', 'u'), ('new_width', 'u'), ('input_id', 'u'), ('output_id', 'u'), ('flags', 'u')],
}
DT = {0: 'invalid', 1: 'fp32', 2: 'fp16', 3: 'qint8', 4: 'quint8', 5: 'qint32', 6: 'qcint8', 7: 'qcint32', 8: 'qcint4', 9: 'qdint8', 10: 'qbint4', 11: 'qpint8', 12: 'int32', 13: 'pfp32', 14: 'bf16'}


class XnnGraph:
    def __init__(self, prog, delegate):
        ref = delegate.table(1)
        loc, idx = ref.i8(0), ref.u32(1)
        if loc == 1:
            blob = prog.segment_bytes(idx)
        else:
            blob = prog.delegate_data[idx].bytes_(0)
        assert blob[4:8] == b'XH00', 'not an XNNPACK blob: %r' % blob[:8]
        hl = struct.unpack_from('<H', blob, 8)[0]
        fb_off, fb_size, cd_off = struct.unpack_from('<III', blob, 10)
        cd_size = struct.unpack_from('<Q', blob, 22)[0]
        self.blob = blob
        self.cd_off, self.cd_size = cd_off, cd_size
        self.root = Buf(blob[fb_off:fb_off + fb_size]).root()
        g = self.root
        self.version = g.string(0)
        self.values = []
        for xv in g.tables(2):
            t, tab = xv.union_table(0, 1)
            if t == 2:
                tab = tab.table(0)           # quantised: the base tensor value
            self.values.append(dict(datatype=DT.get(tab.i8(0) | 0, tab.i8(0)), dims=tab.scalars(2, 'I'), cbuf=tab.u32(3), ext=tab.u32(4), flags=tab.u32(5), quant=(t == 2)))
        self.inputs = g.scalars(4, 'I')
        self.outputs = g.scalars(5, 'I')
        self.consts = [(c.u64(0), c.u64(1), c.string(2)) for c in g.tables(8)]
        self.nodes = []
        for xn in g.tables(1):
            t, tab = xn.union_table(0, 1)
            name = NODE_NAMES[t] if t < len(NODE_NAMES) else 'type%d' % t
            f = {}
            if name in SCHEMA:
                for k, nm in enumerate(SCHEMA[name]):
                    f[nm] = tab.u32(k)
            elif name in SPECIAL:
                for k, (nm, kind) in enumerate(SPECIAL[name]):
                    f[nm] = tab.scalars(k, 'I') if kind == 'U' else (tab.f32(k) if kind == 'f' else tab.u32(k))
            mm = xn.table(3)
            if mm is not None:
                f['minmax'] = (round(mm.f32(0), 6), round(mm.f32(1), 6))
            self.nodes.append((name, f))

    def vname(self, i):
        v = self.values[i]
        s = 'v%d%s' % (i, v['dims'])
        if v['cbuf']:
            off, size, key = self.consts[v['cbuf']]
            s += '=C[%s]' % (short(key) if key else 'inline@%d+%d' % (off, size))
        return s


def short(key):
    if key is None:
        return ''
    k = key
    if len(k) > 65 and k[-65] == '_':
        k = k[:-65]
    return k.replace('p_encoder_', '').replace('backbone_', '')


def describe(prog, delegate_index, quiet=False):
    pl = prog.plan(0)
    g = XnnGraph(prog, pl.delegates[delegate_index])
    print('D%d inputs %s outputs %s (%d nodes, %d values)' % (delegate_index, [g.vname(i) for i in g.inputs], [g.vname(i) for i in g.outputs], len(g.nodes), len(g.values)))
    for n, (name, f) in enumerate(g.nodes):
        parts = []
        for k, v in f.items():
            if k.endswith('_id') and isinstance(v, int):
                if v < len(g.values) and v != 4294967295:
                    parts.append('%s=%s' % (k[:-3], g.vname(v)))
                continue
            if k in ('flags', 'num_dims') or (isinstance(v, int) and v == 0 and k.startswith(('padding', 'adjust'))):
                continue
            parts.append('%s=%s' % (k, v))
        print('  n%d %s %s' % (n, name, ' '.join(parts)))
    return g


if __name__ == '__main__':
    prog = Program(sys.argv[1])
    which = [int(a) for a in sys.argv[2:]] or list(range(len(prog.plan(0).delegates)))
    for d in which:
        describe(prog, d)
