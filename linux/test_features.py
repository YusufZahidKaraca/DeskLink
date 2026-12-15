import base64
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase, main
from unittest.mock import Mock, patch
from exchange import Incoming, LIMIT, packets, save
from telemetry import Media, Stats, cpu_percent, select


class Features(TestCase):
    def test_player_priority(self):
        spotify = dict(id='spotify',state='Paused',title='Old song')
        browser = dict(id='browser',state='Playing',title='Live set')
        self.assertIs(select([spotify,browser], 'spotify'),browser)
        spotify['state']='Playing'
        self.assertIs(select([spotify,browser], 'browser'),browser)
        self.assertIsNone(select([]))
        self.assertIsNone(select([dict(id='vlc',state='Stopped',title='Old')]))

    def test_media_dbus_and_controls(self):
        bus = Mock()
        bus.list_names.return_value = ['org.mpris.MediaPlayer2.firefox','org.mpris.MediaPlayer2.vlc']
        bus.get_object.side_effect=lambda name,*args,**kwargs: name
        firefox, vlc = Mock(), Mock()
        firefox.Get.return_value = 'Firefox'
        vlc.Get.return_value = 'VLC'
        firefox.GetAll.return_value = dict(PlaybackStatus='Paused',Metadata={})
        vlc.GetAll.return_value = dict(PlaybackStatus='Playing',Position=22000000,
            Metadata={'xesam:title':'Movement 1','xesam:artist':['A','B'],'mpris:length':120000000})
        media = Media()
        with patch('telemetry.dbus.SessionBus',return_value=bus), patch('telemetry.dbus.Interface',
                side_effect=lambda name,_: vlc if name.endswith('.vlc') else firefox):
            self.assertEqual(media.read(),dict(title='Movement 1',player='VLC',artist='A, B',
                duration=120,position=22,playing=True))
            self.assertTrue(media.control('next'))
            vlc.Next.assert_called_once()
            firefox.Next.assert_not_called()
            bus.list_names.return_value=[]
            self.assertFalse(media.read()['playing'])
            self.assertFalse(media.control('play'))

    def test_metrics(self):
        self.assertEqual(cpu_percent((100,10),(200,50)),60)
        self.assertEqual(cpu_percent(None,(10,5)),-1)
        with patch('telemetry.gpu',return_value=-1):
            stats=Stats().read()
            self.assertEqual(stats['gpu'],-1)
            for key in ('ram','disk'):
                self.assertTrue(0<=stats[key]<=100)
            self.assertGreater(stats['uptime'],0)

    def test_transfer(self):
        for payload in (b'',b'a',bytes(range(256))*72,b'x'*LIMIT):
            incoming=Incoming()
            for packet in packets('../demo.bin',payload):
                result=incoming.push(packet)
            self.assertEqual(result,('demo.bin',payload))
        with self.assertRaises(ValueError):
            next(packets('big',b'z'*(LIMIT+1)))

    def test_bad_frames(self):
        receiver=Incoming()
        with self.assertRaises(ValueError):
            receiver.push(dict(type='begin',name='x',size=LIMIT+1))
        receiver.push(dict(type='begin',name='x',size=0))
        with self.assertRaises(ValueError):
            receiver.push(dict(type='chunk',data=base64.b64encode(b'x')))
        with self.assertRaises(ValueError):
            receiver.push(dict(type='end',sha='wrong'))

    def test_no_overwrite(self):
        with TemporaryDirectory() as tmp:
            root=Path(tmp)
            first=save(root,'../test.txt',b'first')
            second=save(root,'test.txt',b'second')
            self.assertEqual(first.parent,root)
            self.assertEqual(first.read_bytes(),b'first')
            self.assertEqual(second.read_bytes(),b'second')
            self.assertEqual(second.stat().st_mode&0o777,0o600)


if __name__=='__main__':
    main()
