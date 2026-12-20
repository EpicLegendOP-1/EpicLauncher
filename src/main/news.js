const { getJson } = require('./net');

let cache = null;

/** Epic Launcher news (news.json in the GitHub repo) + Minecraft Java patch notes from Mojang. */
async function getNews() {
  if (cache && Date.now() - cache.at < 10 * 60 * 1000) return cache.data;
  const [epic, mc] = await Promise.allSettled([
    getJson('https://raw.githubusercontent.com/EpicLegendOP-1/EpicLauncher/main/news.json'),
    getJson('https://launchercontent.mojang.com/v2/javaPatchNotes.json'),
  ]);
  const items = [];
  if (epic.status === 'fulfilled' && Array.isArray(epic.value.items)) {
    for (const n of epic.value.items.slice(0, 6)) {
      items.push({ source: 'epic', title: n.title, text: n.text, date: n.date, tag: n.version ? 'v' + n.version : 'Epic Launcher', url: n.url || 'https://github.com/EpicLegendOP-1/EpicLauncher/releases' });
    }
  }
  if (mc.status === 'fulfilled' && Array.isArray(mc.value.entries)) {
    const all = mc.value.entries;
    const entries = all.filter((e) => e.type === 'release').slice(0, 4).concat(all.filter((e) => e.type === 'snapshot').slice(0, 2));
    for (const e of entries) {
      const img = e.image && e.image.url ? 'https://launchercontent.mojang.com' + e.image.url : null;
      const text = String(e.shortText || e.body || '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 180);
      items.push({ source: 'minecraft', title: e.title, text, date: e.date, tag: e.type === 'snapshot' ? 'Snapshot ' + e.version : 'Java ' + e.version, image: img, url: 'https://www.minecraft.net/en-us/articles' });
    }
  }
  items.sort((a, b) => new Date(b.date || 0) - new Date(a.date || 0));
  cache = { at: Date.now(), data: items };
  return items;
}

module.exports = { getNews };
