"""Exercise the GTK dashboard on a real display without connecting a phone."""
import sys
from unittest.mock import patch
from controller import Controller, GLib, Gtk

app=Controller()
passed=False
def check():
    global passed
    if not hasattr(app,'metrics'):
        return False
    data=dict(cpu=41,ram=65,gpu=-1,disk=80,down=1000000,up=0,uptime=4200,
              title='Test track',artist='Test artist',player='Test player',playing=True,
              position=60,duration=120)
    app.display(data)
    print("Widget readings:",app.metrics["ram"][0].get_fraction(), app.metrics["gpu"][1].get_text(), app.timeline.get_fraction(),app.play.get_label(),app.win.get_width())
    passed=(app.metrics['ram'][0].get_fraction()==.65 and
            app.metrics['gpu'][1].get_text()=='Unavailable' and
            app.timeline.get_fraction()==.5 and app.play.get_label()=='Pause' and
            app.win.get_width()>0)
    app.quit()
    return False

def first_frame(widget, clock):
    GLib.idle_add(check)
    return False

with patch('controller.devices',return_value={}),patch.object(Controller,'sample',return_value=None):
    app.connect_after("activate",lambda app: app.win.add_tick_callback(first_frame))
    GLib.timeout_add_seconds(9,app.quit)
    app.run(None)
assert passed
print('GTK window, progress bars, unavailable GPU, media timeline passed')
