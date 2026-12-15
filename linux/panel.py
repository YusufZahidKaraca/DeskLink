"""DeskLink's adaptive GTK workspace."""
import time
from gi.repository import Gtk, Gdk, GLib, Pango
from history import History

CSS=b"""
window {background:#101214;color:#f6f7f9;}
label {font-size:14px;}
.title {font-size:28px;font-weight:800;letter-spacing:-1px;}
.heading {font-weight:700;font-size:18px;letter-spacing:-0.4px;}
.song {font-size:22px;font-weight:750;}
.hint {color:#b8bec7;font-size:13px;}
.status {color:#c4fa71;font-size:16px;font-weight:700;}
.lime {color:#c4fa71;}
.sky {color:#89caff;}
.panel {background:#1c1f22;border:1px solid #303337;border-radius:19px;padding:20px;}
.hero {background:linear-gradient(120deg,#222b22,#1a211f);border:1px solid #384735;}
button {background:#2b2e32;color:#f7f7fa;border:none;box-shadow:none;border-radius:12px;padding:11px 13px;font-weight:600;}
button:hover {background:#3b4046;}
button:disabled {opacity:.55;}
button.primary,button.primary:hover {background:#c4fa71;color:#111315;}
button.tile {padding:16px 6px;}
button.tile label {font-size:13px;}
button.filter {background:transparent;color:#b6bdc5;padding:8px 11px;}
button.filter:checked {background:#38412e;color:#c4fa71;}
button.filter label {font-size:13px;}
dropdown button {background:#292d31;}
popover contents {background:#222629;color:white;}
scrollbar slider {min-width:8px;min-height:8px;}
progressbar progress {min-width:2px;}
progressbar trough,progressbar progress {min-height:11px;border-radius:8px;border:none;box-shadow:none;}
progressbar trough {background:#3b4046;}
progressbar progress {background:#c4fa71;}
progressbar.ram progress {background:#85c6ff;}
progressbar.gpu progress {background:#c59aff;}
progressbar.disk progress {background:#ffb279;}
progressbar.timeline trough,progressbar.timeline progress {min-height:5px;}
.file {padding:11px 0;border-top:1px solid #35383e;}
.compact .panel {padding:14px;}
.compact button {padding:9px 7px;}
.compact .title {font-size:23px;}
"""

V=Gtk.Orientation.VERTICAL
H=Gtk.Orientation.HORIZONTAL


def box(parent,spacing=12,vertical=True,style=None):
    obj=Gtk.Box(orientation=V if vertical else H,spacing=spacing)
    if style:
        obj.add_css_class(style)
    parent.append(obj)
    return obj


def label(parent,text,style='hint',expand=False):
    obj=Gtk.Label(label=text,xalign=0,hexpand=expand)
    obj.set_ellipsize(Pango.EllipsizeMode.END)
    obj.set_max_width_chars(45)
    obj.add_css_class(style)
    parent.append(obj)
    return obj


def icon(parent,name,size=20,style='lime'):
    obj=Gtk.Image.new_from_icon_name(name+'-symbolic')
    obj.set_pixel_size(size)
    obj.add_css_class(style)
    parent.append(obj)
    return obj


def button(parent,name,callback,glyph=None,vertical=False):
    b=Gtk.Button()
    if glyph:
        inner=Gtk.Box(orientation=V if vertical else H,spacing=8,halign=Gtk.Align.CENTER)
        icon(inner,glyph,24 if vertical else 18)
        if name:
            inner.append(Gtk.Label(label=name))
        b.set_child(inner)
    else:
        b.set_label(name)
    b.connect('clicked',callback)
    parent.append(b)
    return b


def clear(container):
    while container.get_first_child():
        container.remove(container.get_first_child())


