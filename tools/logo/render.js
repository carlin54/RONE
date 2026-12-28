// Renders rone-logo.svg to the PNGs RONE uses. Needs Node and Playwright: node tools/logo/render.js
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const root = path.resolve(__dirname, '../..');
const app = 'rone-app/src/main/resources/rone/icons';
const gadget = 'rone-gadget/src/gadget/icons';
const svg = fs.readFileSync(path.join(__dirname, 'rone-logo.svg'), 'utf8');
// The Garuda tile image is square to its corners, so nothing of the tile shows round it.
const square = svg.replace('rx="24"', 'rx="0"');

const outputs = [
  ...[16, 32, 48, 64, 128, 256].map((size) => [`${app}/rone_icon_${size}.png`, size, svg]),
  [`${gadget}/roneicon.png`, 64, square],
  [`${gadget}/roneicon-128.png`, 128, svg],
];

(async () => {
  const browser = await chromium.launch();
  for (const [file, size, source] of outputs) {
    const page = await browser.newPage({ viewport: { width: size, height: size } });
    await page.setContent(`<style>body{margin:0}svg{display:block;width:${size}px;height:${size}px}</style>${source}`);
    await page.screenshot({ path: path.join(root, file), omitBackground: true });
    await page.close();
  }
  await browser.close();
})();
