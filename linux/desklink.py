#!/usr/bin/env python3
"""Single-session Android remote for Linux. No arbitrary commands."""
import hashlib
import hmac
import ipaddress
import json
import os
import secrets
import socket
import subprocess
import time
import dbus
from dbus.mainloop.glib import DBusGMainLoop
from gi.repository import GLib

KEYS = {'play': 164, 'previous': 165, 'next': 163, 'mute': 113,
        'louder': 115, 'quieter': 114, 'forward': 106, 'back': 105}
PORTAL = 'org.freedesktop.portal.'
EMPTY = dbus.Dictionary({}, signature='sv')


def sign(key, data):
    return hmac.new(key, data, hashlib.sha256).hexdigest().encode()


class Receiver:
    def __init__(self, key):
        self.key = key
        self.seq = -1
        self.peer = None

    def parse(self, packet, peer):
        if self.peer and self.peer != peer:
            return
        tag, _, payload = packet.partition(b' ')
        if not hmac.compare_digest(tag, sign(self.key, payload)):
            return
        try:
            seq, command, x, y = payload.decode('ascii').split()
            seq, x, y = int(seq), int(x), int(y)
        except ValueError:
            return
        if seq <= self.seq or max(abs(x), abs(y)) > 500:
            return
        if command not in (*KEYS, 'move', 'scroll', 'left', 'right', 'ping', 'bye'):
            return
        if not self.peer and command != 'ping':
            return
        self.peer, self.seq = peer, seq
        return command, x, y


class Desktop:
    def __init__(self):
        DBusGMainLoop(set_as_default=True)
        self.bus = dbus.SessionBus()
        obj = self.bus.get_object(PORTAL+'Desktop', '/org/freedesktop/portal/desktop')
        self.api = dbus.Interface(obj, PORTAL+'RemoteDesktop')
        self.loop = GLib.MainLoop()
        self.path = dbus.ObjectPath(self.request('CreateSession',
            session_handle_token='desk'+secrets.token_hex(8))['session_handle'])
        self.request('SelectDevices', self.path, types=dbus.UInt32(3))
        result = self.request('Start', self.path, '')
        if int(result.get('devices', 0)) & 3 != 3:
            raise SystemExit('Allow both keyboard and pointer access.')
        self.bus.add_signal_receiver(lambda *_: self.loop.quit(), 'Closed',
            PORTAL+'Session', path=self.path)

    def request(self, method, *args, **options):
        token = 'req'+secrets.token_hex(8)
        sender = self.bus.get_unique_name()[1:].replace('.', '_')
        path = '/org/freedesktop/portal/desktop/request/'+sender+'/'+token
        result = []
        def response(code, values):
            result.extend([code, values])
            self.loop.quit()
        listener = self.bus.add_signal_receiver(response, 'Response', PORTAL+'Request', path=path)
        options['handle_token'] = token
        getattr(self.api, method)(*args, dbus.Dictionary(options, signature='sv'))
        self.loop.run()
        listener.remove()
        if not result or result[0]:
            raise SystemExit('Desktop permission declined or unsupported.')
        return result[1]

    def dispatch(self, command, x, y):
        args = (self.path, EMPTY)
        if command in KEYS:
            for state in (1, 0):
                self.api.NotifyKeyboardKeycode(*args, KEYS[command], state)
        elif command in ('left', 'right'):
            for state in (1, 0):
                self.api.NotifyPointerButton(*args, 272 if command == 'left' else 273, state)
        elif command == 'move':
            self.api.NotifyPointerMotion(*args, float(x), float(y))
        elif command == 'scroll':
            self.api.NotifyPointerAxisDiscrete(*args, 0, 1 if y > 0 else -1)


def main():
    addresses = json.loads(subprocess.check_output(['ip', '-j', '-4', 'addr']))
    choices = [a['local'] for interface in addresses
               if interface['ifname'].startswith(('wl', 'en', 'eth'))
               for a in interface['addr_info'] if a['scope'] == 'global'
               and ipaddress.ip_address(a['local']).is_private]
    if not choices:
        raise SystemExit('Connect to a private LAN first.')
    ip = os.getenv('DESKLINK_IP', choices[0])
    if ip not in choices:
        raise SystemExit('Choose a local private Wi-Fi or Ethernet address.')
    desktop = Desktop()
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.bind((ip, int(os.getenv("DESKLINK_PORT", "57483"))))
    sock.setblocking(False)
    key = secrets.token_bytes(32)
    receiver = Receiver(key)
    code = json.dumps(dict(desk=1, ip=ip, port=sock.getsockname()[1], key=key.hex()),
                      separators=(',', ':'))
    print('Scan in DeskLink within 2 minutes. Keep this QR code private. Ctrl+C stops sharing.')
    subprocess.run(['qrencode', '-t', 'ANSIUTF8'], input=code.encode(), check=True)
    deadline = time.monotonic()+120

    def read(*_):
        nonlocal deadline
        packet, peer = sock.recvfrom(512)
        first = receiver.peer is None
        event = receiver.parse(packet, peer)
        if event:
            if first:
                print('Paired. Close this terminal to disconnect.')
            deadline = time.monotonic()+15
            if event[0] == 'bye':
                desktop.loop.quit()
            elif event[0] == 'ping':
                sock.sendto(sign(key, ('ack '+str(receiver.seq)).encode()), peer)
            else:
                try:
                    desktop.dispatch(*event)
                except dbus.DBusException:
                    print('Desktop access ended.')
                    desktop.loop.quit()
        return True

    def tick():
        if time.monotonic() >= deadline:
            desktop.loop.quit()
            return False
        return True
    GLib.io_add_watch(sock.fileno(), GLib.PRIORITY_DEFAULT, GLib.IO_IN, read)
    GLib.timeout_add_seconds(1, tick)
    try:
        desktop.loop.run()
    except KeyboardInterrupt:
        pass
    finally:
        sock.close()


if __name__ == '__main__':
    main()
