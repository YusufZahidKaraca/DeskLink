from controller import parse, ROOT
import re
from uuid import UUID
import subprocess
service = re.search('fromString\\("([^"]+)"', (ROOT.parent/'src/io/desklink/BluetoothLink.java').read_text())[1]
data = (ROOT/'channel.c').read_text().split('bytes[] = {')[1].split('}')[0]
assert UUID(service).bytes == bytes(int(x,0) for x in data.split(','))
assert parse(b'move 21 -8\n') == ('move',21,-8)
for line in [b'other 0 0',b'move 0 -600',b'play 0',b'left a b']:
    try:
        parse(line)
    except ValueError:
        continue
    raise AssertionError(line)
assert subprocess.run([str(ROOT/'channel'),'invalid']).returncode == 1
print('Bluetooth service ID, event validation and device validation passed')
