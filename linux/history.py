"""Local metadata only. File data and clipboard contents never enter this store."""
import json
import os
import tempfile
import time
from pathlib import Path


class History:
    def __init__(self, path=None):
        self.path = path or Path.home()/'.local/share/desklink/transfers.json'
        try:
            entries = json.loads(self.path.read_text())
            self.rows = [x for x in entries if isinstance(x,dict)
                         and {'id','name','size','direction','status','time'} <= x.keys()][:50]
        except (OSError, ValueError, TypeError):
            self.rows = []
        for row in self.rows:
            if row['status'] in ('Sending','Receiving','Awaiting approval'):
                row['status'] = 'Unconfirmed'

    def persist(self):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile('w', dir=self.path.parent, delete=False) as f:
            json.dump(self.rows, f)
        os.replace(f.name,self.path)

    def record(self, uid, name, size, direction, status):
        current = next((r for r in self.rows if r['id']==uid and r['direction']==direction),None)
        if current:
            if current['status'] in ('Saved','Declined') and status=='Awaiting approval':
                return
            current.update(status=status,name=name)
        else:
            self.rows.insert(0,dict(id=uid,name=name,size=size,direction=direction,
                                    status=status,time=time.time()))
            del self.rows[50:]
        self.persist()

    def acknowledge(self, event):
        uid = event.get('id')
        for row in self.rows:
            if row['direction'] != 'Sent' or row['status'] not in ('Awaiting approval','Sending'):
                continue
            if (row['id']==uid if uid else row['name']==event.get('name')):
                status = event.get('status','Saved')
                if status in ('Saved','Declined','Failed'):
                    row['status']=status
                    self.persist()
                break
