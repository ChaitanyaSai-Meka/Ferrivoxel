import csv,importlib.util,pathlib,tempfile
spec=importlib.util.spec_from_file_location('compare',pathlib.Path(__file__).with_name('compare-frames.py'))
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
with tempfile.TemporaryDirectory() as d:
    p=pathlib.Path(d)/'frames.csv'
    with p.open('w',newline='') as f:
        w=csv.writer(f);w.writerow(['endMs','wallUs','cpuUs','allocKb'])
        for i in range(201):w.writerow([i*10,10000,1000,2])
    s=m.summarize(p,0,1.5)
    assert s['frames']==150 and s['average_submit_fps']==100 and s['p99_ms']==10
    assert s['one_percent_low_submit_fps']==100 and s['mean_render_thread_cpu_ms']==1
    try:m.summarize(p,0,5);raise AssertionError('accepted truncated log')
    except ValueError:pass
print('PASS: known-rate frame summary and truncated-capture rejection')
