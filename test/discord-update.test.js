const test = require('node:test');
const assert = require('node:assert');
const { whatsNew, message } = require('../scripts/discord-update.js');

const body = '**Short.**\r\n\r\n- **A**: one\r\n- **B**: two\r\n\r\n**New in 1.0.1:**\r\n\r\n- old\r\n\r\nDownload one of these:\r\n- x.exe';

test('posts only what is new in this version', () => {
  assert.equal(whatsNew(body), '**Short.**\n\n- **A**: one\n- **B**: two');
  assert.equal(whatsNew('- new\n\nDownload one of these:\n- x.exe'), '- new');
});

test('cuts long notes at the end of a line', () => {
  const text = whatsNew(Array(200).fill(`- ${'x'.repeat(60)}`).join('\n'));
  assert.ok(text.length <= 4096);
  assert.match(text, /x{60}\n\n\[Read everything/);
});

test('the title has the version once', () => {
  const title = (name) => message('1.5.3', { name, body, published_at: '2026-12-27T00:00:00Z' }).embeds[0].title;
  assert.equal(title('Epic Client 1.5.3: Glints'), '🚀 Epic Client 1.5.3: Glints');
  assert.equal(title('Epic Client 1.5.3'), '🚀 Epic Client 1.5.3');
});
