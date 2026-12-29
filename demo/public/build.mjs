import { createHash } from 'node:crypto';
import { mkdir, readFile, writeFile } from 'node:fs/promises';

const source = await readFile(new URL('index.html', import.meta.url), 'utf8');
const html = source.replaceAll('\r\n', '\n');
for (const tag of ['style', 'script']) {
  const block = html.match(new RegExp(`<${tag}>([\\s\\S]*?)</${tag}>`));
  if (!block) throw new Error(`Missing demo ${tag} block`);
  const hash = createHash('sha256').update(block[1]).digest('base64');
  if (!html.includes(`'sha256-${hash}'`)) throw new Error(`Invalid demo ${tag} CSP hash`);
}

const publish = new URL('dist/', import.meta.url);
await mkdir(publish, { recursive: true });
await writeFile(new URL('index.html', publish), html);
await writeFile(new URL('health.json', publish), '{"status":"ok","scope":"static-demo"}\n');
console.log(`Demo HTML SHA-256 ${createHash('sha256').update(html).digest('hex')}`);
