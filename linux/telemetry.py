"""Read public Linux counters and MPRIS sessions without collecting media files."""
import shutil
import subprocess
import time
from pathlib import Path
import dbus

PLAYER = 'org.mpris.MediaPlayer2.Player'
MPRIS = 'org.mpris.MediaPlayer2'
PATH = '/org/mpris/MediaPlayer2'
CONTROLS = {'play': 'PlayPause', 'next': 'Next', 'previous': 'Previous'}


def select(players, previous=None):
    eligible = [p for p in players if p['state'] in ('Playing', 'Paused')]
    return max(eligible, key=lambda p: (p['state'] == 'Playing', p['id'] == previous,
                                       bool(p['title'])), default=None)


class Media:
    def __init__(self):
        self.active = None

    def read(self):
        players = []
        try:
            bus = dbus.SessionBus()
            names = bus.list_names()
        except dbus.DBusException:
            return {}
        for name in sorted(names):
            if not name.startswith(MPRIS + '.'):
                continue
            try:
                obj = bus.get_object(name, PATH, introspect=False)
                props = dbus.Interface(obj, 'org.freedesktop.DBus.Properties')
                fields = props.GetAll(PLAYER, timeout=0.45)
                meta = fields.get('Metadata', {})
                who = meta.get('xesam:artist', [])
                players.append(dict(id=str(name), state=str(fields.get('PlaybackStatus', '')),
                    title=str(meta.get('xesam:title', ''))[:160],
                    artist=(', '.join(who) if isinstance(who, list) else str(who))[:120],
                    player=str(props.Get(MPRIS, 'Identity', timeout=0.45))[:64],
                    position=max(0, int(fields.get('Position', 0)) // 1000000),
                    duration=max(0, int(meta.get('mpris:length', 0)) // 1000000)))
            except (dbus.DBusException, TypeError, ValueError):
                continue
        chosen = select(players, self.active)
        self.active = chosen.pop('id') if chosen else None
        if not chosen:
            return dict(playing=False)
        chosen['playing'] = chosen.pop('state') == 'Playing'
        if not chosen['title']:
            chosen['title'] = chosen['player']
        return chosen

    def control(self, command):
        if command not in CONTROLS:
            return False
        self.read()
        if not self.active:
            return False
        try:
            proxy = dbus.SessionBus().get_object(self.active, PATH, introspect=False)
            getattr(dbus.Interface(proxy, PLAYER), CONTROLS[command])(timeout=1)
            return True
        except dbus.DBusException:
            return False


def gpu():
    for path in Path('/sys/class/drm').glob('card*/device/gpu_busy_percent'):
        try:
            return int(path.read_text())
        except (ValueError, OSError):
            pass
    if shutil.which('nvidia-smi'):
        try:
            value = subprocess.check_output(['nvidia-smi', '--query-gpu=utilization.gpu',
                '--format=csv,noheader,nounits'], timeout=1.5, stderr=subprocess.DEVNULL)
            return int(value.splitlines()[0])
        except (ValueError, OSError, subprocess.SubprocessError, IndexError):
            pass
    return -1


def cpu_percent(old, new):
    if not old or new[0] <= old[0]:
        return -1
    return max(0, min(100, round(100 * (1 - (new[1]-old[1])/(new[0]-old[0])))))


class Stats:
    def __init__(self):
        self.last = None
        self.gpu = -1
        self.gpu_at = 0

    def read(self):
        now = time.monotonic()
        ticks = list(map(int, Path('/proc/stat').read_text().splitlines()[0].split()[1:9]))
        cpu = (sum(ticks), sum(ticks[3:5]))
        mem = {row.split(':')[0]: int(row.split()[1]) for row in
               Path('/proc/meminfo').read_text().splitlines()}
        disk = shutil.disk_usage(Path.home())
        rx = tx = 0
        for line in Path('/proc/net/dev').read_text().splitlines()[2:]:
            iface, values = line.split(':')
            if iface.strip().startswith(('wl', 'en', 'eth', 'usb')):
                rx += int(values.split()[0])
                tx += int(values.split()[8])
        old, last_rx, last_tx, then = self.last or (None, rx, tx, now)
        self.last = cpu, rx, tx, now
        if now >= self.gpu_at:
            self.gpu = gpu()
            self.gpu_at = now + 5
        seconds = max(.01, now-then)
        return dict(cpu=cpu_percent(old, cpu), ram=round(100*(1-mem['MemAvailable']/mem['MemTotal'])),
                    disk=round(disk.used*100/disk.total), gpu=self.gpu,
                    up=max(0, int((tx-last_tx)/seconds)), down=max(0, int((rx-last_rx)/seconds)),
                    uptime=int(float(Path('/proc/uptime').read_text().split()[0])))
