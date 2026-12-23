#!/usr/bin/env bash
# Makes the small tones the tests use, with ffmpeg. The results are in the repository, so this only has to run
# again when a test needs other ones. Nothing here is recorded: every sound is a sine wave.
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)/Offstream/app/src"
ff() { ffmpeg -hide_banner -loglevel error -y "$@"; }

# Emulator tests: one tone cut in two, as an album would be, and a song that asks to be played quieter.
out=androidTest/assets; mkdir -p "$out"
tone() { echo "aevalsrc=0.5*sin(2*PI*$1*t)|0.5*sin(2*PI*$1*t):s=44100:d=$2"; }
ff -f lavfi -i "$(tone 440 16)" -af atrim=0:8 -c:a libmp3lame -b:a 128k -map_metadata -1 "$out/part1.mp3"
ff -f lavfi -i "$(tone 440 16)" -af atrim=8:16,asetpts=PTS-STARTPTS -c:a libmp3lame -b:a 128k -map_metadata -1 "$out/part2.mp3"
ff -f lavfi -i "$(tone 880 8)" -c:a libmp3lame -b:a 128k -metadata REPLAYGAIN_TRACK_GAIN="-12.00 dB" "$out/quieter.mp3"

# Unit tests: one second in each format whose tags Offstream can write. The tests add the tags themselves.
out=test/resources; mkdir -p "$out"
short() { ff -f lavfi -i "$(tone 440 1)" "$@"; }
short -c:a libmp3lame -b:a 64k -map_metadata -1 -id3v2_version 0 -write_id3v1 0 "$out/tone.mp3"
short -c:a flac -map_metadata -1 "$out/tone.flac"
m4a=(-c:a aac -b:a 64k -map_metadata -1 -metadata title="Old title" -metadata comment="A comment" -metadata track=3/12)
short "${m4a[@]}" "$out/tone-index-last.m4a"
short "${m4a[@]}" -movflags +faststart "$out/tone-index-first.m4a"
short "${m4a[@]}" -movflags +frag_keyframe+empty_moov+default_base_moof "$out/tone-in-parts.m4a"
