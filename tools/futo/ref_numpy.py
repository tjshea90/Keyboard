"""R46: the official FUTO Swipe encoder in plain numpy, written from the graph in the .pte (tools/futo/pte_xnn.py) and checked against the real ExecuTorch runtime.

    python3 -I tools/futo/ref_numpy.py <futo_encoder.swen>          (self test on the model card's example swipe: prints the greedy word)

A reference for the Kotlin network (`FutoNet`): the same steps in the same order, so a mismatch can be located by stage. Not used by the app.
Weight file: the output of tools/futo/pte_to_swen.py.
"""
import struct
import sys

import numpy as np


def load_swen(path):
    d = open(path, 'rb').read()
    assert d[:4] == b'SWEN' and struct.unpack_from('<i', d, 4)[0] == 1
    n = struct.unpack_from('<i', d, 8)[0]
    p = 12
    w = {}
    for _ in range(n):
        ln = struct.unpack_from('<i', d, p)[0]; p += 4
        name = d[p:p + ln].decode(); p += ln
        nd = struct.unpack_from('<i', d, p)[0]; p += 4
        dims = struct.unpack_from('<%di' % nd, d, p); p += 4 * nd
        size = int(np.prod(dims))
        w[name] = np.frombuffer(d, dtype='<f4', count=size, offset=p).reshape(dims).astype(np.float32); p += 4 * size
    return w


def sigmoid(x):
    return 1.0 / (1.0 + np.exp(-x))


def hardswish(x):
    return x * np.clip(x + 3.0, 0.0, 6.0) / 6.0


def conv_t(x, k, dil=1):
    """x [T], k [7]: correlation with edge padding of 3 * dil on both sides (the graph pads with copies of the end values)."""
    pad = 3 * dil
    p = np.concatenate([np.full(pad, x[0], np.float32), x, np.full(pad, x[-1], np.float32)])
    return np.array([sum(k[j] * p[t + j * dil] for j in range(7)) for t in range(len(x))], dtype=np.float32)


def features(w, xy):
    """xy [2, 64] -> [8, 64]: x, y, dx, dy, d2x, d2y, speed, heading change (clamped to +-2)."""
    x, y = xy[0].astype(np.float32), xy[1].astype(np.float32)
    d1, d2 = w['savgol.d1'], w['savgol.d2']
    dx, dy = conv_t(x, d1), conv_t(y, d1)
    d2x, d2y = conv_t(x, d2), conv_t(y, d2)
    th = np.unwrap(np.arctan2(dy, dx)).astype(np.float32)       # (the graph: atan2, diff, wrap by 2 pi, cumsum: the same as unwrap)
    dth = conv_t(th, d1)
    speed = np.sqrt(dx * dx + dy * dy + np.float32(1e-8))
    return np.stack([x, y, dx, dy, d2x, d2y, speed, np.clip(dth, -2.0, 2.0)]).astype(np.float32)


def encoder(w, xy, keys):
    """xy [2,64], keys [K,2] in 0..1 -> (log_emissions [32, K+1] with the blank last, coefficients [32,64], lambda [32])."""
    f = features(w, xy)                                         # [8, 64]
    # stem: kernel 7, zero padding 3, then hardswish; h is [64, 128] (time major)
    sw = w['stem.w']                                            # [128, 7, 8]
    pad = np.pad(f.T, ((3, 3), (0, 0)))                         # [70, 8]
    h = np.stack([sum(pad[t + j] @ sw[:, j, :].T for j in range(7)) for t in range(64)]) + w['stem.b']
    h = hardswish(h).astype(np.float32)
    for i, dil in enumerate((1, 2, 3, 5, 8)):
        dw = w['b%d.dw.w' % i]                                  # [7, 128]
        p = np.pad(h, ((3 * dil, 3 * dil), (0, 0)))
        u = np.stack([sum(p[t + j * dil] * dw[j] for j in range(7)) for t in range(64)]) + w['b%d.dw.b' % i]
        v = u @ w['b%d.pw1.w' % i].T + w['b%d.pw1.b' % i]       # [64, 512]
        a, b = v[:, :256], v[:, 256:]
        g = sigmoid(a) * b                                      # the first half is the gate (graph: Sigmoid on the first split output)
        gx = np.sqrt((g * g).mean(axis=0) + 1e-6)               # [256] root mean square over time
        nx = gx / (gx.mean() + 1e-6)
        g = w['b%d.grn.g' % i] * (g * nx) + w['b%d.grn.b' % i] + g
        o = g @ w['b%d.pw2.w' % i].T + w['b%d.pw2.b' % i]       # [64, 128]
        sq = o.mean(axis=0)
        s = np.maximum(w['b%d.se1.w' % i] @ sq + w['b%d.se1.b' % i], 0.0)
        s = sigmoid(w['b%d.se2.w' % i] @ s + w['b%d.se2.b' % i])
        h = (h + o * s).astype(np.float32)
    aw = w['adapter.w']                                         # [256, 2, 128]
    ad = np.stack([h[2 * t] @ aw[:, 0, :].T + h[2 * t + 1] @ aw[:, 1, :].T for t in range(32)]) + w['adapter.b']   # [32, 256]
    gate = ad @ w['lambda.w'] + w['lambda.b'][0]                # [32]
    coef = ad @ w['coeff.w'].T + w['coeff.b']                   # [32, 64]
    lam = sigmoid(gate)
    ux = np.cos(np.pi * keys[:, 0:1] * np.arange(8)[None, :])   # [K, 8]
    vy = np.cos(np.pi * keys[:, 1:2] * np.arange(8)[None, :])
    phi = (ux[:, :, None] * vy[:, None, :]).reshape(len(keys), 64)   # [K, 64]: index u*8+v
    z = coef @ phi.T                                            # [32, K]
    z = z - z.max(axis=1, keepdims=True)
    logp = z - np.log(np.exp(z).sum(axis=1, keepdims=True))
    em = np.concatenate([logp + np.log(lam)[:, None], np.log(1.0 - lam)[:, None]], axis=1)
    return np.maximum(em, -100.0).astype(np.float32), coef.astype(np.float32), lam.astype(np.float32)


