export class Hall3D {
  constructor(canvas, onPickTeam) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.onPickTeam = onPickTeam;
    this.cam = 'stage'; // stage, mine, drone, back
    this.state = null;
    this.myTeam = 'CSK';
    this.t = 0;
    this.hitBoxes = [];
    this.raf = null;

    canvas.addEventListener('click', e => {
      const rect = canvas.getBoundingClientRect();
      const x = (e.clientX - rect.left) * (canvas.width / rect.width);
      const y = (e.clientY - rect.top) * (canvas.height / rect.height);
      for (const hb of this.hitBoxes) {
        if (x >= hb.x - hb.r && x <= hb.x + hb.r && y >= hb.y - hb.r && y <= hb.y + hb.r) {
          this.onPickTeam?.(hb.code);
          break;
        }
      }
    });
  }

  setCamera(cam) {
    this.cam = cam;
  }

  nextCamera() {
    const cams = ['stage', 'mine', 'drone', 'back'];
    this.cam = cams[(cams.indexOf(this.cam) + 1) % cams.length];
    return this.cam;
  }

  update(state, myTeam) {
    this.state = state;
    this.myTeam = myTeam || 'CSK';
  }

  start() {
    const loop = () => {
      this.t += 0.02;
      this.draw();
      this.raf = requestAnimationFrame(loop);
    };
    this.raf = requestAnimationFrame(loop);
  }

  stop() {
    if (this.raf) cancelAnimationFrame(this.raf);
  }

  draw() {
    const c = this.canvas;
    const w = c.clientWidth || 800;
    const h = c.clientHeight || 320;
    if (c.width !== w * devicePixelRatio || c.height !== h * devicePixelRatio) {
      c.width = w * devicePixelRatio;
      c.height = h * devicePixelRatio;
    }
    const ctx = this.ctx;
    ctx.save();
    ctx.scale(devicePixelRatio, devicePixelRatio);

    // Hall background gradient
    const bg = ctx.createRadialGradient(w * 0.5, h * 0.22, 20, w * 0.5, h * 0.5, w * 0.7);
    bg.addColorStop(0, '#232e54');
    bg.addColorStop(0.55, '#121624');
    bg.addColorStop(1, '#090b10');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    // Perspective floor grid
    ctx.strokeStyle = 'rgba(255,255,255,0.05)';
    ctx.lineWidth = 1;
    const horizonY = h * 0.34;
    for (let i = -6; i <= 6; i++) {
      ctx.beginPath();
      ctx.moveTo(w * 0.5 + i * 28, horizonY);
      ctx.lineTo(w * 0.5 + i * 115, h);
      ctx.stroke();
    }
    for (let r = 1; r <= 5; r++) {
      const y = horizonY + Math.pow(r / 5, 1.5) * (h - horizonY);
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }

    // Central Auctioneer Stage
    const stageY = this.cam === 'back' ? h * 0.24 : h * 0.30;
    const stageW = this.cam === 'drone' ? 130 : 170;
    ctx.fillStyle = '#1f2433';
    ctx.strokeStyle = '#ffc52e';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.ellipse(w * 0.5, stageY, stageW * 0.55, 22, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();

    // Podium & Auctioneer silhouette
    ctx.fillStyle = '#ffc52e';
    ctx.fillRect(w * 0.5 - 16, stageY - 28, 32, 22);
    ctx.fillStyle = '#fff';
    ctx.beginPath();
    ctx.arc(w * 0.5, stageY - 38, 7, 0, Math.PI * 2);
    ctx.fill();

    const state = this.state;
    const teams = state?.teams || [];
    const leadCode = state?.highestBidderTeam;

    // Draw 10 team tables in an amphitheater arc
    this.hitBoxes = [];
    const count = teams.length || 10;
    const rx = w * (this.cam === 'drone' ? 0.39 : 0.42);
    const ry = h * (this.cam === 'back' ? 0.27 : 0.28);
    const cy = h * (this.cam === 'back' ? 0.62 : 0.58);

    // Rotate arc slightly if camera is focused on 'mine'
    let angleOffset = 0;
    if (this.cam === 'mine' && teams.length) {
      const idx = teams.findIndex(t => t.code === this.myTeam);
      if (idx >= 0) {
        angleOffset = (Math.PI * 0.5) - (0.18 + (idx / (count - 1)) * (Math.PI - 0.36));
      }
    }

    teams.forEach((team, i) => {
      const baseAngle = 0.16 + (i / Math.max(1, count - 1)) * (Math.PI - 0.32);
      const ang = baseAngle + angleOffset * 0.35;
      const x = w * 0.5 - Math.cos(ang) * rx;
      const y = cy + Math.sin(ang) * ry;
      const isLead = team.code === leadCode;
      const isMe = team.code === this.myTeam;

      // Spotlight beam to leading bidder
      if (isLead) {
        const beam = ctx.createLinearGradient(w * 0.5, 0, x, y);
        beam.addColorStop(0, 'rgba(255,197,46,0.02)');
        beam.addColorStop(1, 'rgba(255,197,46,0.28)');
        ctx.fillStyle = beam;
        ctx.beginPath();
        ctx.moveTo(w * 0.5 - 12, 0);
        ctx.lineTo(w * 0.5 + 12, 0);
        ctx.lineTo(x + 34, y);
        ctx.lineTo(x - 34, y);
        ctx.closePath();
        ctx.fill();
      }

      // Table disk
      ctx.save();
      ctx.globalAlpha = team.passed ? 0.45 : 1.0;
      ctx.fillStyle = team.c2 || '#1f2937';
      ctx.strokeStyle = isLead ? '#ffc52e' : (isMe ? '#ffffff' : team.c1);
      ctx.lineWidth = isLead ? 3.5 : (isMe ? 2.5 : 1.8);
      ctx.beginPath();
      ctx.ellipse(x, y, 28, 15, 0, 0, Math.PI * 2);
      ctx.fill();
      ctx.stroke();

      // Team badge
      ctx.fillStyle = team.c1;
      ctx.beginPath();
      ctx.arc(x, y - 10, 12, 0, Math.PI * 2);
      ctx.fill();

      // Raised paddle animation when leading
      if (isLead) {
        const lift = Math.sin(this.t * 4) * 3;
        ctx.fillStyle = '#ffc52e';
        ctx.fillRect(x + 13, y - 34 + lift, 4, 18);
        ctx.beginPath();
        ctx.arc(x + 15, y - 36 + lift, 7, 0, Math.PI * 2);
        ctx.fill();
      }

      ctx.fillStyle = '#ffffff';
      ctx.font = 'bold 10px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText(team.code, x, y - 7);

      if (team.human) {
        ctx.fillStyle = '#ffd766';
        ctx.font = '600 10px sans-serif';
        ctx.fillText(isMe ? 'YOU' : 'HUMAN', x, y + 25);
      }
      ctx.restore();

      this.hitBoxes.push({ code: team.code, x, y: y - 6, r: 28 });
    });

    // Flying Drone Screen
    const droneX = w * 0.5 + Math.cos(this.t * 0.65) * (w * 0.23);
    const droneY = 50 + Math.sin(this.t * 1.3) * 8;
    ctx.fillStyle = 'rgba(15, 20, 32, 0.88)';
    ctx.strokeStyle = 'rgba(255, 197, 46, 0.7)';
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.roundRect(droneX - 98, droneY - 22, 196, 40, 12);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = '#ffc52e';
    ctx.font = 'bold 10px sans-serif';
    ctx.textAlign = 'center';
    if (state?.topSale) {
      ctx.fillText('TOP SALE SO FAR', droneX, droneY - 6);
      ctx.fillStyle = '#ffffff';
      ctx.font = '700 11px sans-serif';
      const cr = state.topSale.price >= 100
        ? `₹${(state.topSale.price / 100).toFixed(2).replace(/0+$/, '').replace(/\.$/, '')} cr`
        : `₹${state.topSale.price} L`;
      ctx.fillText(`${state.topSale.playerName} → ${state.topSale.teamCode} (${cr})`, droneX, droneY + 10);
    } else {
      ctx.fillText('GREATBIDDER ARENA DRONE', droneX, droneY - 6);
      ctx.fillStyle = '#d1d5db';
      ctx.font = '600 11px sans-serif';
      ctx.fillText(`Camera: ${this.cam.toUpperCase()} • Tap any table`, droneX, droneY + 10);
    }

    ctx.restore();
  }
}

