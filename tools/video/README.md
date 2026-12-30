# Tutorial video tools

How the first RONE 2.0 tutorial (December 2026, 10 minutes) was made. That video has been replaced by the ones linked in the [main README](../../README.md#videos); the old file is in the Git history (commit `97fd25f`, `RONE-tutorial.mp4`).

- `script.py`: the narration, by chapter and beat. `tts.py` turns it into one WAV per beat (Kokoro TTS, voice `af_heart`) and `beats.properties` (each beat's length).
- `rone-app/src/test/java/rone/ui/DemoVideo.java`: drives the real RONE window at narration pace, writing `events.log` (beat times, pointer, clicks). It only runs when `-Drone.demo=<dir>` is set. `-Drone.demo.live=true` uses the running Garuda core and the live databases; otherwise recorded responses and a stand-in core.
- Recording (Windows): ffmpeg `gdigrab` of the top-left 1920x1080 while the test runs with `_JAVA_OPTIONS=-Dsun.java2d.uiScale=1.4`. `record.sh` is the Linux/Xvfb equivalent.
- `page.html`, `slides.js`, `render.js`: title, chapter and diagram cards (Playwright).
- `compose.py REC_DIR OUT.mp4`: syncs the recording to the log by a white flash at the start, draws the pointer, click rings and chapter labels, shortens long waits for live searches, adds the cards and narration.
