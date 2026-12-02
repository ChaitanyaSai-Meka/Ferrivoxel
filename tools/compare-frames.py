#!/usr/bin/env python3
"""Compare upstream FrameLog CSVs; submit intervals are not presentation measurements."""
import argparse,csv,json,math,statistics

def summarize(path,skip_seconds,duration_seconds):
    with open(path,newline='') as f:
        rows=list(csv.DictReader(f))
    if not rows:raise ValueError(f'{path}: empty capture')
    required={'endMs','wallUs','cpuUs','allocKb'}
    if not required.issubset(rows[0]):raise ValueError(f'{path}: missing FrameLog columns')
    origin=float(rows[0]['endMs']);start=origin+1000*skip_seconds;end=start+1000*duration_seconds
    if float(rows[-1]['endMs']) < end:raise ValueError(f'{path}: capture too short for the selected window')
    chosen=[r for r in rows if start<=float(r['endMs'])<end]
    if len(chosen)<100:raise ValueError(f'{path}: need at least 100 frames in the selected window')
    frame=[float(r['wallUs']) for r in chosen]
    if any(not math.isfinite(v) or v<=0 for v in frame):raise ValueError(f'{path}: invalid frame interval')
    ordered=sorted(frame)
    pct=lambda q:ordered[max(0,math.ceil(len(ordered)*q)-1)]/1000
    slowest=ordered[-max(1,math.ceil(len(ordered)*0.01)):]
    return {'frames':len(frame),'average_submit_fps':1e6/statistics.mean(frame),
        'one_percent_low_submit_fps':1e6/statistics.mean(slowest),
        'p50_ms':pct(.5),'p95_ms':pct(.95),'p99_ms':pct(.99),
        'mean_render_thread_cpu_ms':statistics.mean(float(r['cpuUs']) for r in chosen)/1000,
        'mean_render_thread_alloc_kib':statistics.mean(float(r['allocKb']) for r in chosen),
        'over_33_3ms':sum(v>33333 for v in frame),'over_50ms':sum(v>50000 for v in frame)}

def delta(baseline, candidate):
    def percent(key):
        before = baseline[key]
        return 100 * (candidate[key] - before) / before if before else None

    return {
        'average_submit_fps_pct': percent('average_submit_fps'),
        'one_percent_low_pct': percent('one_percent_low_submit_fps'),
        'p99_ms_delta': candidate['p99_ms'] - baseline['p99_ms'],
        'alloc_kib_pct': percent('mean_render_thread_alloc_kib'),
    }

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('baseline');p.add_argument('candidate')
    p.add_argument('--skip-seconds',type=float,required=True)
    p.add_argument('--duration-seconds',type=float,required=True)
    a=p.parse_args()
    if not math.isfinite(a.skip_seconds) or not math.isfinite(a.duration_seconds) or a.skip_seconds<0 or a.duration_seconds<=0:
        p.error('Use finite skip >= 0 and duration > 0')
    try:
        result={name:summarize(path,a.skip_seconds,a.duration_seconds) for name,path in [('baseline',a.baseline),('candidate',a.candidate)]}
    except (ValueError,KeyError,OSError) as e:p.error(str(e))
    result['delta'] = delta(result['baseline'], result['candidate'])
    result['definition']='1% low = reciprocal of mean slowest ceil(1% of frames); percentiles use nearest rank. Submit intervals, not displayed FPS.'
    print(json.dumps(result,indent=2))
if __name__=='__main__':main()
