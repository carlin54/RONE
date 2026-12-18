import sys, json, re, soundfile as sf, numpy as np
sys.path.insert(0,'/home/user/vid')
from script import SECTIONS, SAY
from kokoro_onnx import Kokoro
k = Kokoro("/home/user/tts/kokoro.onnx", "/home/user/tts/voices.bin")
only=set(sys.argv[1:])
dur=json.load(open('/home/user/vid/audio/durations.json')) if only else {}
for sec,title,beats in SECTIONS:
  for bid,text in beats:
    if only and bid not in only: continue
    t=text
    for a,b in SAY: t=t.replace(a,b)
    s,sr=k.create(t, voice="af_heart", speed=1.05, lang="en-us")
    sf.write(f'/home/user/vid/audio/{bid}.wav', s, sr)
    dur[bid]=round(len(s)/sr,3); print(bid,dur[bid],flush=True)
json.dump(dur,open('/home/user/vid/audio/durations.json','w'),indent=1)
print("total",sum(dur.values()))
