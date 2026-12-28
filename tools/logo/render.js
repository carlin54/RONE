// Renders rone-logo.svg to the PNGs RONE uses, except the 64 pixel ones. Needs Node and Playwright: node tools/logo/render.js
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const root = path.resolve(__dirname, '../..');
const app = 'rone-app/src/main/resources/rone/icons';
const gadget = 'rone-gadget/src/gadget/icons';
const svg = fs.readFileSync(path.join(__dirname, 'rone-logo.svg'), 'utf8');

// The 64 pixel images are the original artwork, so they are not rendered:
// rone_icon_64.png and Garuda's tile image, roneicon.png.
const outputs = [
  ...[16, 32, 48, 128, 256].map((size) => [`${app}/rone_icon_${size}.png`, size]),
  [`${gadget}/roneicon-128.png`, 128],
];

(async () => {
  const browser = await chromium.launch();
  for (const [file, size] of outputs) {
    const page = await browser.newPage({ viewport: { width: size, height: size } });
    await page.setContent(`<style>body{margin:0}svg{display:block;width:${size}px;height:${size}px}</style>${svg}`);
    await page.screenshot({ path: path.join(root, file) });
    await page.close();
  }
  await browser.close();
})();
