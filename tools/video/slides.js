// Slide definitions. Each slide: id, dur (s), html (with data-at="seconds" on elements that appear).
// Same artwork as tools/logo/rone-logo.svg.
const LOGO = (size) => `
<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 64 64">
  <rect width="64" height="64" fill="#fff"/>
  <g fill="none" stroke-width="3.2">
    <ellipse cx="32" cy="50.5" rx="30.4" ry="11.8" stroke="#2d882d"/>
    <g stroke="#226666"><ellipse cx="32" cy="38.5" rx="30.4" ry="11.8"/><path d="M1.6 38.5V51M62.4 38.5V51"/></g>
    <g stroke="#aa6c39"><ellipse cx="32" cy="24.5" rx="30.4" ry="11.8"/><path d="M1.6 24.5V38M62.4 24.5V38"/></g>
    <g stroke="#aa3939"><ellipse cx="32" cy="13.5" rx="30.4" ry="11.8"/><path d="M1.6 13.5V25M62.4 13.5V25"/></g>
  </g>
</svg>`;

function chapterCard(n, title, sub) {
  return `<div class="center">
    <div class="kicker" data-at="0.1">Chapter ${n}</div>
    <div class="h1" data-at="0.3">${title}</div>
    <div class="rule" data-at="0.5"></div>
    <div class="sub" data-at="0.7">${sub}</div>
  </div>`;
}

function flow(items, start, step) {
  return `<div class="flow">` + items.map((it, i) =>
    (i ? `<div class="arrow" data-at="${start + i * step - 0.2}">→</div>` : '') +
    `<div class="box" data-at="${start + i * step}"><div class="bt">${it[0]}</div><div class="bs">${it[1]}</div></div>`).join('') + `</div>`;
}

const CHAPTERS = [
  ["Install and check", "Garuda, the gadget zip and the self-test"],
  ["Import, sort and select", "Loading tables and working with them"],
  ["Search eight databases", "Reactome, TargetMine, InterMine, g:Profiler, STRING, Ensembl, UniProt, NCBI"],
  ["Join tables", "Seven SQL join types, no code"],
  ["Share with Garuda gadgets", "Sending and receiving data"],
  ["Three workflows", "Putting it together"],
];

const SELFTEST = `> java -cp RONE-2.0.0.jar rone.app.SelfTest
RONE self-test
  Java 1.8.0_513 (Oracle Corporation)
  OK   GarudaSDK on the class path
  OK   config.txt: read
  OK   plugins: started 9 plugins
       menus [Reactome, TargetMine, InterMine, Ensembl, UniProt,
              g:Profiler, STRING, NCBI, Percellome]
  OK   database and all join types
All checks passed.`;

function terminal(text, at, cps) {
  return `<div class="term" data-at="${at}"><div class="tbar"><span></span><span></span><span></span><em>Command Prompt</em></div>
  <pre class="type" data-type-at="${at + 0.4}" data-cps="${cps}">${text.replace(/</g, '&lt;')}</pre></div>`;
}

