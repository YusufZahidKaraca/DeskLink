from history import History
from tempfile import TemporaryDirectory
from pathlib import Path

with TemporaryDirectory() as temp:
    path=Path(temp)/'history.json'
    h=History(path)
    for i in range(52):
        h.record(str(i),'same.bin',i,'Sent','Awaiting approval')
    assert len(h.rows)==50
    h.acknowledge(dict(id='50',name='same.bin',status='Saved'))
    h.acknowledge(dict(id='51',name='same.bin',status='Declined'))
    assert h.rows[0]['status']=='Declined' and h.rows[1]['status']=='Saved'
    h.record('51','same.bin',51,'Received','Saved')
    assert History(path).rows[0]['direction']=='Received'
    assert History(path).rows[3]['status']=='Unconfirmed'
    h.rows.clear()
    h.persist()
    assert History(path).rows==[]
print('History persistence, direction, limits, receipts, duplicate names and clearing passed')