def show_history(app):
    clear(app.entries)
    rows=[r for r in app.log.rows if app.direction=='All' or r['direction']==app.direction]
    if not rows:
        empty=box(app.entries,8)
        empty.set_margin_top(18)
        empty.set_margin_bottom(18)
        icon(empty,'document-open-recent',30,'hint')
        caption=label(empty,'No transfers yet' if app.direction=='All' else 'No '+app.direction.lower()+' files yet')
        caption.set_xalign(.5)
        if app.direction=='All':
            send=button(empty,'Send a file',app.pick_file,'mail-send')
            send.set_halign(Gtk.Align.CENTER)
    for item in rows:
        row=box(app.entries,12,False,'file')
        sent=item['direction']=='Sent'
        icon(row,'go-up' if sent else 'go-down',21,'sky' if sent else 'lime')
        info=box(row,3)
        info.set_hexpand(True)
        name=label(info,item['name'],'filename',True)
        name.set_tooltip_text(item['name'])
        name.set_ellipsize(Pango.EllipsizeMode.MIDDLE)
        date=time.strftime('%d %b, %H:%M',time.localtime(item['time']))
        label(info,f"{item['direction']}   ·   {GLib.format_size(item['size'])}   ·   {date}")
        label(row,item['status'],'lime' if item['status']=='Saved' else 'hint')


