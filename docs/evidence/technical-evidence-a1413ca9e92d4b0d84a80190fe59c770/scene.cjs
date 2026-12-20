const { chromium } = require(process.cwd() + '/node_modules/@playwright/test');
const percentile = (a, p) => [...a].sort((x,y) => x-y)[Math.ceil(a.length*p)-1];
(async () => {
  const browser = await chromium.launch({ args: ['--enable-precise-memory-info'] });
  try {
    const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
    await page.goto('http://127.0.0.1:5199/technical-scene.html');
    await page.waitForFunction(() => typeof window.renderScene === 'function');
    const results = [];
    for (const count of [10, 100, 500, 1000, 2000]) {
      results.push(await page.evaluate(async n => {
        const t = performance.now();
        await window.renderScene(n, 0);
        const initializationMs = performance.now() - t;
        const updates = [], frames = [];
        await new Promise(resolve => {
          let previous, i = 0;
          async function tick(timestamp) {
            if (previous !== undefined) frames.push(timestamp-previous);
            previous = timestamp;
            if (i === 12) { resolve(); return; }
            const start = performance.now();
            await window.renderScene(n, ++i);
            updates.push(performance.now()-start);
            requestAnimationFrame(tick);
          }
          requestAnimationFrame(tick);
        });
        const quant = (a,p) => [...a].sort((x,y)=>x-y)[Math.ceil(a.length*p)-1];
        const stats = a => ({p50:quant(a,.5),p95:quant(a,.95),p99:quant(a,.99)});
        return {count:n, initializationMs, updateMs:stats(updates), frameIntervalMs:stats(frames), estimatedFps:1000/(frames.reduce((a,b)=>a+b,0)/frames.length), svgGroups:document.querySelectorAll('figure svg g').length, jsHeapBytes:performance.memory?.usedJSHeapSize ?? null};
      }, count));
    }
    console.log(JSON.stringify({browser:browser.version(), viewport:'1280x800', headless:true, results}));
  } finally { await browser.close(); }
})().catch(e => { console.error(e.message); process.exitCode = 1; });
