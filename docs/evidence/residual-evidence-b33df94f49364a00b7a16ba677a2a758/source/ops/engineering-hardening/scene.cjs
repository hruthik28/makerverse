const { chromium } = require(process.cwd() + '/node_modules/@playwright/test');
const quant = (a, p) => [...a].sort((x,y) => x-y)[Math.ceil(a.length*p)-1];
const stats = a => ({ p50:quant(a,.5), p95:quant(a,.95), p99:quant(a,.99) });
(async () => {
  const browser = await chromium.launch({ args:['--enable-precise-memory-info'] });
  try {
    const page = await browser.newPage({ viewport:{width:1280,height:800} });
    await page.goto('http://127.0.0.1:' + process.env.MAKERVERSE_SCENE_PORT + '/engineering-scene.html');
    await page.waitForFunction(() => typeof window.renderScene === 'function');
    const results = [];
    for (const mode of ['single','all']) for (const count of [10,100,500,1000,2000]) {
      results.push(await page.evaluate(async ({count,mode}) => {
        const stats = a => { const s=[...a].sort((x,y)=>x-y); const q=p=>s[Math.ceil(s.length*p)-1];
          return {p50:q(.5),p95:q(.95),p99:q(.99)}; };
        const start=performance.now(); await window.renderScene(count,0,mode);
        const initializationMs=performance.now()-start, updates=[], frames=[];
        await new Promise(resolve => {
          let prev, i=0;
          async function tick(t) {
            if (prev !== undefined) frames.push(t-prev);
            prev=t;
            if (i===24) { resolve(); return; }
            const start=performance.now(); await window.renderScene(count,++i,mode);
            updates.push(performance.now()-start); requestAnimationFrame(tick);
          }
          requestAnimationFrame(tick);
        });
        const svg=document.querySelector('figure svg');
        return {count,mode,initializationMs,updateMs:stats(updates),frameMs:stats(frames),
          fps:1000/(frames.reduce((a,b)=>a+b,0)/frames.length),svgNodes:svg.querySelectorAll('*').length,
          polygons:svg.querySelectorAll('polygon').length,uses:svg.querySelectorAll('use').length,
          definitions:svg.querySelectorAll('defs > g').length,jsHeapBytes:performance.memory?.usedJSHeapSize ?? null};
      }, {count,mode}));
    }
    const disposal=await page.evaluate(async () => {
      const start=performance.now(); await window.renderScene(0,0,'single');
      const svg=document.querySelector('figure svg');
      return {durationMs:performance.now()-start,remainingUses:svg.querySelectorAll('use').length,
        remainingDefinitions:svg.querySelectorAll('defs > g').length,jsHeapBytes:performance.memory?.usedJSHeapSize ?? null};
    });
    const geometryCheck=await page.evaluate(async () => {
      await window.renderScene(3,0,'all');
      await window.renderScene(3,1,'all');
      const moved=[...document.querySelectorAll('figure svg title')].map(n=>n.textContent);
      await window.renderScene(3,2,'single');
      const edited=[...document.querySelectorAll('figure svg title')].map(n=>n.textContent);
      if (moved.length!==3 || !moved.every(t=>t.includes(' at ')) ||
          !edited.includes('B-2X2 red at 0, 0, 0') || !edited.includes('B-2X2 red at 3, 0, 0'))
        throw new Error('Translated or edited placement titles are incorrect');
      return {moved,edited};
    });
    console.log(JSON.stringify({browser:browser.version(),viewport:'1280x800',headless:true,
      samplesPerScene:24,drawCalls:null,drawCallsNote:'SVG DOM rendering has no exposed GPU draw-call counter',results,disposal,geometryCheck}));
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode=1; });
