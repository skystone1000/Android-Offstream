#!/usr/bin/env bash
# Makes a small library of tagged songs and videos for testing, in tools/out/ (git-ignored).
#
#   tools/make-test-media.sh           generate the files
#   tools/make-test-media.sh --push    generate them, copy them to the running emulator and scan them
#
# Needs ffmpeg, and adb for --push. The sounds are sine tones and the pictures are test patterns.
set -euo pipefail

cd "$(dirname "$0")"
out="$PWD/out"
music="$out/music"
video="$out/video"
rm -rf "$out"
mkdir -p "$music" "$video"

ff() { ffmpeg -hide_banner -loglevel error -y "$@"; }

ff -f lavfi -i "color=c=0xE2543B:s=500x500" -frames:v 1 "$out/cover.png"

# song FILE HZ SECONDS TITLE ARTIST ALBUM TRACK [extra ffmpeg options]
song() {
  local file=$1 hz=$2 seconds=$3 title=$4 artist=$5 album=$6 track=$7
  shift 7
  local tags=(-metadata "title=$title" -metadata "artist=$artist")
  [[ -n $album ]] && tags+=(-metadata "album=$album")
  [[ -n $track ]] && tags+=(-metadata "track=$track")
  ff -f lavfi -i "sine=frequency=$hz:duration=$seconds" -i "$out/cover.png" \
    -map 0:a -map 1:v -c:a libmp3lame -b:a 96k -c:v mjpeg -disposition:v attached_pic \
    -id3v2_version 3 "${tags[@]}" "$@" "$music/$file"
}

for n in 1 2 3 4; do song "a-one-$n.mp3" $((220 + n * 20)) 95 "One Song $n" "Test Artist A" "Album One" "$n" & done
for n in 1 2 3; do song "a-two-$n.mp3" $((320 + n * 20)) 95 "Two Song $n" "Test Artist A" "Album Two" "$n" & done
# The same album name by another artist: the two must stay separate.
for n in 1 2 3; do song "b-one-$n.mp3" $((420 + n * 20)) 95 "Other One $n" "Test Artist B" "Album One" "$n" -metadata "album_artist=Test Artist B" & done
song "c-single.mp3" 520 95 "Lone Single" "Test Artist C" "" "" &
song "disc-track.mp3" 540 95 "Disc One Track Four" "Test Artist C" "Disc Album" 4 -metadata disc=1 &
wait

# Edge cases: no tags at all, shorter than the 30 s filter, and not really an MP3.
ff -f lavfi -i "sine=frequency=600:duration=95" -map_metadata -1 -c:a libmp3lame -b:a 96k "$music/untagged-file.mp3"
ff -f lavfi -i "sine=frequency=880:duration=10" -c:a libmp3lame -b:a 96k -metadata "title=Short Ringtone" "$music/ringtone-short.mp3"
head -c 4096 /dev/urandom > "$music/corrupt.mp3"

h264=(-c:v libx264 -preset veryfast -pix_fmt yuv420p -c:a aac -b:a 96k)
ff -f lavfi -i "testsrc2=size=1280x720:rate=30:duration=40" -f lavfi -i "sine=frequency=330:duration=40" \
  "${h264[@]}" -shortest "$video/landscape.mp4"
ff -f lavfi -i "testsrc2=size=720x1280:rate=30:duration=20" -f lavfi -i "sine=frequency=380:duration=20" \
  "${h264[@]}" -shortest "$video/portrait.mp4"

cat > "$out/subs.srt" <<'SRT'
1
00:00:02,000 --> 00:00:08,000
First subtitle

2
00:00:10,000 --> 00:00:28,000
Second subtitle
SRT
# English is 440 Hz and Spanish is 550 Hz, so a track switch can be heard.
ff -f lavfi -i "testsrc2=size=1280x720:rate=30:duration=60" \
  -f lavfi -i "sine=frequency=440:duration=60" -f lavfi -i "sine=frequency=550:duration=60" -i "$out/subs.srt" \
  -map 0:v -map 1:a -map 2:a -map 3:s "${h264[@]}" -c:s srt \
  -metadata:s:a:0 language=eng -metadata:s:a:1 language=spa -metadata:s:s:0 language=eng "$video/two-tracks.mkv"
head -c 8192 /dev/urandom > "$video/corrupt.mp4"

echo "Made $(find "$music" -type f | wc -l | tr -d ' ') songs and $(find "$video" -type f | wc -l | tr -d ' ') videos in $out"

if [[ ${1:-} == "--push" ]]; then
  adb shell mkdir -p /sdcard/Music/MusifyTest /sdcard/Movies/MusifyTest
  adb push "$music/." /sdcard/Music/MusifyTest/ > /dev/null
  adb push "$video/." /sdcard/Movies/MusifyTest/ > /dev/null
  adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
  echo "Pushed to Music/MusifyTest and Movies/MusifyTest on the device, and scanned."
fi
