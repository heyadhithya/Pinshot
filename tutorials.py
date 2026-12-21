"""Rebuild the bundled offline video guides with FFmpeg and DejaVu Sans."""
import subprocess
from pathlib import Path
Path("res/raw").mkdir(parents=True,exist_ok=True)
guides=[
 [("Check the signal","Wait for GPS accuracy.","Tap the map icon for streets."),
  ("Choose a stamp","Tap Template at bottom right.","Tap a preview to select it."),
  ("Add a note","Open the folder beside the shutter.","Enter your note and tap Save."),
  ("Take the photo","Tap the yellow shutter.","Open Preview to export a copy.")],
 [("Open Reports","Tap Reports above the shutter.","Or use PDF report in Preview."),
  ("Select photos","Tick the photos you need.","Tap Next to continue."),
  ("Add context","Write a title and brief remarks.","Check that names are correct."),
  ("Save your PDF","Tap Save PDF and pick a folder.","Review locations before sharing.")]]
for n,guide in enumerate(guides):
    filters=[]
    for i,lines in enumerate(guide):
        start=i*4
        gate=f":enable='gte(t,{start})*lt(t,{start+4})'"
        for j,label in enumerate([f"PINSHOT     /     0{i+1}   OF   04",*lines]):
            font="DejaVuSans"+("-Bold" if j<2 else "")
            color=["ffcc00","ffffff","c8d6db","c8d6db"][j]
            filters.append(f"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/{font}.ttf:text='{label}':fontsize={[22,46,30,30][j]}:fontcolor=0x{color}:x=44:y={[45,128,223,271][j]}"+gate)
    filters.append("drawbox=x=0:y=394:w=720:h=6:color=0xffcc00:t=fill")
    filters.append("fade=in:0:6")
    subprocess.run(["ffmpeg","-loglevel","error","-y","-f","lavfi","-i","color=c=0x0d1922:s=720x400:r=12:d=16","-vf",",".join(filters),"-threads","2","-vcodec","libx264","-pix_fmt","yuv420p","-profile:v","baseline",f"res/raw/lesson{n}.mp4"],check=True)
