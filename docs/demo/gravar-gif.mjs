// Grava docs/demo/sgc-demo.gif: um passeio pelas principais páginas do SGC, para o README.
// Usa o Chrome headless (protocolo DevTools) e um codificador GIF próprio, sem bibliotecas externas.
// Uso: node docs/demo/gravar-gif.mjs   (o SGC precisa estar rodando em http://localhost:8082 com os dados de demonstração)
import { spawn } from 'node:child_process';
import { writeFileSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = 'http://localhost:8082';
const SAIDA = fileURLToPath(new URL('./sgc-demo.gif', import.meta.url));
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PORTA = 9335;
const W = 1280, H = 800;          // janela do navegador
const GW = 960, GH = 600;         // tamanho do GIF
const EMAIL = 'teste1@sgc.com', SENHA = 'teste123', PROJETO = 'Festival Frevo na Rua 2025';

// ---------- navegador ----------
const chrome = spawn(CHROME, ['--headless=new', `--remote-debugging-port=${PORTA}`, `--user-data-dir=${mkdtempSync(join(tmpdir(), 'sgc-gif-'))}`, '--hide-scrollbars', `--window-size=${W},${H}`, 'about:blank']);
const espera = ms => new Promise(r => setTimeout(r, ms));
let alvos;
for (let i = 0; i < 40; i++) { try { alvos = await (await fetch(`http://127.0.0.1:${PORTA}/json/list`)).json(); if (alvos.length) break; } catch { } await espera(250); }
async function conectar(url) {
  const ws = new WebSocket(url); await new Promise(r => ws.addEventListener('open', r, { once: true }));
  let seq = 0; const pend = new Map(), ouv = [];
  ws.addEventListener('message', ev => { const m = JSON.parse(ev.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } else if (m.method) ouv.forEach(f => f(m)); });
  const cmd = (method, params = {}) => new Promise(r => { const id = ++seq; pend.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
  const js = async c => { const r = await cmd('Runtime.evaluate', { expression: c, awaitPromise: true, returnByValue: true }); if (r.result?.exceptionDetails) throw new Error(r.result.exceptionDetails.exception?.description); return r.result?.result?.value; };
  return { ws, cmd, js, ouv };
}
const pag = await conectar(alvos.find(a => a.type === 'page').webSocketDebuggerUrl);
await pag.cmd('Page.enable'); await pag.cmd('Runtime.enable');
await pag.cmd('Emulation.setDeviceMetricsOverride', { width: W, height: H, deviceScaleFactor: 1, mobile: false });
// segunda aba: só para reduzir as capturas e ler os pixels num canvas
const novo = await (await fetch(`http://127.0.0.1:${PORTA}/json/new?about:blank`, { method: 'PUT' })).json();
const tela = await conectar(novo.webSocketDebuggerUrl);
await tela.cmd('Runtime.enable');
await pag.cmd('Page.bringToFront');

const carregou = () => new Promise(r => { const f = m => { if (m.method === 'Page.loadEventFired') { pag.ouv.splice(pag.ouv.indexOf(f), 1); r(); } }; pag.ouv.push(f); });
async function ir(caminho) {
  const p = carregou(); await pag.cmd('Page.navigate', { url: BASE + caminho }); await p;
  await pag.js(`document.fonts.ready.then(() => true)`); await espera(900); // deixa as animações de entrada terminarem
}
async function pixels() {
  const r = await pag.cmd('Page.captureScreenshot', { format: 'png' });
  if (!r.result) throw new Error('captura falhou: ' + JSON.stringify(r.error));
  const png = r.result.data;
  const b64 = await tela.js(`(async () => {
    const img = new Image(); img.src = 'data:image/png;base64,${png}'; await img.decode();
    const c = new OffscreenCanvas(${GW}, ${GH}); const x = c.getContext('2d'); x.imageSmoothingQuality = 'high';
    x.drawImage(img, 0, 0, ${GW}, ${GH});
    const d = x.getImageData(0, 0, ${GW}, ${GH}).data; let s = '';
    for (let i = 0; i < d.length; i += 0x8000) s += String.fromCharCode.apply(null, d.subarray(i, i + 0x8000));
    return btoa(s); })()`);
  return Buffer.from(b64, 'base64');
}

// ---------- roteiro ----------
const quadros = []; // { rgba, atraso (centésimos de segundo) }
const segurar = async cs => quadros.push({ rgba: await pixels(), atraso: cs });
async function rolarSuave(ate, passos = 8) {
  for (let i = 1; i <= passos; i++) {
    await pag.js(`window.scrollTo(0, ${Math.round(ate * i / passos)})`); await espera(60);
    quadros.push({ rgba: await pixels(), atraso: i === passos ? 160 : 6 });
  }
}

try {
  await ir('/inicio'); await segurar(220); await rolarSuave(620);
  await ir('/login');
  await pag.js(`(() => { document.querySelector('[name=username]').value = ${JSON.stringify(EMAIL)}; document.querySelector('[name=password]').value = ${JSON.stringify(SENHA)}; return true; })()`);
  await segurar(110);
  const p = carregou(); await pag.js(`document.querySelector('[name=username]').form.submit()`); await p; await espera(900);
  await segurar(230);                                             // Home com alertas
  await ir('/projetos'); await segurar(170);
  const id = await pag.js(`(() => { const a = [...document.querySelectorAll('a[href^="/projetos/"]')].find(a => a.textContent.includes(${JSON.stringify(PROJETO)})); return a ? a.getAttribute('href').split('/')[2] : null; })()`);
  if (!id) throw new Error('projeto de demonstração não encontrado');
  await ir(`/projetos/${id}`); await segurar(200);
  await ir(`/projetos/${id}/tarefas`); await segurar(220);
  await ir(`/projetos/${id}/orcamento`); await segurar(200);
  await ir('/editais-pe'); await segurar(220);
  await ir(`/chat/projetos/${id}`); await segurar(200);
} finally {
  pag.ws.close(); tela.ws.close(); chrome.kill();
}

// ---------- paleta (256 cores tiradas das próprias telas) ----------
const bin = (r, g, b) => ((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3);
const soma = new Map();
for (const q of quadros) for (let i = 0; i < q.rgba.length; i += 4 * 3) {
  const k = bin(q.rgba[i], q.rgba[i + 1], q.rgba[i + 2]);
  const s = soma.get(k) || [0, 0, 0, 0]; s[0] += q.rgba[i]; s[1] += q.rgba[i + 1]; s[2] += q.rgba[i + 2]; s[3]++; soma.set(k, s);
}
const cores = [...soma.values()].sort((a, b) => b[3] - a[3]).slice(0, 255).map(s => [s[0] / s[3], s[1] / s[3], s[2] / s[3]].map(Math.round));
const paleta = [[0, 0, 0], ...cores]; while (paleta.length < 256) paleta.push([0, 0, 0]); // índice 0 = transparente
const mapa = new Int16Array(32768).fill(-1);
function indice(r, g, b) {
  const k = bin(r, g, b); if (mapa[k] >= 0) return mapa[k];
  const cr = ((k >> 10) << 3) + 4, cg = (((k >> 5) & 31) << 3) + 4, cb = ((k & 31) << 3) + 4;
  let melhor = 1, dist = Infinity;
  for (let i = 1; i <= cores.length; i++) { const [pr, pg, pb] = paleta[i]; const d = 2 * (pr - cr) ** 2 + 4 * (pg - cg) ** 2 + 3 * (pb - cb) ** 2; if (d < dist) { dist = d; melhor = i; } }
  return (mapa[k] = melhor);
}

// ---------- LZW do GIF ----------
function lzw(indices) {
  const minimo = 8, limpar = 256, fim = 257, saida = []; let acum = 0, nbits = 0, tam = minimo + 1, prox = 258;
  let dic = new Map();
  const escrever = c => { acum |= c << nbits; nbits += tam; while (nbits >= 8) { saida.push(acum & 255); acum >>>= 8; nbits -= 8; } };
  escrever(limpar);
  let atual = indices[0];
  for (let i = 1; i < indices.length; i++) {
    const k = indices[i], chave = atual * 4096 + k, achado = dic.get(chave);
    if (achado !== undefined) { atual = achado; continue; }
    escrever(atual);
    if (prox < 4096) { dic.set(chave, prox++); if (prox > (1 << tam) && tam < 12) tam++; }
    else { escrever(limpar); dic = new Map(); tam = minimo + 1; prox = 258; }
    atual = k;
  }
  escrever(atual); escrever(fim);
  if (nbits > 0) saida.push(acum & 255);
  const blocos = [minimo];
  for (let i = 0; i < saida.length; i += 255) { const b = saida.slice(i, i + 255); blocos.push(b.length, ...b); }
  blocos.push(0);
  return Buffer.from(blocos);
}

// ---------- arquivo ----------
const partes = [];
const u16 = n => [n & 255, n >> 8];
partes.push(Buffer.from('GIF89a'), Buffer.from([...u16(GW), ...u16(GH), 0xF7, 0, 0]), Buffer.from(paleta.flat()));
partes.push(Buffer.from([0x21, 0xFF, 11, ...Buffer.from('NETSCAPE2.0'), 3, 1, 0, 0, 0])); // repete sempre
let anterior = null;
for (const [n, q] of quadros.entries()) {
  const idx = new Uint8Array(GW * GH);
  for (let p = 0, i = 0; p < idx.length; p++, i += 4) idx[p] = indice(q.rgba[i], q.rgba[i + 1], q.rgba[i + 2]);
  const desenho = new Uint8Array(idx);
  if (anterior) for (let p = 0; p < idx.length; p++) if (idx[p] === anterior[p]) desenho[p] = 0; // só o que mudou
  anterior = idx;
  partes.push(Buffer.from([0x21, 0xF9, 4, (1 << 2) | (n ? 1 : 0), ...u16(q.atraso), 0, 0]));
  partes.push(Buffer.from([0x2C, 0, 0, 0, 0, ...u16(GW), ...u16(GH), 0]), lzw(desenho));
}
partes.push(Buffer.from([0x3B]));
const gif = Buffer.concat(partes);
writeFileSync(SAIDA, gif);
console.log(`ok: ${SAIDA}  ${quadros.length} quadros, ${(gif.length / 1024 / 1024).toFixed(2)} MB`);
