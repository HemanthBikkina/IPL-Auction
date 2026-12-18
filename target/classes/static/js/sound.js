export const SoundEngine = (() => {
  let ctx = null;

  function ensureCtx() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (AC) ctx = new AC();
    }
    if (ctx && ctx.state === 'suspended') {
      ctx.resume().catch(() => {});
    }
    return ctx;
  }

  function getSettings() {
    try {
      return Object.assign({
        light: false,
        sound: true,
        voice: false,
        crowd: true,
        hall3d: true,
        volVoice: 100,
        volCrowd: 75
      }, JSON.parse(localStorage.getItem('gb:settings') || '{}'));
    } catch {
      return { light: false, sound: true, voice: false, crowd: true, hall3d: true, volVoice: 100, volCrowd: 75 };
    }
  }

  function playTone(freq, duration, type = 'sine', gainVal = 0.14) {
    const s = getSettings();
    if (!s.sound) return;
    const ac = ensureCtx();
    if (!ac) return;
    const osc = ac.createOscillator();
    const gain = ac.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, ac.currentTime);
    gain.gain.setValueAtTime(gainVal, ac.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ac.currentTime + duration);
    osc.connect(gain);
    gain.connect(ac.destination);
    osc.start();
    osc.stop(ac.currentTime + duration);
  }

  function bid() {
    playTone(587.33, 0.08, 'triangle', 0.12);
    setTimeout(() => playTone(880, 0.11, 'triangle', 0.1), 50);
  }

  function gavel(count = 1) {
    const s = getSettings();
    if (!s.sound) return;
    for (let i = 0; i < count; i++) {
      setTimeout(() => {
        playTone(135, 0.13, 'square', 0.18);
        playTone(92, 0.16, 'sine', 0.25);
      }, i * 180);
    }
  }

  function crowdCheer(big = false) {
    const s = getSettings();
    if (!s.sound || !s.crowd) return;
    const ac = ensureCtx();
    if (!ac) return;
    const vol = (s.volCrowd / 100) * (big ? 0.18 : 0.09);
    const bufSize = ac.sampleRate * (big ? 1.1 : 0.55);
    const buf = ac.createBuffer(1, bufSize, ac.sampleRate);
    const data = buf.getChannelData(0);
    for (let i = 0; i < bufSize; i++) {
      data[i] = (Math.random() * 2 - 1) * Math.sin((i / bufSize) * Math.PI);
    }
    const src = ac.createBufferSource();
    src.buffer = buf;
    const filter = ac.createBiquadFilter();
    filter.type = 'bandpass';
    filter.frequency.value = big ? 950 : 700;
    const gain = ac.createGain();
    gain.gain.value = vol;
    src.connect(filter);
    filter.connect(gain);
    gain.connect(ac.destination);
    src.start();
  }

  function speak(text) {
    const s = getSettings();
    if (!s.voice || !('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text);
      u.rate = 1.08;
      u.volume = Math.min(1, s.volVoice / 100);
      window.speechSynthesis.speak(u);
    } catch {}
  }

  function hush() {
    if ('speechSynthesis' in window) {
      try { window.speechSynthesis.cancel(); } catch {}
    }
  }

  return { bid, gavel, crowdCheer, speak, hush, getSettings };
})();