const SLIDES = {
  title: { dur: 4.0, html: `<div class="center">
      <div data-at="0.2">${LOGO(170)}</div>
      <div class="h0" data-at="0.6">RONE 2.0</div>
      <div class="sub big" data-at="1.0">Search, join and share gene data in one window</div>
      <div class="kicker" data-at="1.5">A tutorial for the Garuda platform</div></div>` },

  i1: { html: `<div class="center"><div class="h2" data-at="0.2">The usual gene-list routine</div>` +
      flow([["Reactome", "paste genes"], ["TargetMine", "paste again"], ["ID converter", "map identifiers"], ["Spreadsheet", "reconcile by hand"]], 1.6, 2.2) +
      `<div class="sub" data-at="9.5">Four tools. Manual copying. Easy to get wrong.</div></div>` },

  i4: { html: `<div class="center"><div class="h2" data-at="0.2">Built to be relied on</div>
      <div class="grid">
        <div class="stat" data-at="0.8"><b>GPL v3</b><span>Free and open source</span></div>
        <div class="stat" data-at="2.0"><b>Java 8+</b><span>Windows, macOS and Linux</span></div>
        <div class="stat" data-at="4.6"><b>460</b><span>automated tests</span></div>
        <div class="stat" data-at="7.0"><b>40 / 40</b><span>live database checks</span></div>
      </div></div>` },

  i5: { html: `<div class="center"><div class="h2" data-at="0.1">In this video</div><ol class="toc">` +
      CHAPTERS.map((c, i) => `<li data-at="${[1.2, 2.4, 4.6, 6.4, 7.6, 10.4][i]}"><b>${i + 2}</b><span>${c[0]}</span></li>`).join('') +
      `</ol></div>` },

  s1: { html: `<div class="center"><div class="h2" data-at="0.2">What you need</div>
      <div class="grid two">
        <div class="stat" data-at="1.2"><b>Garuda</b><span>Community Pack 1.4</span></div>
        <div class="stat" data-at="5.5"><b>Java 8+</b><span>set up by Garuda's installer</span></div>
      </div></div>` },

  s2: { html: `<div class="center"><div class="h2" data-at="0.2">Download the gadget</div>
      <div class="sub" data-at="0.8">github.com/carlin54/RONE › Releases</div>
      <div class="file" data-at="2.5">📦 619b7ead-7275-41f3-b130-604bdb743946.zip</div>
      <div class="warn" data-at="7.5">Keep the file name. The Gadget Installer uses it to find the gadget.</div></div>` },

  s3: { html: `<div class="center"><div class="h2" data-at="0.2">Install in Garuda</div>` +
      flow([["Gadget Installer", "Dashboard › Installer"], ["Select Files", "choose the zip"], ["Dashboard", "RONE under Database, Pathways"]], 0.9, 3.0) +
      `<div class="sub" data-at="5.5">Or close Garuda and unzip into <code>&lt;Garuda folder&gt;\\gadgets\\</code></div></div>` },

  s4: { html: `<div class="center"><div class="h2" data-at="0.1">Check the installation</div>${terminal(SELFTEST, 0.6, 70)}</div>` },

  s5: { html: `<div class="center"><div class="h2" data-at="0.1">Run without Garuda</div>${terminal("> java -jar RONE-2.0.0.jar", 0.6, 25)}
      <div class="sub" data-at="4.5">Files, sorting, searches and joins all work. Sending and receiving need Garuda.</div></div>` },

  g3: { html: `<div class="center"><div class="h2" data-at="0.1">Receiving data</div>` +
      flow([["Another gadget", "sends a table"], ["RONE asks", "Import it as a new table?"], ["New tab", "named after the sender"]], 0.8, 2.8) + `</div>` },

  g4: { html: `<div class="center"><div class="h2" data-at="0.1">Import settings: config.txt</div>
      <pre class="code" data-at="2.5"><i># Reactome gadget, by UUID</i>
Garuda.1bd616c8-…-70f7b35f916b.<b>separator</b>=,
Garuda.1bd616c8-…-70f7b35f916b.<b>column_headers</b>=Pathway, Species, Coverage (%), PVal, FDR, Entry
Garuda.1bd616c8-…-70f7b35f916b.<b>skip_header</b>=false</pre>
      <div class="sub" data-at="11">RONE reads config.txt each time data arrives. No restart needed.</div></div>` },

  w1: { html: `<div class="center"><div class="kicker" data-at="0.1">Workflow 1</div><div class="h2" data-at="0.2">Differential expression → enriched pathways</div>` +
      flow([["Import", "your results table"], ["Sort", "by p-value"], ["Select", "significant genes"], ["Enrich", "g:Profiler, Enrichr, PANTHER"]], 4.5, 2.2) + `</div>` },

  w2: { html: `<div class="center"><div class="kicker" data-at="0.1">Workflow 2</div><div class="h2" data-at="0.2">Mixed identifiers → one table</div>` +
      flow([["Send", "genes to Gene ID Converter"], ["Receive", "the converted table"], ["Join", "on the gene symbol"]], 3.0, 2.4) + `</div>` },

  w3: { html: `<div class="center"><div class="kicker" data-at="0.1">Workflow 3</div><div class="h2" data-at="0.2">Two databases, side by side</div>` +
      flow([["Search", "Reactome and TargetMine"], ["Inner join", "where they agree"], ["Left exclusive", "only in Reactome"]], 3.0, 3.2) + `</div>` },

  o1: { html: `<div class="center">
      <div data-at="0.2">${LOGO(140)}</div>
      <div class="h1" data-at="0.5">RONE 2.0</div>
      <div class="sub big" data-at="1.0">Your gene lists, eight databases and real joins, in one window</div>
      <div class="file" data-at="8.5">github.com/carlin54/RONE</div>
      <div class="sub" data-at="11.5">Manual · Source · Download · Issues</div></div>` },
};
CHAPTERS.forEach((c, i) => { SLIDES['ch' + (i + 2)] = { dur: 3.0, html: chapterCard(i + 2, c[0], c[1]) }; });
if (typeof module !== 'undefined') module.exports = { SLIDES };
