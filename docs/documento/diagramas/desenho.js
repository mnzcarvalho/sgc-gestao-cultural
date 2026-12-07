// Pequeno desenhista de diagramas (UML e BPMN) em SVG, para gerar as figuras do relatório.
const NS = 'http://www.w3.org/2000/svg';
const svg = document.getElementById('d');
const el = (tag, attrs, pai = svg) => { const e = document.createElementNS(NS, tag); for (const k in attrs) e.setAttribute(k, attrs[k]); pai.appendChild(e); return e; };
const texto = (x, y, t, o = {}) => { const e = el('text', { x, y, 'font-family': o.mono ? 'Consolas, monospace' : 'Arial, sans-serif', 'font-size': o.size || 15, 'font-weight': o.bold ? 700 : 400, 'font-style': o.italic ? 'italic' : 'normal', 'text-anchor': o.anchor || 'start', fill: o.cor || '#111', 'dominant-baseline': 'middle' }); e.textContent = t; return e; };
const medir = (t, o = {}) => { const e = texto(-9999, -9999, t, o); const w = e.getBBox().width; e.remove(); return w; };
const formas = {};

// Defs: setas
const defs = el('defs', {});
const marca = (id, d, fill, w = 12, h = 12, rx = 11, ry = 6) => { const m = el('marker', { id, markerWidth: w, markerHeight: h, refX: rx, refY: ry, orient: 'auto', markerUnits: 'userSpaceOnUse' }, defs); el('path', { d, fill, stroke: '#111', 'stroke-width': 1.3 }, m); };
marca('seta', 'M0,0 L12,6 L0,12', 'none');
marca('setaCheia', 'M0,1 L11,6 L0,11 Z', '#111');
marca('heranca', 'M0,0 L14,8 L0,16 Z', '#fff', 16, 16, 14, 8);
marca('losango', 'M0,6 L8,0 L16,6 L8,12 Z', '#111', 18, 12, 16, 6);

// Classe UML: nome, atributos, métodos
function classe(id, x, y, nome, atributos = [], metodos = [], o = {}) {
  const linhas = [...atributos, ...metodos];
  const larg = Math.max(medir(nome, { bold: true, size: 16 }) + 30, ...linhas.map(l => medir(l, { mono: true, size: 13 }) + 22), o.min || 170);
  const lh = 19, cab = o.estereotipo ? 46 : 32;
  const hA = atributos.length ? atributos.length * lh + 10 : 10, hM = metodos.length ? metodos.length * lh + 10 : (o.semMetodos ? 0 : 10);
  const alt = cab + hA + hM;
  el('rect', { x, y, width: larg, height: alt, fill: '#fff', stroke: '#111', 'stroke-width': 1.4 });
  el('rect', { x, y, width: larg, height: cab, fill: o.cor || '#eef3fb', stroke: '#111', 'stroke-width': 1.4 });
  if (o.estereotipo) texto(x + larg / 2, y + 14, '«' + o.estereotipo + '»', { anchor: 'middle', size: 12, italic: true });
  texto(x + larg / 2, y + cab - 15, nome, { anchor: 'middle', bold: true, size: 16 });
  atributos.forEach((a, i) => texto(x + 10, y + cab + 6 + lh * i + lh / 2, a, { mono: true, size: 13 }));
  if (!o.semMetodos) el('line', { x1: x, y1: y + cab + hA, x2: x + larg, y2: y + cab + hA, stroke: '#111', 'stroke-width': 1.2 });
  metodos.forEach((m, i) => texto(x + 10, y + cab + hA + 6 + lh * i + lh / 2, m, { mono: true, size: 13 }));
  return formas[id] = { x, y, w: larg, h: alt, tipo: 'ret' };
}

