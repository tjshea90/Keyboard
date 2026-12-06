"""R46: turn the official FUTO Swipe DECODER (`magic_macaw`, English / QWERTY, an ExecuTorch .pte with three XNNPACK delegates) into a plain weight file the Kotlin class `FutoDecoder` reads.

    python3 -I tools/futo/pte_to_swen_decoder.py <model_fp32.pte> <out.bin>

Read only on the input (untrusted: parsed, never run). Every value is copied bit for bit (float32, no folding, no rounding); only the file format changes. Same container as the encoder file:
    "SWEN", i32 version = 1, i32 tensor count, then per tensor: i32 name length, name (utf-8), i32 ndim, i32 dims..., f32 data.
Tensors (the order of the graph):
    in.w [256,92] in.b [256]                         input projection: 27 log-emissions | 64 coefficients | lambda  ->  256
    ln1.g ln1.b [256]                                LayerNorm (eps 1e-5), the program's constants 1 and 2
    d0..d7 .down.w [64,256] .down.b [64]             256 -> 64
           .mem.w [15,64]                            depthwise convolution over the 32 frames, 15 taps ([tap][channel]), zero padding 7, no bias
           .up.w [256,64] .up.b [256]                64 -> 256
    ln2.g ln2.b [256]                                LayerNorm (eps 1e-5), the program's constants 3 and 4
    head.w [27,256] head.b [27]                      256 -> 27, ADDED to the encoder's own 27 log-emissions (the first 27 inputs), then log_softmax
"""
import array
import os
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pte_dump import Program
from pte_xnn import XnnGraph


def strip_hash(key):
    if len(key) > 65 and key[-65] == '_' and all(c in '0123456789abcdef' for c in key[-64:]):
        key = key[:-65]
    return key


def main():
    src, dst = sys.argv[1], sys.argv[2]
    prog = Program(src)
    plan = prog.plan(0)
    named = {strip_hash(k): seg for k, seg in prog.named}
    shapes = {}
    for d in range(len(plan.delegates)):
        g = XnnGraph(prog, plan.delegates[d])
        for v in g.values:
            if v['cbuf']:
                _, _, key = g.consts[v['cbuf']]
                if key:
                    k = strip_hash(key)
                    assert shapes.setdefault(k, v['dims']) == v['dims'], 'two shapes for ' + k

    def tensor(key, dims=None):
        raw = prog.segment_bytes(named[key])
        a = array.array('f'); a.frombytes(raw)
        if sys.byteorder != 'little':
            a.byteswap()
        n = 1
        for s in shapes[key]:
            n *= s
        assert len(a) == n, '%s: %d floats, shape %s' % (key, len(a), shapes[key])
        return list(a), (dims or shapes[key])

    out = []
    def put(name, key, dims=None):
        a, shp = tensor(key, dims)
        out.append((name, shp, a))

    cs = prog.root.table(5)
    offs = cs.scalars(1, 'Q'); seg = prog.segment_bytes(cs.u32(0))
    def const(buf, n):
        a = array.array('f'); a.frombytes(seg[offs[buf]:offs[buf] + 4 * n]); return list(a)

    put('in.w', 'p_decoder_input_proj_weight'); put('in.b', 'p_decoder_input_proj_bias')
    out.append(('ln1.g', [256], const(1, 256))); out.append(('ln1.b', [256], const(2, 256)))
    for i in range(8):
        p = 'p_decoder_blocks_%d_' % i
        put('d%d.down.w' % i, p + 'project_down_weight'); put('d%d.down.b' % i, p + 'project_down_bias')
        put('d%d.mem.w' % i, p + 'memory_weight', [15, 64])
        put('d%d.up.w' % i, p + 'project_up_weight'); put('d%d.up.b' % i, p + 'project_up_bias')
    out.append(('ln2.g', [256], const(3, 256))); out.append(('ln2.b', [256], const(4, 256)))
    put('head.w', 'p_decoder_ctc_head_weight'); put('head.b', 'p_decoder_ctc_head_bias')

    total = sum(len(a) for _, _, a in out)
    with open(dst, 'wb') as f:
        f.write(b'SWEN' + struct.pack('<ii', 1, len(out)))
        for name, dims, a in out:
            nb = name.encode('utf-8')
            n = 1
            for x in dims:
                n *= x
            assert n == len(a), name
            f.write(struct.pack('<i', len(nb)) + nb + struct.pack('<i', len(dims)) + b''.join(struct.pack('<i', x) for x in dims))
            f.write(struct.pack('<%df' % len(a), *a))
    print('wrote %s: %d tensors, %d floats (%d bytes)' % (dst, len(out), total, os.path.getsize(dst)))
    ln = {n: a for n, _, a in out}
    print('layer norm gains: ln1 mean %.4f, ln2 mean %.4f; offsets of constants 1-4:' % (sum(ln['ln1.g']) / 256, sum(ln['ln2.g']) / 256), [offs[i] for i in range(1, 6)])


if __name__ == '__main__':
    main()
