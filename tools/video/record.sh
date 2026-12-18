#!/bin/bash
set -x
OUT=/home/user/vid/rec
rm -f $OUT/screen.mkv $OUT/events.log
Xvfb :99 -screen 0 1920x1080x24 -nolisten tcp &
XV=$!
sleep 2
ffmpeg -loglevel error -y -f x11grab -draw_mouse 0 -framerate 30 -video_size 1920x1080 -i :99 -copyts -c:v libx264 -preset ultrafast -crf 10 -pix_fmt yuv444p $OUT/screen.mkv &
FF=$!
sleep 1
cd /home/user/rone
DISPLAY=:99 ./mvnw -q -B test -pl rone-app -Dtest=DemoVideo -Dsurefire.failIfNoSpecifiedTests=false -Drone.demo=$OUT -Drone.demo.beats=/home/user/vid/beats.properties "-DargLine=-Dsun.java2d.uiScale=1.4" > $OUT/mvn.log 2>&1
kill -INT $FF; wait $FF
kill $XV
grep -E "Tests run|ERROR|FAIL" $OUT/mvn.log | head -20
