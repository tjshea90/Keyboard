"""R46 lab: what does FUTO's DECODER (magic_macaw) add on top of the encoder, on the same swipes the Kotlin lab (R46NetLab) uses?

    LD_LIBRARY_PATH=<venv>/lib/python3.13/site-packages/nvidia/cu13/lib <venv>/bin/python tools/futo/decoder_lab.py \
        <enc model_fp32.pte> <dec model_fp32.pte> core/build/r46-rows-<slice>-c40-nall.bin core/build/r46-keys.txt <out emissions.bin>

Reads the swipe paths (the encoder's 2 x 64 input, letter-box frame) from the lab's row cache, runs the REAL ExecuTorch runtime on the encoder and then on the decoder, and writes the decoder's log-emissions
(32 x 27 per swipe, big-endian float32, same row order as the cache) for the Kotlin lab to score the candidate words with. The encoder-only emissions (runtime) are written next to it (`.enc`) so the Kotlin
network can be compared with the runtime on thousands of real swipes.

Input contract of the decoder, as the model card / metadata state it (input_dim 92 = 27 + 64 + 1): per frame the 27 log-emissions (26 letters, then blank), the 64 coefficients, then lambda (the gate
probability). Output: 27 log-probabilities per frame, used as emissions. Test data only: the outputs are Model Outputs of the weights (licence 1.0): they are looked at, never used to train anything.
"""
import struct
import sys

import numpy as np
import torch
from executorch.runtime import Runtime


def read_rows(path):
    """The lab's row cache (Java DataOutputStream, big-endian): only the paths are needed here."""
    f = open(path, 'rb')

    def i32():
        return struct.unpack('>i', f.read(4))[0]

    def fl():
        n = i32()
        return np.frombuffer(f.read(4 * n), dtype='>f4').astype(np.float32)

    def utf():
        n = struct.unpack('>H', f.read(2))[0]
        return f.read(n)                        # raw: Java's modified UTF-8 writes the key string's NUL characters as C0 80

    assert i32() == 0x52343602, 'cache from another version of the lab'
    n = i32()
    out = []
    for _ in range(n):
        fl()                                    # score
        m = i32(); f.read(m)                    # hit (booleans)
        m = i32(); f.read(4 * m)                # len
        fl(); fl(); fl()                        # open, official, own frame
        em = fl(); xy = fl()
        utf(); utf()                            # meant, key
        if f.read(1) != b'\x00':
            utf()                               # prev
        for _ in range(i32()):
            utf()                               # candidate texts
        out.append((em, xy))
    return out


def main():
    enc_path, dec_path, rows_path, keys_path, out_path = sys.argv[1:6]
    enc = Runtime.get().load_program(enc_path).load_method('forward')
    dec = Runtime.get().load_program(dec_path).load_method('forward')
    kk = np.array([float(v) for v in open(keys_path).read().split()], dtype=np.float32).reshape(26, 2)
    keys = torch.zeros(1, 64, 2)
    mask = torch.zeros(1, 64, dtype=torch.bool)
    keys[0, :26] = torch.from_numpy(kk)
    mask[0, :26] = True
    rows = read_rows(rows_path)
    emd = np.zeros((len(rows), 32, 27), dtype='>f4')
    eme = np.zeros((len(rows), 32, 27), dtype='>f4')
    worst = 0.0
    for r, (em_kotlin, xy) in enumerate(rows):
        if xy.size != 128:
            continue
        le, co, lam = enc.execute((torch.from_numpy(xy.reshape(1, 2, 64)), keys, mask))
        le = le.numpy()[0]; co = co.numpy()[0]; lam = lam.numpy()[0, :, 0]
        e27 = np.concatenate([le[:, :26], le[:, 64:65]], axis=1)          # letters, then blank (the last class)
        eme[r] = e27
        if em_kotlin.size == 32 * 27:
            ok = e27 > -15
            worst = max(worst, float(np.abs(em_kotlin.reshape(32, 27) - e27)[ok].max()))
        x = np.concatenate([e27, co, lam[:, None]], axis=1).astype(np.float32)   # [32, 27 + 64 + 1]
        (y,) = dec.execute((torch.from_numpy(x[None]),))
        emd[r] = y.numpy()[0]
    print('swipes', len(rows), ' max |Kotlin encoder - runtime encoder| among likely log-emissions: %.2e' % worst)
    with open(out_path, 'wb') as f:
        f.write(emd.tobytes())
    with open(out_path + '.enc', 'wb') as f:
        f.write(eme.tobytes())
    print('wrote', out_path)


if __name__ == '__main__':
    main()
