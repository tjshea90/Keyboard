"""R46: golden vectors for the Kotlin decoder (FutoDecoderGoldenTest), made by the REAL ExecuTorch runtime running the official encoder and then the official decoder (`magic_macaw`).

    LD_LIBRARY_PATH=<venv>/lib/python3.13/site-packages/nvidia/cu13/lib <venv>/bin/python tools/futo/make_golden_decoder.py <enc model_fp32.pte> <dec model_fp32.pte> <out golden_decoder.txt>

Cases: the model card's own swipe, four made-up smooth paths (the decoder's input is what the encoder makes of them: 27 log-emissions, 64 coefficients, lambda), and two inputs of plain noise
(every code path of the decoder with numbers far from anything the encoder produces). The outputs are "Model Outputs" of the weights under the FUTO Model Weights License: a few of them are kept
as test data, they train nothing.
"""
import sys

import numpy as np
import torch
from executorch.runtime import Runtime

import make_golden as g


def main():
    enc = Runtime.get().load_program(sys.argv[1]).load_method('forward')
    dec = Runtime.get().load_program(sys.argv[2]).load_method('forward')
    qk = np.array([g.QWERTY[c] for c in g.LETTERS], dtype=np.float32)
    keys = torch.zeros(1, 64, 2); mask = torch.zeros(1, 64, dtype=torch.bool)
    keys[0, :26] = torch.from_numpy(qk); mask[0, :26] = True

    def encoder_output(xy):
        le, co, lam = enc.execute((torch.from_numpy(xy[None]), keys, mask))
        le = le.numpy()[0]; co = co.numpy()[0]; lam = lam.numpy()[0, :, 0]
        e27 = np.concatenate([le[:, :26], le[:, 64:65]], axis=1)
        return np.concatenate([e27, co, lam[:, None]], axis=1).astype(np.float32)      # [32, 27 + 64 + 1]

    rng = np.random.default_rng(461)
    cases = [('computer', encoder_output(g.resample(g.PX, g.PY, g.PT)))]
    for i in range(4):
        x, y, t = g.smooth_path(rng); cases.append(('smooth%d' % i, encoder_output(g.resample(x, y, t))))
    cases.append(('noise1', rng.normal(0, 1, size=(32, 92)).astype(np.float32)))
    cases.append(('noise5', rng.normal(0, 5, size=(32, 92)).astype(np.float32)))
    with open(sys.argv[3], 'w') as f:
        f.write('# R46 golden vectors: the official FUTO Swipe decoder run by the real ExecuTorch 1.6 runtime (tools/futo/make_golden_decoder.py). Test data only.\n')
        for name, x in cases:
            (y,) = dec.execute((torch.from_numpy(x[None]),))
            y = y.numpy()[0]
            f.write('case %s\n' % name)
            for tag, a in (('x', x), ('y', y)):
                a = np.asarray(a, dtype=np.float32).reshape(-1)
                f.write('%s %d %s\n' % (tag, len(a), ' '.join('%.7g' % v for v in a)))
            f.write('end\n')
    print('wrote', sys.argv[3], len(cases), 'cases')


if __name__ == '__main__':
    main()
