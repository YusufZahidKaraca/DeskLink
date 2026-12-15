import socket
import subprocess
from desklink import Receiver, sign, Desktop
from unittest.mock import Mock

key = bytes.fromhex("ab"*32)
receiver = Receiver(key)
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
    s.bind(('127.0.0.1',0))
    s.settimeout(6)
    process = subprocess.Popen(['java','-cp','build/test','io.desklink.Probe',str(s.getsockname()[1])])
    for cmd in ('ping','move','play','forward','right','bye'):
        packet, peer = s.recvfrom(512)
        assert receiver.parse(packet+b'1',peer) is None
        event = receiver.parse(packet,peer)
        assert event and event[0] == cmd
        assert receiver.parse(packet,peer) is None
        if cmd == 'ping':
            s.sendto(sign(key,b'ack 1'),peer)
        if cmd == 'move':
            assert event[1:] == (21,-8)
    assert process.wait(timeout=5)==0
for data in [b'20 other 0 0',b'21 move 3000 0',b'22 ping']:
    assert receiver.parse(sign(key,data)+b' '+data,peer) is None
desktop=Desktop.__new__(Desktop)
desktop.api=Mock()
desktop.path='/session'
desktop.dispatch('right',0,0)
assert desktop.api.NotifyPointerButton.call_count == 2
desktop.dispatch('forward',0,0)
assert desktop.api.NotifyKeyboardKeycode.call_count == 2
print('PASS: Java/Python pairing, commands, rejection, mock portal')
