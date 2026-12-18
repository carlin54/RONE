const { chromium } = require('playwright');
const { spawn } = require('child_process');
const fs = require('fs');
(async () => {
  const [,, mode, id, durS, out] = process.argv;
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1920, height: 1080 } });
  await p.goto('file://' + __dirname + '/page.html');
  await p.evaluate(([id, d]) => { window.__dur = d; load(id); }, [id, parseFloat(durS)]);
  await p.evaluate(() => document.fonts.ready);
  if (mode === 'still') {
    await p.evaluate(t => seek(t), parseFloat(out.split(':')[1]));
    await p.screenshot({ path: out.split(':')[0] });
  } else {
    const fps = 30, n = Math.round(parseFloat(durS) * fps);
    const ff = spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'image2pipe', '-framerate', '30', '-i', '-', '-c:v', 'libx264', '-preset', 'medium', '-crf', '16', '-pix_fmt', 'yuv420p', out]);
    for (let i = 0; i < n; i++) {
      await p.evaluate(t => seek(t), i / fps);
      const buf = await p.screenshot({ type: 'png' });
      if (!ff.stdin.write(buf)) await new Promise(r => ff.stdin.once('drain', r));
    }
    ff.stdin.end(); await new Promise(r => ff.on('close', r));
  }
  await b.close();
})();
