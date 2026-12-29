#!/usr/bin/env python3
"""Convert a /summon block_display command (decomposed transformations) into
the row-major matrix JSON used by the composite model blocks."""
import json
import re
import sys

import numpy as np


class Parser:
    def __init__(self, text):
        self.text = text
        self.pos = 0

    def skip(self):
        while self.pos < len(self.text) and self.text[self.pos] in ' \t\r\n,':
            self.pos += 1

    def peek(self):
        self.skip()
        return self.text[self.pos] if self.pos < len(self.text) else ''

    def value(self):
        c = self.peek()
        if c == '{':
            return self.compound()
        if c == '[':
            return self.list()
        if c == '"':
            return self.string()
        return self.scalar()

    def compound(self):
        self.pos += 1
        out = {}
        while self.peek() != '}':
            key = self.key()
            assert self.peek() == ':', self.text[self.pos:self.pos + 20]
            self.pos += 1
            out[key] = self.value()
        self.pos += 1
        return out

    def list(self):
        self.pos += 1
        out = []
        while self.peek() != ']':
            out.append(self.value())
        self.pos += 1
        return out

    def string(self):
        m = re.compile(r'"((?:[^"\\]|\\.)*)"').match(self.text, self.pos)
        self.pos = m.end()
        return m.group(1)

    def key(self):
        self.skip()
        if self.text[self.pos] == '"':
            return self.string()
        m = re.compile(r'[A-Za-z0-9_\-.+]+').match(self.text, self.pos)
        self.pos = m.end()
        return m.group(0)

    def scalar(self):
        m = re.compile(r'[-+]?[0-9.eE]+[fFdDbBlLsS]?|true|false').match(self.text, self.pos)
        self.pos = m.end()
        token = m.group(0)
        if token in ('true', 'false'):
            return token == 'true'
        if token[-1] in 'fFdDbBlLsS':
            token = token[:-1]
        return float(token)


def quat_matrix(q):
    x, y, z, w = q
    return np.array([
        [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 0],
        [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w), 0],
        [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y), 0],
        [0, 0, 0, 1],
    ], dtype=np.float64)


def transform_matrix(tf):
    t = np.eye(4)
    t[:3, 3] = tf.get('translation', [0, 0, 0])
    s = np.diag(list(tf.get('scale', [1, 1, 1])) + [1.0])
    left = quat_matrix(tf.get('left_rotation', [0, 0, 0, 1]))
    right = quat_matrix(tf.get('right_rotation', [0, 0, 0, 1]))
    return t @ left @ s @ right


CUBE = np.array([[x, y, z, 1] for x in (0, 1) for y in (0, 1) for z in (0, 1)], dtype=np.float64)


def main(source, target):
    text = open(source, encoding='utf-8').read().strip()
    text = text[text.index('{'):]
    root = Parser(text).value()
    root_m = transform_matrix(root.get('transformation', {}))
    blocks = []
    lo = np.full(3, np.inf)
    hi = np.full(3, -np.inf)
    for passenger in root.get('Passengers', []):
        assert passenger['id'] == 'minecraft:block_display', passenger['id']
        m = root_m @ transform_matrix(passenger['transformation'])
        corners = (CUBE @ m.T)[:, :3]
        lo = np.minimum(lo, corners.min(axis=0))
        hi = np.maximum(hi, corners.max(axis=0))
        blocks.append({'state': passenger['block_state'], 'matrix': [round(v, 9) for v in m.flatten()]})
    with open(target, 'w', encoding='utf-8') as out:
        json.dump({'blocks': blocks}, out, separators=(',', ':'))
    center = (lo + hi) / 2
    print(f'{source}: {len(blocks)} blocks')
    print(f'  bounds min={lo} max={hi}')
    print(f'  suggested centering offset: x={0.5 - center[0]:.6f} y={-lo[1]:.6f} z={0.5 - center[2]:.6f}')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
