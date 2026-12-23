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

# A solid cover per album. White and near black are the hard cases for the colors taken from covers.
cover() { ff -f lavfi -i "color=c=$2:s=500x500" -frames:v 1 "$out/cover-$1.png"; }
cover orange 0xE2543B; cover white 0xFFFFFF; cover dark 0x101014; cover blue 0x3D6BFF

# song FILE HZ SECONDS TITLE ARTIST ALBUM TRACK COVER [extra ffmpeg options]
song() {
  local file=$1 hz=$2 seconds=$3 title=$4 artist=$5 album=$6 track=$7 cover=$8
  shift 8
  local tags=(-metadata "title=$title" -metadata "artist=$artist")
  [[ -n $album ]] && tags+=(-metadata "album=$album")
  [[ -n $track ]] && tags+=(-metadata "track=$track")
  ff -f lavfi -i "sine=frequency=$hz:duration=$seconds" -i "$out/cover-$cover.png" \
    -map 0:a -map 1:v -c:a libmp3lame -b:a 96k -c:v mjpeg -disposition:v attached_pic \
    -id3v2_version 3 "${tags[@]}" "$@" "$music/$file"
}

plain_lyrics=$'A line without a time\n\nAnother line without a time'
rock=(-metadata genre=Rock)
song "a-one-1.mp3" 240 95 "One Song 1" "Test Artist A" "Album One" 1 orange "${rock[@]}" &
song "a-one-2.mp3" 260 95 "One Song 2" "Test Artist A" "Album One" 2 orange "${rock[@]}" -metadata "lyrics=$plain_lyrics" &
song "a-one-3.mp3" 280 95 "One Song 3" "Test Artist A" "Album One" 3 orange "${rock[@]}" &
song "a-one-4.mp3" 300 95 "One Song 4" "Test Artist A" "Album One" 4 orange "${rock[@]}" &
# The same genre in another spelling, two genres in one tag, and loudness tags.
song "a-two-1.mp3" 340 95 "Two Song 1" "Test Artist A" "Album Two" 1 white -metadata "genre=rock; Blues" -metadata "REPLAYGAIN_TRACK_GAIN=-12.00 dB" &
song "a-two-2.mp3" 360 95 "Two Song 2" "Test Artist A" "Album Two" 2 white -metadata "genre=rock; Blues" -metadata "REPLAYGAIN_TRACK_GAIN=+3.00 dB" &
song "a-two-3.mp3" 380 95 "Two Song 3" "Test Artist A" "Album Two" 3 white -metadata "genre=rock; Blues" &
# The same album name by another artist: the two must stay separate.
for n in 1 2 3; do song "b-one-$n.mp3" $((420 + n * 20)) 95 "Other One $n" "Test Artist B" "Album One" "$n" dark -metadata genre=Jazz -metadata "album_artist=Test Artist B" & done
song "c-single.mp3" 520 95 "Lone Single" "Test Artist C" "" "" blue &
song "disc-track.mp3" 540 95 "Disc One Track Four" "Test Artist C" "Disc Album" 4 blue -metadata disc=1 &
wait

# Lyrics in files next to the songs, the second one in Windows-1252.
{ for n in 0 1 2 3 4 5 6 7; do printf '[00:%02d.00]Test line %d of the first song\n' $((n * 6 + 2)) $((n + 1)); done; } > "$music/a-one-1.lrc"
printf '[00:02.00]Caf\351 on the corner\r\n[00:08.00]Closing time\r\n' > "$music/a-one-3.lrc"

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

# Subtitle files next to a video.
printf '1\n00:00:01,000 --> 00:00:30,000\nFrom a separate file\n' > "$video/landscape.srt"
printf '1\n00:00:01,000 --> 00:00:30,000\nDe un archivo aparte\n' > "$video/landscape.es.srt"

count() { find "$1" -type f ! -name '*.lrc' ! -name '*.srt' | wc -l | tr -d ' '; }
echo "Made $(count "$music") songs and $(count "$video") videos in $out"

if [[ ${1:-} == "--push" ]]; then
  adb shell mkdir -p /sdcard/Music/OffstreamTest /sdcard/Movies/OffstreamTest
  adb push "$music/." /sdcard/Music/OffstreamTest/ > /dev/null
  adb push "$video/." /sdcard/Movies/OffstreamTest/ > /dev/null
  adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
  echo "Pushed to Music/OffstreamTest and Movies/OffstreamTest on the device, and scanned."
fi