if __name__ == '__main__':
    w = load_swen(sys.argv[1])
    sys.path.insert(0, __file__.rsplit('/', 1)[0])
    LET = 'abcdefghijklmnopqrstuvwxyz'
    Q = {'a': (0.10, 0.5), 'b': (0.60, 0.833), 'c': (0.40, 0.833), 'd': (0.30, 0.5), 'e': (0.25, 0.167), 'f': (0.40, 0.5), 'g': (0.50, 0.5), 'h': (0.60, 0.5), 'i': (0.75, 0.167),
         'j': (0.70, 0.5), 'k': (0.80, 0.5), 'l': (0.90, 0.5), 'm': (0.80, 0.833), 'n': (0.70, 0.833), 'o': (0.85, 0.167), 'p': (0.95, 0.167), 'q': (0.05, 0.167), 'r': (0.35, 0.167),
         's': (0.20, 0.5), 't': (0.45, 0.167), 'u': (0.65, 0.167), 'v': (0.50, 0.833), 'w': (0.15, 0.167), 'x': (0.30, 0.833), 'y': (0.55, 0.167), 'z': (0.20, 0.833)}
    keys = np.array([Q[c] for c in LET], dtype=np.float32)
    px = [0.4141, 0.4478, 0.5, 0.5741, 0.6599, 0.7256, 0.7744, 0.8098, 0.8485, 0.867, 0.8737, 0.8653, 0.8418, 0.8182, 0.8098, 0.7963, 0.7946, 0.8081, 0.8418, 0.8704, 0.9057, 0.9259, 0.9545, 0.9697, 0.968,
          0.9529, 0.9141, 0.8468, 0.7811, 0.7273, 0.6869, 0.6616, 0.6582, 0.6431, 0.6061, 0.5572, 0.5067, 0.4663, 0.4495, 0.4461, 0.4411, 0.4192, 0.3872, 0.362, 0.3283, 0.2795, 0.2391, 0.2323, 0.2407, 0.2593, 0.2879, 0.3249, 0.3468, 0.3569]
    py = [0.8991, 0.858, 0.7876, 0.6702, 0.5352, 0.4237, 0.3357, 0.2653, 0.1655, 0.142, 0.142, 0.2183, 0.3709, 0.588, 0.7347, 0.8462, 0.8697, 0.811, 0.6115, 0.4707, 0.3122, 0.2066, 0.1303, 0.1068, 0.1068, 0.1068,
          0.1185, 0.1596, 0.1772, 0.1772, 0.1772, 0.189, 0.189, 0.189, 0.1831, 0.189, 0.189, 0.189, 0.189, 0.189, 0.1831, 0.1831, 0.1831, 0.1831, 0.1831, 0.1948, 0.189, 0.1948, 0.189, 0.189, 0.189, 0.1831, 0.1831, 0.1831]
    pt = [0.0, 100, 149, 197, 246, 297, 348, 399, 449, 498, 548, 598, 648, 698, 749, 799, 849, 949, 999, 1047, 1100, 1152, 1197, 1248, 1314, 1364, 1414, 1465, 1515, 1565, 1614, 1666, 1715, 1851, 1898, 1951, 1998, 2049,
          2097, 2165, 2231, 2279, 2331, 2382, 2431, 2481, 2532, 2584, 2649, 2700, 2751, 2798, 2848, 2899]
    t = np.array(pt) - pt[0]
    n60 = max(2, round(t[-1] / (1000.0 / 60.0)) + 1)
    tt = np.linspace(0.0, t[-1], n60)
    x, y = np.interp(tt, t, px), np.interp(tt, t, py)
    idx = np.linspace(0, len(x) - 1, 64)
    xy = np.stack([np.interp(idx, np.arange(len(x)), x), np.interp(idx, np.arange(len(y)), y)]).astype(np.float32)
    em, coef, lam = encoder(w, xy, keys)
    out, prev = [], -1
    for c in em.argmax(axis=1):
        if c != prev and c != 26:
            out.append(LET[c])
        prev = c
    print('greedy:', ''.join(out))
    np.savez(sys.argv[2], em=em, coef=coef, lam=lam, xy=xy) if len(sys.argv) > 2 else None
