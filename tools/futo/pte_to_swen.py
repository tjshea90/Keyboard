"""R46: turn the official FUTO Swipe encoder (an ExecuTorch .pte, XNNPACK delegates) into a plain weight file the Kotlin network reads.

    python3 -I tools/futo/pte_to_swen.py <model_fp32.pte> <out.bin> [--npz <out.npz>]

Read only on the input (untrusted: parsed, never run). Every value is copied bit for bit (float32, no folding, no rounding); only the file format changes (the licence's "modified" notice
is therefore a format conversion, see research/R46-futo-official-model.md). Output format (little endian), the same container the open network used:
    "SWEN", i32 version = 1, i32 tensor count, then per tensor: i32 name length, name (utf-8), i32 ndim, i32 dims..., f32 data.
Tensor layouts (the XNNPACK ones: channels last):
    savgol.d1 [7] savgol.d2 [7]                      7-tap Savitzky-Golay filters (first / second derivative); the x, y and heading copies in the file are identical (checked)
    stem.w [128,7,8] stem.b [128]                    input convolution, [out][tap][in], zero padding 3
    b0..b4 .dw.w [7,128] .dw.b [128]                 depthwise convolution, [tap][channel], dilation 1 2 3 5 8
           .pw1.w [512,128] .pw1.b [512]             1x1 expansion, [out][in]
           .grn.g [256] .grn.b [256]                 global response norm scale and shift (the program's constants)
           .pw2.w [128,256] .pw2.b [128]
           .se1.w [32,128] .se1.b [32] .se2.w [128,32] .se2.b [128]
    adapter.w [256,2,128] adapter.b [256]            stride 2 convolution, [out][tap][in]
    lambda.w [256] lambda.b [1] coeff.w [64,256] coeff.b [64]
"""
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
    npz = sys.argv[sys.argv.index('--npz') + 1] if '--npz' in sys.argv else None
    prog = Program(src)
    plan = prog.plan(0)

    # 1) every named weight, with the shape the XNNPACK graph gives it
    named = {}                                   # stripped key -> segment index
    for key, seg in prog.named:
        named[strip_hash(key)] = seg
    shapes = {}
    for d in range(len(plan.delegates)):
        g = XnnGraph(prog, plan.delegates[d])
        for v in g.values:
            if v['cbuf']:
                _, _, key = g.consts[v['cbuf']]
                if key:
                    k = strip_hash(key)
                    assert shapes.setdefault(k, v['dims']) == v['dims'], 'two shapes for ' + k
    import array
    def tensor(key):
        raw = prog.segment_bytes(named[key])
        a = array.array('f'); a.frombytes(raw)
        if sys.byteorder != 'little':
            a.byteswap()
        n = 1
        for s in shapes[key]:
            n *= s
        assert len(a) == n, '%s: %d floats, shape %s' % (key, len(a), shapes[key])
        return list(a), shapes[key]

    out = []          # (name, dims, floats)
    def put(name, key, dims=None):
        a, shp = tensor(key)
        out.append((name, dims or shp, a))
        return a

    # Savitzky-Golay filters (the file has x / y / heading copies; they must be identical)
    d1 = [tensor('p_encoder_savgol_d1_%s_weight' % s)[0] for s in ('x', 'y', 'curv')]
    d2 = [tensor('p_encoder_savgol_d2_%s_weight' % s)[0] for s in ('x', 'y')]
    assert d1[0] == d1[1] == d1[2] and d2[0] == d2[1], 'the Savitzky-Golay copies differ'
    out.append(('savgol.d1', [7], d1[0])); out.append(('savgol.d2', [7], d2[0]))

    put('stem.w', 'p_encoder_backbone_input_conv_weight', [128, 7, 8]); put('stem.b', 'p_encoder_backbone_input_conv_bias')
    # program constants: the GRN scale and shift of every block, buffers 1..10 (gamma, beta), then the scalar constants
    cs = prog.root.table(5)
    offs = cs.scalars(1, 'Q'); seg = prog.segment_bytes(cs.u32(0))
    def const(buf, n):
        a = array.array('f'); a.frombytes(seg[offs[buf]:offs[buf] + 4 * n]); return list(a)
    for i in range(5):
        for s, nm in (('dwconv_weight', 'dw.w'), ('dwconv_bias', 'dw.b'), ('pwconv1_weight', 'pw1.w'), ('pwconv1_bias', 'pw1.b')):
            put('b%d.%s' % (i, nm), 'p_encoder_backbone_blocks_%d_%s' % (i, s), {'dw.w': [7, 128], 'pw1.w': [512, 128]}.get(nm))
        gamma, beta = const(1 + 2 * i, 256), const(2 + 2 * i, 256)
        out.append(('b%d.grn.g' % i, [256], gamma)); out.append(('b%d.grn.b' % i, [256], beta))
        for s, nm in (('pwconv2_weight', 'pw2.w'), ('pwconv2_bias', 'pw2.b'), ('se_fc1_weight', 'se1.w'), ('se_fc1_bias', 'se1.b'), ('se_fc2_weight', 'se2.w'), ('se_fc2_bias', 'se2.b')):
            put('b%d.%s' % (i, nm), 'p_encoder_backbone_blocks_%d_%s' % (i, s), [128, 256] if nm == 'pw2.w' else None)
    put('adapter.w', 'p_encoder_adapter_0_weight', [256, 2, 128]); put('adapter.b', 'p_encoder_adapter_0_bias')
    put('lambda.w', 'p_encoder_spatial_head_lambda_proj_weight', [256]); put('lambda.b', 'p_encoder_spatial_head_lambda_proj_bias')
    put('coeff.w', 'p_encoder_spatial_head_coeff_proj_weight'); put('coeff.b', 'p_encoder_spatial_head_coeff_proj_bias')
    # the scalar constants the graph uses (checked against what the Kotlin code hard-codes)
    scal = {'speed_eps': const(11, 1)[0], 'two_pi': const(12, 1)[0], 'grn_eps': const(13, 1)[0], 'pi': const(14, 1)[0]}
    assert abs(scal['speed_eps'] - 1e-8) < 1e-14 and abs(scal['grn_eps'] - 1e-6) < 1e-12
    assert abs(scal['two_pi'] - 2 * 3.14159265358979) < 1e-5 and abs(scal['pi'] - 3.14159265358979) < 1e-5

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
    print('wrote %s: %d tensors, %d floats (%d bytes); scalars %s' % (dst, len(out), total, os.path.getsize(dst), scal))
    if npz:
        import numpy as np
        np.savez(npz, **{n: np.array(a, dtype=np.float32).reshape(d) for n, d, a in out})
        print('wrote', npz)


if __name__ == '__main__':
    main()
