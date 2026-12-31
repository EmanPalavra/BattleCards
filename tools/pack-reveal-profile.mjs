import assert from 'node:assert/strict';

// Run against a dedicated Chromium test tab with an already purchased, sealed pack.
const endpoint = process.argv[2] || 'http://127.0.0.1:9222';
const tabs = (await (await fetch(`${endpoint}/json/list`)).json()).filter(tab =>
  tab.type === 'page' && new URL(tab.url).pathname === '/packs');
assert.equal(tabs.length, 1, 'Open exactly one isolated /packs test tab.');

const socket = new WebSocket(tabs[0].webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  socket.onopen = resolve;
  socket.onerror = reject;
});

let id = 0;
const pending = new Map();
const errors = [];
const writes = [];
socket.onmessage = ({ data }) => {
  const message = JSON.parse(data);
  if (message.id) {
    const request = pending.get(message.id);
    if (!request) return;
    pending.delete(message.id);
    clearTimeout(request.timer);
    if (message.error) request.reject(new Error(message.error.message));
    else request.resolve(message.result);
  } else if (message.method === 'Runtime.exceptionThrown') {
    errors.push(message.params.exceptionDetails.text);
  } else if (message.method === 'Network.requestWillBeSent') {
    const { method, url } = message.params.request;
    if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) writes.push({ method, url });
  }
};

function command(method, params = {}) {
  return new Promise((resolve, reject) => {
    const key = ++id;
    const timer = setTimeout(() => {
      pending.delete(key);
      reject(new Error(`Browser timed out: ${method}`));
    }, 25000);
    pending.set(key, { resolve, reject, timer });
    socket.send(JSON.stringify({ id: key, method, params }));
  });
}

async function evaluate(expression) {
  const response = await command('Runtime.evaluate', {
    expression, awaitPromise: true, returnByValue: true
  });
  if (response.exceptionDetails) throw new Error(response.exceptionDetails.text);
  return response.result.value;
}

async function metrics() {
  return Object.fromEntries((await command('Performance.getMetrics')).metrics.map(item => [item.name, item.value]));
}

const percentile = (values, p) => [...values].sort((a, b) => a - b)[Math.ceil(values.length * p) - 1];
const rows = [];
try {
  await command('Runtime.enable');
  await command('Network.enable');
  await command('Performance.enable');
  assert(await evaluate(`Boolean(document.querySelector('#pack-opening[data-phase="sealed"]'))`),
    'The test pack must be purchased and sealed before profiling.');
  await evaluate(`new Promise((resolve, reject) => {
    const panel = document.querySelector('#pack-opening');
    const observer = new MutationObserver(() => {
      if (panel.dataset.phase !== 'revealing') return;
      clearTimeout(timeout); observer.disconnect(); resolve();
    });
    const timeout = setTimeout(() => { observer.disconnect(); reject(Error('Rip timeout')); }, 15000);
    observer.observe(panel, { attributes: true });
    panel.querySelector('[data-rip]').click();
  })`);
  const count = await evaluate(`document.querySelectorAll('#pack-opening [data-card]').length`);
  for (let index = 0; index < count; index++) {
    const before = await metrics();
    const row = await evaluate(`new Promise((resolve, reject) => {
      const panel = document.querySelector('#pack-opening');
      const card = panel.querySelectorAll('[data-card]')[${index}];
      const start = performance.now();
      let flipped, maxFrame = 0, previous = start, frame;
      const step = now => { maxFrame = Math.max(maxFrame, now - previous); previous = now; frame = requestAnimationFrame(step); };
      frame = requestAnimationFrame(step);
      const cleanup = () => { observer.disconnect(); clearTimeout(timeout); cancelAnimationFrame(frame); };
      const observer = new MutationObserver(() => {
        if (flipped === undefined && card.hasAttribute('data-flipped')) flipped = performance.now();
        if (flipped === undefined || panel.hasAttribute('data-unveiling')) return;
        const face = card.querySelector('[data-face]');
        cleanup();
        if (face.inert || !face.querySelector('.trading-card')) return reject(Error('Unavailable revealed card'));
        resolve({ tier: card.dataset.tier, feedbackMs: flipped - start, revealMs: performance.now() - start, maxFrameMs: maxFrame });
      });
      const timeout = setTimeout(() => { cleanup(); reject(Error('Reveal timeout')); }, 15000);
      observer.observe(panel, { subtree: true, attributes: true });
      card.querySelector('[data-reveal]').click();
    })`);
    const after = await metrics();
    rows.push({ ...row, layoutMs: 1000 * (after.LayoutDuration - before.LayoutDuration),
      scriptMs: 1000 * (after.ScriptDuration - before.ScriptDuration), heapBytes: after.JSHeapUsedSize });
  }
  assert(await evaluate(`Boolean(document.querySelector('#pack-opening[data-phase="complete"]'))`));
  assert.equal(writes.length, 0, 'Revealing already purchased cards must not submit writes.');
  assert.equal(errors.length, 0, errors.join('\n'));
  console.log(JSON.stringify({ rows, medianRevealMs: percentile(rows.map(row => row.revealMs), .5),
    p95RevealMs: percentile(rows.map(row => row.revealMs), .95), writes, errors }, null, 2));
} finally {
  socket.close();
}