// Ponto na borda de uma forma, na direção de (px,py)
function borda(f, px, py) {
  const cx = f.x + f.w / 2, cy = f.y + f.h / 2, dx = px - cx, dy = py - cy;
  if (f.tipo === 'elipse') { const a = f.w / 2, b = f.h / 2, t = 1 / Math.sqrt((dx * dx) / (a * a) + (dy * dy) / (b * b)); return [cx + dx * t, cy + dy * t]; }
  const sx = dx === 0 ? Infinity : (f.w / 2) / Math.abs(dx), sy = dy === 0 ? Infinity : (f.h / 2) / Math.abs(dy), s = Math.min(sx, sy);
  return [cx + dx * s, cy + dy * s];
}
function centro(f) { return [f.x + f.w / 2, f.y + f.h / 2]; }

// Ligação reta entre duas formas, com rótulos opcionais nas pontas
function ligar(a, b, o = {}) {
  const A = formas[a], B = formas[b];
  const [ax, ay] = o.de || centro(A), [bx, by] = o.para || centro(B);
  const p1 = o.p1 || borda(A, bx, by), p2 = o.p2 || borda(B, ax, ay);
  const at = { x1: p1[0], y1: p1[1], x2: p2[0], y2: p2[1], stroke: '#111', 'stroke-width': 1.4 };
  if (o.tracejado) at['stroke-dasharray'] = '7 5';
  if (o.fim) at['marker-end'] = 'url(#' + o.fim + ')';
  if (o.inicio) at['marker-start'] = 'url(#' + o.inicio + ')';
  el('line', at);
  const ang = Math.atan2(p2[1] - p1[1], p2[0] - p1[0]);
  const rot = (p, t, s) => { if (!t) return; const nx = -Math.sin(ang) * 12, ny = Math.cos(ang) * 12; texto(p[0] + Math.cos(ang) * 26 * s + nx, p[1] + Math.sin(ang) * 26 * s + ny, t, { size: 13, anchor: 'middle' }); };
  rot(p1, o.m1, 1); rot(p2, o.m2, -1);
  if (o.rotulo) { const fundo = el('rect', {}); const t = texto((p1[0] + p2[0]) / 2, (p1[1] + p2[1]) / 2, o.rotulo, { size: 13, anchor: 'middle', italic: true }); const bb = t.getBBox(); Object.entries({ x: bb.x - 3, y: bb.y - 1, width: bb.width + 6, height: bb.height + 2, fill: '#fff' }).forEach(([k, v]) => fundo.setAttribute(k, v)); }
}

// Caso de uso (elipse)
function caso(id, x, y, t, w = 250, h = 58) {
  el('ellipse', { cx: x + w / 2, cy: y + h / 2, rx: w / 2, ry: h / 2, fill: '#fff', stroke: '#111', 'stroke-width': 1.4 });
  const partes = quebrar(t, w - 40, 14);
  partes.forEach((p, i) => texto(x + w / 2, y + h / 2 + (i - (partes.length - 1) / 2) * 17, p, { anchor: 'middle', size: 14 }));
  return formas[id] = { x, y, w, h, tipo: 'elipse' };
}
// Ator (boneco)
function ator(id, x, y, nome) {
  const g = { stroke: '#111', 'stroke-width': 1.6, fill: 'none' };
  el('circle', { cx: x, cy: y + 12, r: 12, ...g, fill: '#fff' });
  el('line', { x1: x, y1: y + 24, x2: x, y2: y + 60, ...g }); el('line', { x1: x - 20, y1: y + 36, x2: x + 20, y2: y + 36, ...g });
  el('line', { x1: x, y1: y + 60, x2: x - 16, y2: y + 86, ...g }); el('line', { x1: x, y1: y + 60, x2: x + 16, y2: y + 86, ...g });
  const partes = quebrar(nome, 170, 14);
  partes.forEach((p, i) => texto(x, y + 102 + i * 17, p, { anchor: 'middle', size: 14, bold: true }));
  return formas[id] = { x: x - 22, y: y, w: 44, h: 88, tipo: 'ret' };
}
function quebrar(t, max, size) { const pal = t.split(' '); const out = []; let l = ''; for (const p of pal) { const n = l ? l + ' ' + p : p; if (medir(n, { size }) > max && l) { out.push(l); l = p; } else l = n; } out.push(l); return out; }

