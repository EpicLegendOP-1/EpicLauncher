// Posts the version that was just released in the #updates channel of the Discord server.
// Usage: node scripts/discord-update.js <version>      (add --dry to only print the message)
// Needs gh (GH_TOKEN) and DISCORD_UPDATES_WEBHOOK, the secret link of the channel's webhook.
const { execFileSync } = require('child_process');

const SITE = 'https://epicstudios.vercel.app/epic-client.html';
const MAX = 4096; // Discord's limit for the text of an embed

// Only what is new in this version: the notes repeat older versions under "New in ..." and end with the downloads.
function whatsNew(body) {
  const text = body.replace(/\r/g, '').split(/^(?:\*\*New in |Download one of these)/m)[0].replace(/\n{3,}/g, '\n\n').trim();
  if (text.length <= MAX) return text;
  const more = `\n\n[Read everything on the website](${SITE})`;
  const cut = text.slice(0, MAX - more.length);
  return cut.slice(0, cut.lastIndexOf('\n')).trim() + more;
}

function message(version, release) {
  const title = release.name.replace(/^Epic Client\s+\S+?:?\s+/, '');
  return {
    embeds: [{
      title: `🚀 Epic Client ${version}${title && title !== release.name ? `: ${title}` : ''}`.slice(0, 256),
      url: SITE,
      description: whatsNew(release.body || ''),
      color: 0x8b5cf6,
      timestamp: release.published_at,
    }],
    allowed_mentions: { parse: [] },
  };
}

async function main() {
  const version = process.argv[2];
  const link = process.env.DISCORD_UPDATES_WEBHOOK;
  const dry = process.argv.includes('--dry');
  if (!link && !dry) return console.log('No DISCORD_UPDATES_WEBHOOK secret, so nothing is posted on Discord.');
  const repo = process.env.GITHUB_REPOSITORY || 'EpicLegendOP-1/EpicLauncher';
  const release = JSON.parse(execFileSync('gh', ['api', `repos/${repo}/releases/tags/v${version}`], { encoding: 'utf8' }));
  const msg = message(version, release);
  if (dry) return console.log(JSON.stringify(msg, null, 2));
  for (let i = 0; ; i++) {
    const res = await fetch(link, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(msg) });
    if (res.ok) return console.log(`Posted ${version} on Discord.`);
    const answer = await res.text();
    if (res.status !== 429 || i >= 4) throw new Error(`Discord answered ${res.status}: ${answer.slice(0, 300)}`);
    await new Promise((done) => setTimeout(done, (Number(res.headers.get('retry-after')) || 2) * 1000));
  }
}

module.exports = { whatsNew, message };
if (require.main === module) main().catch((e) => { console.error(e.message); process.exit(1); });