def build(app,root_path,shortcut):
    css=Gtk.CssProvider()
    css.load_from_data(CSS)
    Gtk.StyleContext.add_provider_for_display(Gdk.Display.get_default(),css,800)
    app.log=History()
    app.direction='All'
    scroll=Gtk.ScrolledWindow()
    scroll.set_policy(Gtk.PolicyType.NEVER,Gtk.PolicyType.AUTOMATIC)
    app.win.set_child(scroll)
    outer=Gtk.Box(orientation=V,spacing=19)
    scroll.set_child(outer)
    header=box(outer,8,False)
    image=Gtk.Image.new_from_file(str(root_path.parent/'art'/'desklink.svg'))
    image.set_pixel_size(42)
    header.append(image)
    label(header,'DeskLink','title',True)
    bt=Gtk.Image.new_from_file(str(root_path.parent/'art'/'bluetooth.svg'))
    bt.set_pixel_size(21)
    header.append(bt)
    app.battery=label(header,'Bluetooth')
    root=box(outer,18,False)
    rail=box(root,16)
    rail.set_valign(Gtk.Align.START)
    rail.set_hexpand(False)
    sidebar=box(rail,14,True,'panel')
    label(sidebar,'Your phone','heading')
    app.picker=Gtk.DropDown()
    factory=Gtk.SignalListItemFactory()
    def setup(_,item):
        name=Gtk.Label(xalign=0,ellipsize=Pango.EllipsizeMode.END)
        name.set_max_width_chars(19)
        item.set_child(name)
    factory.connect('setup',setup)
    factory.connect('bind',lambda _,item:item.get_child().set_text(item.get_item().get_string()))
    app.picker.set_factory(factory)
    sidebar.append(app.picker)
    app.status=label(sidebar,'Bluetooth','status')
    app.detail=label(sidebar,'')
    app.detail.set_max_width_chars(29)
    app.detail.set_ellipsize(Pango.EllipsizeMode.NONE)
    app.detail.set_wrap(True)
    app.action=button(sidebar,'Connect',app.toggle)
    app.action.add_css_class('primary')
    pair=box(sidebar,8,False)
    button(pair,'Pair phone',app.settings,'list-add').set_hexpand(True)
    button(pair,'',app.refresh,'view-refresh').set_tooltip_text('Refresh paired devices')
    button(sidebar,'Find phone',lambda *_:app.send_event({'type':'ring'}),'audio-volume-high')
    app.notice=label(sidebar,'Files stay on your devices.')
    app.notice.set_ellipsize(Pango.EllipsizeMode.NONE)
    app.notice.set_wrap(True)
    app.notice.set_max_width_chars(29)
    main=box(root,16)
    main.set_hexpand(True)
    top=box(main,16,False)
    player=box(top,14,True,'panel')
    player.add_css_class('hero')
    now=box(player,9,False)
    icon(now,'audio-x-generic',22)
    app.player=label(now,'Now playing','status',True)
    app.track=label(player,'Nothing playing','song')
    app.track.set_wrap(True)
    app.track.set_lines(2)
    app.track.set_vexpand(True)
    app.timeline=Gtk.ProgressBar()
    app.timeline.add_css_class('timeline')
    player.append(app.timeline)
    controls=box(player,8,False)
    button(controls,'',lambda *_:app.control('previous'),'media-skip-backward').set_tooltip_text('Previous')
    app.play=button(controls,'Play',lambda *_:app.control('play'))
    app.play.add_css_class('primary')
    app.play.set_hexpand(True)
    button(controls,'',lambda *_:app.control('next'),'media-skip-forward').set_tooltip_text('Next')
    panel=box(top,13,True,'panel')
    label(panel,'System monitor','heading')
    app.metrics={}
    for key in ('cpu','ram','gpu','disk'):
        row=box(panel,9,False)
        label(row,key.upper()).set_width_chars(4)
        bar=Gtk.ProgressBar(hexpand=True,valign=Gtk.Align.CENTER)
        bar.add_css_class(key)
        row.append(bar)
        value=label(row,'—')
        value.set_width_chars(10)
        value.set_xalign(1)
        app.metrics[key]=(bar,value)
    app.speed=label(panel,'Reading counters…')
    app.speed.set_wrap(True)
    app.speed.set_lines(2)
    tools=box(rail,10)
    pairs=[box(tools,9,False) for _ in range(2)]
    for pair_row in pairs:
        pair_row.set_homogeneous(True)
    index=0
    for text,glyph,action in [('Send file','mail-send',app.pick_file),('Clipboard','edit-paste',app.share_clipboard),
        ('Screenshot','camera-photo',lambda *_:shortcut('capture')),
        ('Lock','system-lock-screen',lambda *_:app.ask('Lock this computer?',lambda:shortcut('lock')))]:
        button(pairs[index//2],text,action,glyph,True).add_css_class('tile')
        index+=1
    history=box(main,12,True,'panel')
    history.set_vexpand(True)
    title=box(history,10,False)
    label(title,'Transfers','heading',True)
    def erase(*_):
        def confirm():
            app.log.rows.clear()
            app.log.persist()
            show_history(app)
        app.ask('Clear transfer history? Files will stay on disk.',confirm)
    button(title,'',erase,'edit-delete').set_tooltip_text('Clear history')
    filters=box(history,5,False)
    def choose(b,name):
        if b.get_active():
            app.direction=name
            show_history(app)
    first=None
    app.entries=box(history,0)
    for name in ('All','Sent','Received'):
        toggle=Gtk.ToggleButton(label=name)
        toggle.add_css_class('filter')
        if first:
            toggle.set_group(first)
        else:
            first=toggle
        toggle.connect('toggled',choose,name)
        filters.append(toggle)
    first.set_active(True)
    state=[None]
    def resize(widget,clock):
        width=widget.get_width()
        compact=width<830
        wide=width>=1110
        margin=max(14,(width-1440)//2) if width>1480 else (14 if compact else 26)
        mode=(compact,wide,margin)
        if mode!=state[0]:
            state[0]=mode
            root.set_orientation(V if compact else H)
            rail.set_size_request(-1 if compact else (300 if wide else 252),-1)
            tools.set_orientation(H if compact and width>=530 else V)
            tools.set_homogeneous(True)
            top.set_orientation(H if wide else V)
            top.set_homogeneous(wide)
            (outer.add_css_class if compact else outer.remove_css_class)('compact')
            outer.set_margin_start(margin)
            outer.set_margin_end(margin)
            outer.set_margin_top(14 if compact else 22)
            outer.set_margin_bottom(20)
        return True
    app.win.add_tick_callback(resize)
