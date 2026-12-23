#!/usr/bin/env bash
# Generates the bundled demo song and video. Everything is made here, so there is no third-party license.
# Needs ffmpeg, and Python 3 with Pillow and numpy.
# Usage: make-demo-media.sh [output folder]   (default: app/src/main/res/raw)
set -euo pipefail
TOOLS="$(cd "$(dirname "$0")" && pwd)"
OUT="${1:-$TOOLS/../app/src/main/res/raw}"

# The song: Am, F, C and G for 2 seconds each, as a soft pad with a plucked arpeggio on top.
ROOT='if(lt(mod(t,8),2),220,if(lt(mod(t,8),4),174.61,if(lt(mod(t,8),6),261.63,196)))'
THIRD='if(lt(mod(t,8),2),1.189207,1.259921)' # minor on A, major on the others
ARP="if(lt(mod(t,1),0.25),1,if(lt(mod(t,1),0.5),$THIRD,if(lt(mod(t,1),0.75),1.498307,2)))"
PAD="0.10*sin(2*PI*($ROOT)/2*t)+0.05*sin(2*PI*($ROOT)*t)+0.05*sin(2*PI*($ROOT)*($THIRD)*t)+0.05*sin(2*PI*($ROOT)*1.498307*t)"
PLUCK="0.22*exp(-9*mod(t,0.25))*sin(2*PI*2*($ROOT)*($ARP)*t)"
ffmpeg -y -v error -f lavfi -i "aevalsrc=exprs='$PAD+$PLUCK':s=44100:d=40" \
  -af "aecho=0.8:0.7:180:0.25,afade=t=in:d=1,afade=t=out:st=37:d=3,volume=4dB" -c:a libmp3lame -b:a 128k \
  -metadata title="Demo song" -metadata artist="Offstream" -metadata album="Offstream demo" "$OUT/demo_song.mp3"

python3 "$TOOLS/make_demo_video.py" "$OUT/demo_song.mp3" "$OUT/demo_video.mp4"
