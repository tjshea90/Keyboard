"""R46: golden vectors for the Kotlin network (FutoNetGoldenTest), made by the REAL ExecuTorch runtime running the official encoder.

    LD_LIBRARY_PATH=<venv>/lib/python3.13/site-packages/nvidia/cu13/lib <venv>/bin/python tools/futo/make_golden.py <model_fp32.pte> <out golden.txt>

The venv (scratch, never committed): `python3 -m venv --system-site-packages venv; venv/bin/pip install torch (CPU wheel from download.pytorch.org/whl/cpu), executorch-1.6.0 --no-deps, nvidia-cuda-runtime`
(the ExecuTorch extension wants libcudart.so.13 at load time only). The outputs are "Model Outputs" of the weights under the FUTO Model Weights License: a few of them are kept as test data, they train nothing.
Cases: the model card's own swipe ("computer", raw points and the resampled path), four made-up smooth paths on the QWERTY centres, one made-up path on shifted key centres (a layout the model never saw).
"""
import sys

import numpy as np
import torch
from executorch.runtime import Runtime

QWERTY = {
    "a": (0.10, 0.500), "b": (0.60, 0.833), "c": (0.40, 0.833), "d": (0.30, 0.500), "e": (0.25, 0.167), "f": (0.40, 0.500), "g": (0.50, 0.500), "h": (0.60, 0.500), "i": (0.75, 0.167),
    "j": (0.70, 0.500), "k": (0.80, 0.500), "l": (0.90, 0.500), "m": (0.80, 0.833), "n": (0.70, 0.833), "o": (0.85, 0.167), "p": (0.95, 0.167), "q": (0.05, 0.167), "r": (0.35, 0.167),
    "s": (0.20, 0.500), "t": (0.45, 0.167), "u": (0.65, 0.167), "v": (0.50, 0.833), "w": (0.15, 0.167), "x": (0.30, 0.833), "y": (0.55, 0.167), "z": (0.20, 0.833)}
LETTERS = sorted(QWERTY)
PX = [0.4141, 0.4478, 0.5, 0.5741, 0.6599, 0.7256, 0.7744, 0.8098, 0.8485, 0.867, 0.8737, 0.8653, 0.8418, 0.8182, 0.8098, 0.7963, 0.7946, 0.8081, 0.8418, 0.8704, 0.9057, 0.9259, 0.9545, 0.9697, 0.968,
      0.9529, 0.9141, 0.8468, 0.7811, 0.7273, 0.6869, 0.6616, 0.6582, 0.6431, 0.6061, 0.5572, 0.5067, 0.4663, 0.4495, 0.4461, 0.4411, 0.4192, 0.3872, 0.362, 0.3283, 0.2795, 0.2391, 0.2323, 0.2407, 0.2593, 0.2879,
      0.3249, 0.3468, 0.3569]
PY = [0.8991, 0.858, 0.7876, 0.6702, 0.5352, 0.4237, 0.3357, 0.2653, 0.1655, 0.142, 0.142, 0.2183, 0.3709, 0.588, 0.7347, 0.8462, 0.8697, 0.811, 0.6115, 0.4707, 0.3122, 0.2066, 0.1303, 0.1068, 0.1068, 0.1068,
      0.1185, 0.1596, 0.1772, 0.1772, 0.1772, 0.189, 0.189, 0.189, 0.1831, 0.189, 0.189, 0.189, 0.189, 0.189, 0.1831, 0.1831, 0.1831, 0.1831, 0.1831, 0.1948, 0.189, 0.1948, 0.189, 0.189, 0.189, 0.1831, 0.1831, 0.1831]
PT = [0.0, 100, 149, 197, 246, 297, 348, 399, 449, 498, 548, 598, 648, 698, 749, 799, 849, 949, 999, 1047, 1100, 1152, 1197, 1248, 1314, 1364, 1414, 1465, 1515, 1565, 1614, 1666, 1715, 1851, 1898, 1951, 1998,
      2049, 2097, 2165, 2231, 2279, 2331, 2382, 2431, 2481, 2532, 2584, 2649, 2700, 2751, 2798, 2848, 2899]


def resample(px, py, pt, T=64):
    x, y, t = map(np.asarray, (px, py, pt))
    t = t - t[0]
    if t[-1] > 1e-3:
        n60 = max(2, round(t[-1] / (1000.0 / 60.0)) + 1)
        tt = np.linspace(0.0, t[-1], n60)
        x, y = np.interp(tt, t, x), np.interp(tt, t, y)
    idx = np.linspace(0, len(x) - 1, T)
    return np.stack([np.interp(idx, np.arange(len(x)), x), np.interp(idx, np.arange(len(y)), y)], axis=0).astype(np.float32)


def smooth_path(rng):
    n = int(rng.integers(3, 8)); pts = rng.uniform(0.02, 0.98, size=(n, 2)); t = np.cumsum(rng.uniform(80, 300, size=n)); t -= t[0]
    tt = np.linspace(0, t[-1], 80); x = np.interp(tt, t, pts[:, 0]); y = np.interp(tt, t, pts[:, 1])
    k = np.ones(5) / 5
    return np.convolve(np.pad(x, 2, mode='edge'), k, 'valid'), np.convolve(np.pad(y, 2, mode='edge'), k, 'valid'), tt


def main():
    enc = Runtime.get().load_program(sys.argv[1]).load_method('forward')
    def run(xy, keys):
        k = torch.zeros(1, 64, 2); m = torch.zeros(1, 64, dtype=torch.bool)
        k[0, :len(keys)] = torch.from_numpy(keys); m[0, :len(keys)] = True
        le, co, lam = enc.execute((torch.from_numpy(xy[None]), k, m))
        le = le.numpy()[0]
        return np.concatenate([le[:, :len(keys)], le[:, 64:65]], axis=1), co.numpy()[0], lam.numpy()[0, :, 0]
    qk = np.array([QWERTY[c] for c in LETTERS], dtype=np.float32)
    rng = np.random.default_rng(46)
    cases = [('computer', qk, resample(PX, PY, PT), (PT, PX, PY))]
    for i in range(4):
        x, y, t = smooth_path(rng); cases.append(('smooth%d' % i, qk, resample(x, y, t), None))
    shifted = np.clip(qk + rng.uniform(-0.04, 0.04, size=qk.shape), 0.0, 1.0).astype(np.float32)
    x, y, t = smooth_path(rng); cases.append(('shifted-keys', shifted, resample(x, y, t), None))
    with open(sys.argv[2], 'w') as f:
        f.write('# R46 golden vectors: the official FUTO Swipe encoder run by the real ExecuTorch 1.6 runtime (tools/futo/make_golden.py). Test data only.\n')
        for name, keys, xy, raw in cases:
            em, co, lam = run(xy, keys)
            f.write('case %s\n' % name)
            def put(tag, a):
                a = np.asarray(a, dtype=np.float32).reshape(-1)
                f.write('%s %d %s\n' % (tag, len(a), ' '.join('%.7g' % v for v in a)))
            if raw:
                put('raw_t', raw[0]); put('raw_x', raw[1]); put('raw_y', raw[2])
            put('xy', xy); put('keys', keys); put('em', em); put('lam', lam)
            if name == 'computer':
                put('coef', co)
            f.write('end\n')
    print('wrote', sys.argv[2], len(cases), 'cases')


if __name__ == '__main__':
    main()
