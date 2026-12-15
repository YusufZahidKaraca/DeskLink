#!/usr/bin/env python3
import os
import uuid
import json
from telemetry import Media, Stats, CONTROLS
from exchange import packets, Incoming, save, LIMIT
import socket
import sys
import subprocess
import threading
import time
from pathlib import Path

import dbus
import gi
gi.require_version("Gtk", "4.0")
from gi.repository import Gtk, GLib, Gio, Gdk
from desklink import Desktop, KEYS
from panel import build, show_history

ROOT = Path(__file__).resolve().parent
SAVED = Path.home()/'.config'/'desklink'/'phone'


def devices():
    bus = dbus.SystemBus()
    manager = dbus.Interface(bus.get_object('org.bluez', '/'), 'org.freedesktop.DBus.ObjectManager')
    result = {}
    for obj in manager.GetManagedObjects().values():
        d = obj.get('org.bluez.Device1')
        if d and d.get('Paired') and not d.get('Blocked'):
            if d.get('Icon') in ('audio-headset','audio-headphones','input-mouse','input-keyboard'):
                continue
            result[str(d['Address'])] = str(d.get('Alias', 'Phone'))
    return result


def parse(line):
    cmd, x, y = line.decode('ascii').split()
    x, y = int(x), int(y)
    if cmd not in (*KEYS, 'browser', 'files', 'code', 'capture', 'lock', 'music', 'left', 'right', 'move', 'scroll') or max(abs(x), abs(y)) > 500:
        raise ValueError()
    return cmd, x, y


def session(address):
    if address not in devices():
        return
    for i in range(5):
        try:
            channel = int(subprocess.check_output([str(ROOT/'channel'), address], timeout=8))
            break
        except (subprocess.SubprocessError, ValueError):
            time.sleep(2)
    else:
        print('unavailable', flush=True)
        return
    with socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM) as sock:
        sock.settimeout(40)
        sock.setsockopt(274, 4, bytes([2, 0]))  # SOL_BLUETOOTH, BT_SECURITY_MEDIUM
        sock.connect((address, channel))
        print('confirm', flush=True)
        with sock.makefile('rb') as stream:
            if stream.readline(32) != b'DESKLINK/1\n':
                return
            print('approve', flush=True)
            desktop = Desktop()
            sock.settimeout(None)
            sock.sendall(b'\x01')
            print('connected', flush=True)

            media = Media()
            def dispatch(event):
                cmd = event[0]
                if cmd in CONTROLS and media.control(cmd):
                    return False
                if cmd in SHORTCUTS:
                    shortcut(cmd)
                    return False
                try:
                    desktop.dispatch(*event)
                except dbus.DBusException:
                    desktop.loop.quit()
                return False

            def forward():
                try:
                    for line in sys.stdin.buffer:
                        if len(line) <= 32768:
                            sock.sendall(line)
                except OSError:
                    desktop.loop.quit()

            threading.Thread(target=forward, daemon=True).start()

            def listen():
                try:
                    while True:
                        line = stream.readline(32769)
                        if not line or not line.endswith(b'\n'):
                            break
                        if line.startswith(b'{'):
                            event = json.loads(line)
                            if event.get('type') in ('begin','chunk','end','clip','battery','receipt'):
                                print(json.dumps(event,ensure_ascii=False),flush=True)
                        else:
                            GLib.idle_add(dispatch, parse(line))
                except (OSError, ValueError):
                    pass
                finally:
                    GLib.idle_add(desktop.loop.quit)
            threading.Thread(target=listen, daemon=True).start()
            desktop.loop.run()
            sock.shutdown(socket.SHUT_RDWR)


SHORTCUTS = {
    'browser': ['xdg-open', 'about:blank'],
    'code': ['code'], 'files': ['xdg-open', str(Path.home())],
    'capture': ['spectacle', '-r'], 'lock': ['loginctl', 'lock-session'],
    'music': ['xdg-open', str(Path.home()/'Music')]
}


