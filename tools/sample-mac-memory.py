#!/usr/bin/env python3
"""Read-only sampler. RSS is not total unified-memory pressure or GPU allocation."""
import argparse,csv,datetime,subprocess,time,sys
p=argparse.ArgumentParser()
p.add_argument('--pid',type=int,required=True)
p.add_argument('--seconds',type=int,default=180)
p.add_argument('--out',required=True)
a=p.parse_args()
if sys.platform!='darwin': p.error('Run this sampler on macOS')
if a.pid<=0 or not 1<=a.seconds<=3600:p.error('Use a positive PID and duration 1..3600')
def read(cmd):
    return subprocess.run(cmd,capture_output=True,text=True,timeout=5,check=True).stdout.strip()
with open(a.out,'x',newline='') as f:
    w=csv.writer(f);w.writerow(['utc','rss_kib','cpu_percent','system_swap','system_vm_stat'])
    for _ in range(a.seconds):
        start=time.monotonic()
        try:
            fields=read(['ps','-p',str(a.pid),'-o','rss=,%cpu=']).split()
            if len(fields)!=2:break
            w.writerow([datetime.datetime.now(datetime.timezone.utc).isoformat(),*fields,
                read(['/usr/sbin/sysctl','-n','vm.swapusage']),read(['/usr/bin/vm_stat'])])
            f.flush()
        except (subprocess.SubprocessError,OSError) as e:
            print('Sampling stopped:',e,file=sys.stderr);sys.exit(1)
        time.sleep(max(0,1-(time.monotonic()-start)))
