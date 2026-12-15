"""Bounded single-file transfers. Only the receiver chooses where data is saved."""
import base64
import hashlib
import os
from pathlib import Path
import secrets

LIMIT = 8 * 1024 * 1024
BLOCK = 12288


def packets(name, data):
    if len(data) > LIMIT:
        raise ValueError('File exceeds 8 MiB')
    yield dict(type='begin', name=Path(name).name[:128], size=len(data))
    for offset in range(0, len(data), BLOCK):
        yield dict(type='chunk', data=base64.b64encode(data[offset:offset+BLOCK]).decode())
    yield dict(type='end', sha=hashlib.sha256(data).hexdigest())


class Incoming:
    def __init__(self):
        self.data = None

    def push(self, event):
        kind = event['type']
        if kind == 'begin':
            self.name = Path(str(event['name'])).name[:128].strip('. ')
            self.size = int(event['size'])
            if not self.name or not self.name.isprintable() or not 0 <= self.size <= LIMIT:
                raise ValueError('Invalid file')
            self.data = bytearray()
        elif self.data is None:
            raise ValueError('Missing header')
        elif kind == 'chunk':
            block = base64.b64decode(event['data'], validate=True)
            if not block or len(block) > BLOCK or len(self.data) + len(block) > self.size:
                raise ValueError('Invalid chunk')
            self.data.extend(block)
        elif kind == 'end':
            data, self.data = self.data, None
            if len(data) != self.size or hashlib.sha256(data).hexdigest() != event['sha']:
                raise ValueError('File integrity check failed')
            return self.name, data
        else:
            raise ValueError('Invalid message')


def save(folder, name, data):
    folder.mkdir(mode=0o700, parents=True, exist_ok=True)
    target = folder / Path(name).name
    if target.exists():
        target = folder / (secrets.token_hex(3) + '-' + target.name)
    with target.open('xb') as out:
        try:
            os.fchmod(out.fileno(), 0o600)
            out.write(data)
            out.flush()
        except OSError:
            target.unlink(missing_ok=True)
            raise
    return target
