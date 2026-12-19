import { SoundEngine } from './sound.js';

export const Core = (() => {
  const DEFAULT_SETTINGS = {
    light: false,
    sound: true,
    voice: false,
    crowd: true,
    hall3d: true,
    volVoice: 100,
    volCrowd: 75
  };

  function getSettings() {
    try {
      return Object.assign({}, DEFAULT_SETTINGS, JSON.parse(localStorage.getItem('gb:settings') || '{}'));
    } catch {
      return { ...DEFAULT_SETTINGS };
    }
  }

  function saveSettings(s) {
    localStorage.setItem('gb:settings', JSON.stringify(s));
  }

  function applyTheme() {
    const s = getSettings();
    if (s.light) {
      document.documentElement.dataset.theme = 'light';
    } else {
      delete document.documentElement.dataset.theme;
    }
    const btn = document.getElementById('btnTheme');
    if (btn) btn.textContent = s.light ? '🌙' : '☀️';
  }

  function toast(msg) {
    const el = document.getElementById('toast');
    if (!el) return;
    el.textContent = msg;
    el.classList.add('on');
    clearTimeout(el._t);
    el._t = setTimeout(() => el.classList.remove('on'), 2800);
  }

  function formatMoney(lakhs) {
    if (lakhs == null) return '₹0 L';
    if (lakhs >= 100) {
      const cr = lakhs / 100;
      const fixed = Number.isInteger(cr) ? String(cr) : cr.toFixed(2).replace(/0+$/, '').replace(/\.$/, '');
      return `₹${fixed} cr`;
    }
    return `₹${lakhs} L`;
  }

  function paddleSvg(code, c1, c2, size = 36) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 36 36" aria-hidden="true">
      <circle cx="18" cy="13.5" r="11.5" fill="${c1}" stroke="${c2}" stroke-width="2.2"/>
      <rect x="15" y="24" width="6" height="10" rx="2" fill="#b9793f"/>
      <text x="18" y="16.5" text-anchor="middle" font-size="8.5" font-weight="900" fill="${contrastInk(c1)}" font-family="sans-serif">${code}</text>
    </svg>`;
  }

  function contrastInk(hex) {
    if (!hex || hex.length < 7) return '#ffffff';
    const r = parseInt(hex.slice(1, 3), 16);
    const g = parseInt(hex.slice(3, 5), 16);
    const b = parseInt(hex.slice(5, 7), 16);
    return (r * 0.299 + g * 0.587 + b * 0.114) > 155 ? '#111827' : '#ffffff';
  }

  function getStars() {
    try { return JSON.parse(localStorage.getItem('gb:stars') || '[]'); } catch { return []; }
  }

  function toggleStar(playerId) {
    const stars = getStars();
    const idx = stars.indexOf(playerId);
    if (idx < 0) stars.push(playerId);
    else stars.splice(idx, 1);
    localStorage.setItem('gb:stars', JSON.stringify(stars));
    return idx < 0;
  }

  function getSession(code) {
    try { return JSON.parse(localStorage.getItem(`gb:room:${code}`) || 'null'); } catch { return null; }
  }

  function saveSession(code, data) {
    localStorage.setItem(`gb:room:${code}`, JSON.stringify(data));
    localStorage.setItem('gb:lastRoom', code);
  }

  function getLastRoom() {
    return localStorage.getItem('gb:lastRoom') || '';
  }

  let seedCache = null;
  async function loadSeed() {
    if (seedCache) return seedCache;
    const res = await fetch('/api/seed');
    seedCache = await res.json();
    seedCache.playerMap = Object.fromEntries(seedCache.players.map(p => [p.id, p]));
    seedCache.teamMap = Object.fromEntries(seedCache.teams.map(t => [t.code, t]));
    return seedCache;
  }

  function handleHashRoutes() {
    const h = decodeURIComponent(location.hash || '');
    const m = h.match(/^#join(?:\/|\s+)(.+)$/i);
    if (m && m[1].trim()) {
      location.href = `/join/${encodeURIComponent(m[1].trim().toUpperCase())}`;
    }
  }

  function wireChrome() {
    applyTheme();
    handleHashRoutes();
    window.addEventListener('hashchange', handleHashRoutes);

    const btnTheme = document.getElementById('btnTheme');
    if (btnTheme) {
      btnTheme.addEventListener('click', () => {
        const s = getSettings();
        s.light = !s.light;
        saveSettings(s);
        applyTheme();
        window.dispatchEvent(new CustomEvent('gb:theme-change'));
      });
    }

    const dlg = document.getElementById('globalDialog');
    const btnRules = document.getElementById('btnRules');
    if (btnRules && dlg) {
      btnRules.addEventListener('click', () => {
        dlg.className = 'wide';
        dlg.innerHTML = `
          <div class="between" style="margin-bottom:14px">
            <h2>How GreatBidder IPL Auction Works</h2>
            <button class="btn sm line" id="closeDlg">Close</button>
          </div>
          <div style="display:grid;gap:12px;font-size:14px;line-height:1.55">
            <p><b>Mini &amp; Mega Auctions:</b> In <b>Mini Auction</b>, start with authentic IPL 2027 purses and retained squads. In <b>Mega Auction</b>, every team starts with ₹150 cr, retains up to 5 players (₹18/14/11/9/7 cr capped, ₹4 cr uncapped), and receives up to 3 Right-to-Match (RTM) cards.</p>
            <p><b>Bidding Increments:</b> Base price opens the bidding. Rises by <b>₹5 L</b> up to ₹1 cr, <b>₹10 L</b> up to ₹2 cr, <b>₹20 L</b> up to ₹10 cr, and <b>₹25 L</b> above ₹10 cr. Every bid resets the clock before <i>Going once, Going twice, Final call!</i></p>
            <p><b>Squad Guardrails:</b> Max 25 players (max 8 overseas). You must always preserve <b>₹30 L per remaining slot</b> needed to reach 18 players.</p>
            <p><b>Accelerated &amp; Unsold Rounds:</b> After Set 12, pick <b>Accelerated</b> (shortlist/starred players) or <b>Full</b>. After all sets finish, run a Final Unsold Round or auto-fill short squads and enter the <b>IPL Season Simulator</b>!</p>
            <p><b>Keyboard Shortcuts in Hall:</b> Press <kbd>B</kbd> or <kbd>Space</kbd> to Bid, <kbd>P</kbd> to Pass, <kbd>C</kbd> to switch 3D Camera.</p>
          </div>`;
        dlg.showModal();
        dlg.querySelector('#closeDlg').onclick = () => dlg.close();
      });
    }

    const btnSettings = document.getElementById('btnSettings');
    if (btnSettings && dlg) {
      btnSettings.addEventListener('click', () => {
        const s = getSettings();
        dlg.className = '';
        dlg.innerHTML = `
          <div class="between" style="margin-bottom:14px">
            <h2>Hall &amp; Sound Settings</h2>
            <button class="btn sm line" id="closeDlg">Done</button>
          </div>
          <label class="switch-row"><span><b>Light Theme</b><small>Pale sky theme vs dark evening hall</small></span><input type="checkbox" data-k="light" ${s.light ? 'checked' : ''}></label>
          <label class="switch-row"><span><b>Sound Effects</b><small>Bid chimes and gavel hammer</small></span><input type="checkbox" data-k="sound" ${s.sound ? 'checked' : ''}></label>
          <label class="switch-row"><span><b>Auctioneer Voice</b><small>Speaks player calls and sales</small></span><input type="checkbox" data-k="voice" ${s.voice ? 'checked' : ''}></label>
          <label class="switch-row"><span><b>Hall Crowd</b><small>Applause and cheers on big sales</small></span><input type="checkbox" data-k="crowd" ${s.crowd ? 'checked' : ''}></label>
          <label class="switch-row"><span><b>3D Arena Hall</b><small>Interactive multi-angle stage &amp; drone</small></span><input type="checkbox" data-k="hall3d" ${s.hall3d ? 'checked' : ''}></label>
        `;
        dlg.showModal();
        dlg.querySelectorAll('input[type="checkbox"]').forEach(cb => {
          cb.onchange = () => {
            const next = getSettings();
            next[cb.dataset.k] = cb.checked;
            saveSettings(next);
            applyTheme();
            if (!cb.checked && cb.dataset.k === 'voice') SoundEngine.hush();
            window.dispatchEvent(new CustomEvent('gb:settings-change', { detail: next }));
          };
        });
        dlg.querySelector('#closeDlg').onclick = () => dlg.close();
      });
    }

    // Update top nav room links if user has an active room in localStorage
    const last = getLastRoom();
    if (last) {
      document.querySelectorAll('a[data-room-link]').forEach(a => {
        const base = a.dataset.roomLink;
        if (base === 'room') a.href = `/room/${last}`;
        if (base === 'squad') a.href = `/squad/${last}`;
        if (base === 'season') a.href = `/season/${last}`;
        if (base === 'teams') a.href = `/teams?room=${last}`;
        if (base === 'players') a.href = `/players?room=${last}`;
      });
    }
  }

  return {
    getSettings, saveSettings, applyTheme, toast, formatMoney,
    paddleSvg, contrastInk, getStars, toggleStar, getSession, saveSession, getLastRoom, loadSeed, wireChrome
  };
})();

document.addEventListener('DOMContentLoaded', () => Core.wireChrome());