// BPMN: tarefa, evento, gateway, raias
function tarefa(id, x, y, t, w = 150, h = 66) {
  el('rect', { x, y, width: w, height: h, rx: 10, fill: '#fff', stroke: '#111', 'stroke-width': 1.5 });
  const partes = quebrar(t, w - 16, 13); partes.forEach((p, i) => texto(x + w / 2, y + h / 2 + (i - (partes.length - 1) / 2) * 16, p, { anchor: 'middle', size: 13 }));
  return formas[id] = { x, y, w, h, tipo: 'ret' };
}
function evento(id, cx, cy, tipo, rotulo) {
  el('circle', { cx, cy, r: 20, fill: '#fff', stroke: '#111', 'stroke-width': tipo === 'fim' ? 4 : 1.6 });
  if (rotulo) quebrar(rotulo, 110, 12).forEach((p, i) => texto(cx, cy + 34 + i * 14, p, { anchor: 'middle', size: 12 }));
  return formas[id] = { x: cx - 20, y: cy - 20, w: 40, h: 40, tipo: 'elipse' };
}
function gateway(id, cx, cy, rotulo) {
  el('path', { d: `M${cx},${cy - 28} L${cx + 28},${cy} L${cx},${cy + 28} L${cx - 28},${cy} Z`, fill: '#fff', stroke: '#111', 'stroke-width': 1.5 });
  texto(cx, cy, 'X', { anchor: 'middle', size: 18, bold: true });
  if (rotulo) quebrar(rotulo, 120, 12).forEach((p, i) => texto(cx, cy - 42 - i * 14, p, { anchor: 'middle', size: 12 }));
  return formas[id] = { x: cx - 28, y: cy - 28, w: 56, h: 56, tipo: 'losango' };
}
// Fluxo ortogonal entre pontos (lista de pontos intermediários opcional)
function fluxo(a, b, o = {}) {
  const A = formas[a], B = formas[b];
  const pts = [];
  const sai = o.sai || 'd', entra = o.entra || 'e';
  const ponto = (f, lado) => ({ d: [f.x + f.w, f.y + f.h / 2], e: [f.x, f.y + f.h / 2], c: [f.x + f.w / 2, f.y], b: [f.x + f.w / 2, f.y + f.h] })[lado];
  const p1 = ponto(A, sai), p2 = ponto(B, entra);
  pts.push(p1); (o.via || []).forEach(v => pts.push(v));
  if (!o.via) { if (p1[1] !== p2[1] && p1[0] !== p2[0]) { if (sai === 'd' || sai === 'e') { const mx = o.mx ?? (p1[0] + p2[0]) / 2; pts.push([mx, p1[1]], [mx, p2[1]]); } else { const my = o.my ?? (p1[1] + p2[1]) / 2; pts.push([p1[0], my], [p2[0], my]); } } }
  pts.push(p2);
  el('polyline', { points: pts.map(p => p.join(',')).join(' '), fill: 'none', stroke: '#111', 'stroke-width': 1.5, 'stroke-dasharray': o.msg ? '6 5' : '', 'marker-end': 'url(#setaCheia)' });
  if (o.rotulo) { const p = o.posRot || [(pts[0][0] + pts[1][0]) / 2, (pts[0][1] + pts[1][1]) / 2 - 10]; const t = texto(p[0], p[1], o.rotulo, { size: 12, anchor: 'middle', bold: true }); }
}
function raia(x, y, w, h, nome, cor) {
  el('rect', { x, y, width: w, height: h, fill: cor || '#fff', stroke: '#111', 'stroke-width': 1.5 });
  el('rect', { x, y, width: 44, height: h, fill: '#f1ede6', stroke: '#111', 'stroke-width': 1.5 });
  const t = texto(x + 22, y + h / 2, nome, { anchor: 'middle', size: 14, bold: true }); t.setAttribute('transform', `rotate(-90 ${x + 22} ${y + h / 2})`);
}