def shortcut(name):
    try:
        if name == 'browser':
            browser=Gio.AppInfo.get_default_for_uri_scheme('https')
            if browser:
                return browser.launch([],None)
        subprocess.Popen(SHORTCUTS[name], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        return True
    except (OSError,GLib.Error):
        return False


class Controller(Gtk.Application):
    def __init__(self):
        super().__init__(application_id='io.desklink.Controller',flags=Gio.ApplicationFlags.NON_UNIQUE)
        self.child = None
        self.ready = False
        self.incoming = Incoming()
        self.sending = False
        self.media = Media()
        self.stats = Stats()
        self.write_lock = threading.Lock()
        self.saved = SAVED.read_text().strip() if SAVED.exists() else ''

    def do_activate(self):
        if self.get_active_window():
            self.get_active_window().present()
            return
        self.win = Gtk.ApplicationWindow(application=self,title='DeskLink')
        self.win.set_default_size(1180,790)
        self.win.connect('close-request', lambda *_: self.stop())
        build(self,ROOT,shortcut)
        self.transfer_id=None
        self.win.present()
        self.refresh()
        threading.Thread(target=self.sample,daemon=True).start()
        if self.saved in self.addresses:
            self.toggle()

    def settings(self,*_):
        subprocess.Popen(['kcmshell6','kcm_bluetooth'])

    def refresh(self,*_):
        if self.child:
            return
        try:
            names=devices()
        except dbus.DBusException:
            names={}
        self.addresses=list(names)
        self.picker.set_model(Gtk.StringList.new(list(names.values()) or ['No paired phone']))
        if self.saved in self.addresses:
            self.picker.set_selected(self.addresses.index(self.saved))
        self.action.set_sensitive(bool(names))
        self.status.set_text('Ready to connect' if names else 'Pair a phone')
        self.detail.set_text('On your phone, open DeskLink and tap Connect via Bluetooth.' if names else
                             'Pair your Android phone in Bluetooth settings, then press Refresh.')

    def stop(self):
        self.ready=False
        if self.child:
            self.child.terminate()
            self.child=None
        return False

    def toggle(self,*_):
        if self.child:
            self.stop()
            self.reset('Disconnected')
            return
        address=self.addresses[self.picker.get_selected()]
        self.picker.set_sensitive(False)
        self.action.set_label('Cancel')
        self.status.set_text('Looking for your phone…')
        self.detail.set_text('Keep Connect via Bluetooth open on the phone.')
        self.child=subprocess.Popen([sys.executable,__file__,'--session',address],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,encoding="utf-8")
        threading.Thread(target=self.monitor,args=(self.child,address),daemon=True).start()

    def monitor(self,child,address):
        for line in child.stdout:
            GLib.idle_add(self.update,child,address,line.strip())
        child.wait()
        GLib.idle_add(self.update,child,address,'ended')

    def reset(self,message):
        self.child=None
        self.ready=False
        self.battery.set_text("Bluetooth")
        self.incoming=Incoming()
        self.status.set_text(message)
        self.detail.set_text('Open Bluetooth mode on the phone, then press Connect.')
        self.action.set_label('Connect')
        self.picker.set_sensitive(True)

    def update(self,child,address,state):
        if self.child is not child:
            return False
        if state.startswith('{'):
            self.receive(json.loads(state))
            return False
        if state=='connected':
            self.ready=True
            self.status.set_text('Connected')
            self.detail.set_text('Trackpad, media and slide controls are ready.')
            self.action.set_label('Disconnect')
            SAVED.parent.mkdir(parents=True,exist_ok=True)
            SAVED.write_text(address)
            self.saved=address
        elif state=='confirm':
            self.status.set_text('Phone found')
            self.detail.set_text('Confirm this computer on your phone.')
        elif state=='approve':
            self.status.set_text('Allow desktop control')
            self.detail.set_text('Approve keyboard and pointer access in the system dialog.')
        elif state=='unavailable':
            self.reset('Phone unavailable')
        else:
            self.reset('Connection ended')
        return False


    def control(self,cmd):
        if not self.media.control(cmd):
            self.notice.set_text('No compatible player is active.')

    def sample(self):
        media=Media()
        while True:
            data=self.stats.read()
            data.update(media.read())
            data['type']='stats'
            GLib.idle_add(self.display,data)
            if self.ready and not self.sending:
                self.write_event(data,self.child)
            time.sleep(1.5)

    def display(self,data):
        self.player.set_text(data.get('player','Now playing'))
        self.track.set_text(' · '.join(filter(None,[data.get('title'),data.get('artist')])) or 'Nothing playing')
        self.play.set_label('Pause' if data.get('playing') else 'Play')
        self.timeline.set_fraction(min(1,data.get('position',0)/max(1,data.get('duration',0))))
        for key,(bar,text) in self.metrics.items():
            value=data[key]
            bar.set_fraction(max(0,min(1,value/100)))
            text.set_text(f'{value}%' if value>=0 else 'Unavailable')
        self.speed.set_text('↓ %.1f MB/s      ↑ %.1f MB/s      Uptime %dh %02dm' %
                            (data['down']/1e6,data['up']/1e6,data['uptime']//3600,data['uptime']//60%60))
        return False

    def write_event(self,event,child):
        with self.write_lock:
            if not child or child is not self.child or not self.ready:
                return False
            try:
                child.stdin.write(json.dumps(event,ensure_ascii=False)+'\n')
                child.stdin.flush()
                return True
            except (OSError,ValueError):
                return False

    def send_event(self,event):
        if not self.ready or self.sending:
            self.notice.set_text('Connect a phone and finish any active transfer first.')
            return
        threading.Thread(target=self.write_event,args=(event,self.child),daemon=True).start()

    def ask(self,text,yes,no=None):
        dialog=Gtk.MessageDialog(transient_for=self.win,modal=True,text=text,buttons=Gtk.ButtonsType.YES_NO)
        def response(widget,result):
            widget.destroy()
            if result==Gtk.ResponseType.YES:
                yes()
            elif no:
                no()
        dialog.connect('response',response)
        dialog.present()

    def share_clipboard(self,*_):
        if not self.ready:
            self.notice.set_text('Connect your phone first.')
            return
        target=self.child
        def read(clipboard,result):
            text=clipboard.read_text_finish(result)
            if not text or len(text)>4096:
                self.notice.set_text('Copy between 1 and 4096 characters first.')
            elif target is self.child:
                self.ask('Share clipboard text with your phone?',lambda:
                         self.send_event(dict(type='clip',text=text)) if target is self.child else None)
        self.win.get_clipboard().read_text_async(None,read)

    def pick_file(self,*_):
        if not self.ready or self.sending:
            self.notice.set_text('Connect a phone and finish any active transfer first.')
            return
        target=self.child
        chooser=Gtk.FileChooserNative.new('Send one file · 8 MiB max',self.win,Gtk.FileChooserAction.OPEN,'Send','Cancel')
        def chosen(widget,result):
            if result==Gtk.ResponseType.ACCEPT and target is self.child:
                path=widget.get_file().get_path()
                if path:
                    self.sending=True
                    threading.Thread(target=self.upload,args=(Path(path),target),daemon=True).start()
            widget.destroy()
        chooser.connect('response',chosen)
        chooser.show()

    def log_transfer(self,uid,name,size,direction,status):
        self.log.record(uid,name,size,direction,status)
        show_history(self)
        return False

    def upload(self,path,target):
        uid=uuid.uuid4().hex
        size=0
        try:
            if not path.is_file():
                raise ValueError()
            with path.open('rb') as source:
                data=source.read(LIMIT+1)
            size=len(data)
            GLib.idle_add(self.log_transfer,uid,path.name,size,'Sent','Sending')
            for i,event in enumerate(packets(path.name,data)):
                if i==0:
                    event['id']=uid
                if not self.write_event(event,target):
                    raise OSError()
                if i%32==0:
                    GLib.idle_add(self.notice.set_text,'Sending file…')
            GLib.idle_add(self.log_transfer,uid,path.name,size,'Sent','Awaiting approval')
            GLib.idle_add(self.notice.set_text,'Sent to phone for approval.')
        except (ValueError,OSError):
            GLib.idle_add(self.log_transfer,uid,path.name,size,'Sent','Failed')
            GLib.idle_add(self.notice.set_text,'Send failed. Limit: 8 MiB.')
        finally:
            self.sending=False

    def receive(self,event):
        kind=event.get('type')
        if kind=='battery':
            self.battery.set_text('Bluetooth  ·  Phone battery %d%%' % event['level'])
        elif kind=='receipt':
            self.log.acknowledge(event)
            show_history(self)
            self.notice.set_text('Phone response: '+str(event.get('status','Saved'))[:24])
        elif kind=='clip':
            text=str(event['text'])[:4096]
            self.ask('Copy text from the phone to your clipboard?',lambda:self.win.get_clipboard().set(text))
        elif kind in ('begin','chunk','end'):
            try:
                if kind=='begin':
                    self.transfer_id=str(event.get('id') or uuid.uuid4().hex)[:64]
                result=self.incoming.push(event)
                if result:
                    name,data=result
                    target=self.child
                    uid=self.transfer_id
                    def finish(status,local_name=name):
                        self.log_transfer(uid,local_name,len(data),'Received',status)
                        if target is self.child:
                            receipt=dict(type='receipt',name=name,id=uid,status=status)
                            threading.Thread(target=self.write_event,args=(receipt,target),daemon=True).start()
                    def accept():
                        try:
                            folder=Path(GLib.get_user_special_dir(GLib.UserDirectory.DIRECTORY_DOWNLOAD) or Path.home()/'Downloads')/'DeskLink'
                            path=save(folder,name,data)
                            finish('Saved',path.name)
                        except OSError:
                            finish('Failed')
                            self.notice.set_text('Could not save the file.')
                    self.ask(f'Save {name} ({len(data):,} bytes) in Downloads/DeskLink?',accept,lambda:finish('Declined'))
            except (KeyError,ValueError,TypeError):
                self.incoming=Incoming()
                self.notice.set_text('Invalid transfer discarded.')


if __name__=='__main__':
    if len(sys.argv)==3 and sys.argv[1]=='--session':
        session(sys.argv[2])
    else:
        Controller().run(None)
