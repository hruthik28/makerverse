import { readFile, writeFile, access } from 'node:fs/promises';
import { resolve } from 'node:path';

// Run against a built staging directory. This script never deploys.
const [originArg, directoryArg, indexing] = process.argv.slice(2);
if (!originArg || !directoryArg) {
  throw new Error('Usage: node scripts/prepare-public-metadata.mjs https://your-origin build-directory [--allow-indexing]');
}
const origin = new URL(originArg);
if (origin.protocol !== 'https:' || origin.username || origin.password ||
    origin.pathname !== '/' || origin.search || origin.hash) {
  throw new Error('Provide an HTTPS origin without a path, credentials, query or fragment.');
}
if (indexing && indexing !== '--allow-indexing') throw new Error('Unknown option.');
const directory = resolve(directoryArg);
const landing = resolve(directory, 'landing.html');
await access(landing);
let html = await readFile(landing, 'utf8');
html = html.replace('content="/landing.html"', `content="${origin.origin}/landing.html"`)
  .replace('content="/og-makerverse.png"', `content="${origin.origin}/og-makerverse.png"`)
  .replace('</head>', `<link rel="canonical" href="${origin.origin}/landing.html">\n  </head>`);
if (indexing === '--allow-indexing') html = html.replace('content="noindex, nofollow"', 'content="index, follow"');
await writeFile(landing, html);
const urls = indexing ? `<url><loc>${origin.origin}/landing.html</loc></url>` : '';
await writeFile(resolve(directory, 'sitemap.xml'),
  `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">${urls}</urlset>\n`);
await writeFile(resolve(directory, 'robots.txt'), indexing
  ? `User-agent: *\nAllow: /landing.html\nAllow: /landing.css\nAllow: /paper-workspace.png\nAllow: /og-makerverse.png\nDisallow: /\nSitemap: ${origin.origin}/sitemap.xml\n`
  : 'User-agent: *\nDisallow: /\n');
