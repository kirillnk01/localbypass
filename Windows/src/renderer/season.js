/* Сезонные эффекты: дождь осенью, снег и сугробы зимой. Логика совпадает с Android. */
(function () {
  const canvas = document.createElement('canvas');
  canvas.id = 'seasonCanvas';
  canvas.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;pointer-events:none;z-index:-1';
  document.body.prepend(canvas);
  const ctx = canvas.getContext('2d');
  let mode = 'auto', effects = 'mid', reduce = false, season = 'default', raf = 0;
  const t0 = performance.now();

  function resize() {
    const dpr = window.devicePixelRatio || 1;
    canvas.width = innerWidth * dpr;
    canvas.height = innerHeight * dpr;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  function currentSeason(m, month) {
    if (m === 'autumn' || m === 'winter' || m === 'default') return m;
    if ([12, 1, 2].includes(month)) return 'winter';
    if ([9, 10, 11].includes(month)) return 'autumn';
    return 'default';
  }
  function factor() { return effects === 'low' ? 0.5 : effects === 'high' ? 1.6 : 1; }

  function drawRain(t, f, w, h) {
    for (let layer = 0; layer < 3; layer++) {
      const speed = 520 + layer * 280, len = 12 + layer * 7;
      const alpha = 0.16 + layer * 0.1, stroke = 0.7 + layer * 0.5;
      const count = Math.round((40 + layer * 30) * f);
      ctx.strokeStyle = `rgba(214,236,255,${alpha})`;
      ctx.lineWidth = stroke;
      ctx.lineCap = 'round';
      ctx.beginPath();
      for (let i = 0; i < count; i++) {
        const x = ((i * 97.3 + layer * 31 + t * (8 + layer * 6)) % w + w) % w;
        const y = (((i * 211.7 * (layer + 1)) % h) + t * speed) % h;
        ctx.moveTo(x, y);
        ctx.lineTo(x - len * 0.32, y + len);
      }
      ctx.stroke();
    }
  }

  function drawSnow(t, f, w, h) {
    for (let layer = 0; layer < 3; layer++) {
      const speed = 26 + layer * 24, radius = 1.3 + layer * 1.2;
      const alpha = 0.45 + layer * 0.18, count = Math.round((36 + layer * 22) * f);
      ctx.fillStyle = `rgba(255,255,255,${alpha})`;
      for (let i = 0; i < count; i++) {
        const sway = reduce ? 0 : Math.sin(t * 0.8 + i * 1.7) * (10 + layer * 6);
        const x = (((i * 53.1 + layer * 17 + sway) % w) + w) % w;
        const y = (i * 29.3 + layer * 11 + t * speed) % (h * 0.82);
        ctx.beginPath();
        ctx.arc(x, y, radius, 0, Math.PI * 2);
        ctx.fill();
      }
    }
    const growth = reduce ? 1 : Math.min(1, t / 30);
    drawDrifts(w, h, growth);
  }

  function drawDrifts(w, h, growth) {
    const k = Math.PI;
    const crest = (x, base, amp, phase) =>
      base - amp * (0.6 * Math.sin((x / w) * 2 * k + phase) + 0.4 * Math.sin((x / w) * 5 * k + phase * 2));
    const mound = (base, amp, phase, colors) => {
      const g = ctx.createLinearGradient(0, base - 30, 0, h);
      g.addColorStop(0, colors[0]);
      g.addColorStop(1, colors[1]);
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.moveTo(0, h);
      for (let x = 0; x <= w; x += 6) ctx.lineTo(x, crest(x, base, amp, phase));
      ctx.lineTo(w, h);
      ctx.closePath();
      ctx.fill();
    };
    const back = h - 40 - 150 * growth, front = h - 8 - 70 * growth;
    mound(back, 26 * growth + 4, 0.9, ['#E6F1FB', '#AFCBE6']);
    mound(front, 18 * growth + 3, 0.2, ['#FFFFFF', '#D5E6F5']);
  }

  function frame(now) {
    raf = requestAnimationFrame(frame);
    const w = innerWidth, h = innerHeight;
    ctx.clearRect(0, 0, w, h);
    const t = reduce ? 0 : (now - t0) / 1000;
    if (season === 'autumn') drawRain(t, factor(), w, h);
    else drawSnow(t, factor(), w, h);
  }

  let batt = null, last = {};
  if (navigator.getBattery) {
    navigator.getBattery().then((b) => {
      batt = b;
      const again = () => window.applySeason(last);
      b.addEventListener('levelchange', again);
      b.addEventListener('chargingchange', again);
    }).catch(() => {});
  }

  window.applySeason = function (st) {
    last = st;
    mode = st.season || 'auto';
    effects = st.effects || 'mid';
    reduce = !!st.reduceMotion;
    season = currentSeason(mode, new Date().getMonth() + 1);
    const saver = st.batterySaver !== false && !!batt && !batt.charging && batt.level < 0.2;
    const active = season !== 'default' && effects !== 'off' && !saver;
    if (active && !raf) raf = requestAnimationFrame(frame);
    if (!active && raf) { cancelAnimationFrame(raf); raf = 0; }
    if (!active) ctx.clearRect(0, 0, innerWidth, innerHeight);
  };
})();
