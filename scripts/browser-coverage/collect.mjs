import { chromium } from 'playwright';
import { readFile, readdir, writeFile, mkdir } from 'node:fs/promises';
import { createServer } from 'node:http';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { mergeCoverage, coverageXml } from './coverage.mjs';

const { values } = parseArgs({
  options: {
    'exclude-module': { type: 'string', multiple: true, default: [] },
    // Modules whose TeaVM JUnit pages are replayed. Each must pass without servers of its own.
    'test-module': { type: 'string', multiple: true, default: ['gwt-user-compat-tests'] }
  }
});
const excludedModules = new Set(values['exclude-module']);

const repo = path.resolve(fileURLToPath(new URL('../../', import.meta.url)));
// Java source roots that TeaVM compiles for the browser. Modules built as one JAR keep their
// browser-only classes in src/teavm/java next to the portable src/main/java.
const browserSourceRoots = ['src/main/java', 'src/teavm/java'];

async function files(directory) {
  const result = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const file = path.join(directory, entry.name);
    if (entry.isDirectory()) result.push(...await files(file));
    else result.push(file);
  }
  return result;
}

async function modules() {
  return (await readdir(repo, { withFileTypes: true }))
    .filter(entry => entry.isDirectory() && !entry.name.startsWith('.'))
    .map(entry => entry.name)
    .sort();
}

async function filesIfPresent(directory) {
  try {
    return await files(directory);
  } catch (error) {
    if (error.code === 'ENOENT') return [];
    throw error;
  }
}

async function ownedSources() {
  const sources = new Map();
  for (const module of await modules()) {
    if (excludedModules.has(module)) continue;
    for (const relativeRoot of browserSourceRoots) {
      const sourceRoot = path.join(repo, module, relativeRoot);
      for (const file of await filesIfPresent(sourceRoot)) {
        if (!file.endsWith('.java')) continue;
        const source = path.relative(sourceRoot, file);
        if (sources.has(source)) throw new Error(`Ambiguous Java source: ${source}`);
        // Absolute paths also resolve when Maven runs the import sensor per module.
        sources.set(source, file);
      }
    }
  }
  return sources;
}

async function testRoots() {
  return values['test-module'].map(module => path.join(repo, module, 'target/teavm-tests/js'));
}

const server = createServer(async (request, response) => {
  try {
    const pathname = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
    const file = path.resolve(repo, '.' + pathname);
    if (!roots.some(root => file.startsWith(root + path.sep))) {
      response.writeHead(403).end();
      return;
    }
    const types = { '.html': 'text/html', '.js': 'application/javascript' };
    response.setHeader('Content-Type', types[path.extname(file)] ?? 'application/octet-stream');
    response.end(await readFile(file));
  } catch {
    response.writeHead(404).end();
  }
});

async function collectTest(browser, file, origin, hits, sources) {
  const page = await browser.newPage();
  try {
    await page.coverage.startJSCoverage({ resetOnNavigation: false });
    await page.goto(origin + '/' + path.relative(repo, file).split(path.sep).join('/'));
    await page.locator('pre').waitFor({ timeout: 30000 });
    const result = await page.locator('pre').innerText();
    if (result !== 'OK') throw new Error(`${file}\n${result}`);
    for (const entry of await page.coverage.stopJSCoverage()) {
      if (!entry.url.endsWith('/classTest.js')) continue;
      const script = path.join(repo, decodeURIComponent(new URL(entry.url).pathname));
      const sourceMap = JSON.parse(await readFile(script + '.map', 'utf8'));
      mergeCoverage(hits, entry, sourceMap, sources);
    }
  } finally {
    await page.close();
  }
}

const sources = await ownedSources();
const roots = await testRoots();
const tests = [];
for (const root of roots) {
  const pages = (await filesIfPresent(root)).filter(file => file.endsWith('/test.html'));
  if (pages.length === 0) {
    throw new Error(`Compile and run the TeaVM JUnit suite in ${path.relative(repo, root)} before collecting coverage`);
  }
  tests.push(...pages);
}
tests.sort();
await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
let browser;
try {
  browser = await chromium.launch({ headless: true });
  const origin = 'http://127.0.0.1:' + server.address().port;
  const hits = new Map();
  for (const file of tests) {
    await collectTest(browser, file, origin, hits, sources);
    console.log('Covered ' + path.relative(repo, file));
  }
  if (hits.size === 0) throw new Error('No owned Java source locations were mapped from browser coverage');
  await mkdir(path.join(repo, 'target'), { recursive: true });
  await writeFile(path.join(repo, 'target/browser-coverage.xml'), coverageXml(hits));
  console.log(`Collected ${tests.length} passing browser tests across ${hits.size} Java source files`);
} finally {
  await browser?.close();
  server.close();
}
