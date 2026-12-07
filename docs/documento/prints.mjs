// Tira os prints do Manual do Usuário com o Chrome headless (protocolo DevTools), sem bibliotecas externas.
// Uso: node prints.mjs   (o SGC precisa estar rodando em http://localhost:8082 com o perfil demo)
import { spawn } from 'node:child_process';
import { writeFileSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const BASE = 'http://localhost:8082';
const SAIDA = new URL('./manual/', import.meta.url);
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PORTA = 9333;
const dados = mkdtempSync(join(tmpdir(), 'sgc-prints-'));
const chrome = spawn(CHROME, ['--headless=new', `--remote-debugging-port=${PORTA}`, `--user-data-dir=${dados}`, '--hide-scrollbars', '--window-size=1440,900', 'about:blank']);
const espera = ms => new Promise(r => setTimeout(r, ms));

let alvos;
for (let i = 0; i < 40; i++) { try { alvos = await (await fetch(`http://127.0.0.1:${PORTA}/json/list`)).json(); if (alvos.length) break; } catch { } await espera(250); }
const pagina = alvos.find(a => a.type === 'page');
const ws = new WebSocket(pagina.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pend = new Map(); const ouvintes = [];
ws.addEventListener('message', ev => { const m = JSON.parse(ev.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } else if (m.method) ouvintes.forEach(f => f(m)); });
const cmd = (method, params = {}) => new Promise(r => { const id = ++seq; pend.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const avaliar = async js => { const r = await cmd('Runtime.evaluate', { expression: js, awaitPromise: true, returnByValue: true }); if (r.result?.exceptionDetails) console.log('ERRO JS', r.result.exceptionDetails.text, r.result.exceptionDetails.exception?.description); return r.result?.result?.value; };
await cmd('Page.enable'); await cmd('Runtime.enable');
await cmd('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false });

const carregou = () => new Promise(r => { const f = m => { if (m.method === 'Page.loadEventFired') { ouvintes.splice(ouvintes.indexOf(f), 1); r(); } }; ouvintes.push(f); });
async function ir(caminho) { const p = carregou(); await cmd('Page.navigate', { url: BASE + caminho }); await p; await preparar(); }
async function preparar() {
  await avaliar(`document.fonts.ready.then(() => { const s = document.createElement('style'); s.textContent = '*,*::before,*::after{animation:none!important;transition:none!important}'; document.head.appendChild(s); return true; })`);
  await espera(300);
}
// Marca elementos com número (círculo vermelho) e contorno. alvo: seletor CSS ou 'texto:...'
async function marcar(lista) {
  await avaliar(`(() => {
    const achar = alvo => {
      if (alvo.startsWith('texto:')) { const t = alvo.slice(6); const cands = [...document.querySelectorAll('a,button,label,summary,h1,h2,h3,th,legend,span,p,b,strong')].filter(e => e.offsetParent !== null && e.textContent.trim().replace(/\s+/g,' ').startsWith(t)); cands.sort((a,b) => a.textContent.length - b.textContent.length); return cands[0]; }
      return [...document.querySelectorAll(alvo)].find(e => e.offsetParent !== null || e.getClientRects().length);
    };
    const faltou = [];
    ${JSON.stringify(lista)}.forEach(([alvo, n, lado]) => {
      const e = achar(alvo); if (!e) { faltou.push(alvo); return; }
      const r = e.getBoundingClientRect(), sx = scrollX, sy = scrollY;
      const caixa = document.createElement('div');
      Object.assign(caixa.style, { position: 'absolute', left: (r.left + sx - 5) + 'px', top: (r.top + sy - 5) + 'px', width: (r.width + 10) + 'px', height: (r.height + 10) + 'px', border: '3px solid #e11d48', borderRadius: '8px', zIndex: 99998, pointerEvents: 'none' });
      const bola = document.createElement('div'); bola.textContent = n;
      const esq = lado === 'c' ? r.left + sx + r.width / 2 - 15 : lado === 'd' ? r.right + sx + 10 : r.left + sx - 40;
      const topo = lado === 'c' ? r.top + sy - 44 : r.top + sy + r.height / 2 - 15;
      Object.assign(bola.style, { position: 'absolute', left: Math.max(4, esq) + 'px', top: topo + 'px', width: '30px', height: '30px', borderRadius: '50%', background: '#e11d48', color: '#fff', font: '700 17px Arial', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 99999, boxShadow: '0 0 0 3px #fff' });
      document.body.append(caixa, bola);
    });
    return faltou;
  })()`).then(f => f && f.length && console.log('  não achei:', f.join(', ')));
}
async function rolar(alvo) { await avaliar(`(() => { const e = document.querySelector(${JSON.stringify(alvo)}); if (e) e.scrollIntoView({block:'start'}); window.scrollBy(0, -20); })()`); await espera(150); }
async function foto(nome) { const r = await cmd('Page.captureScreenshot', { format: 'png' }); writeFileSync(new URL(nome + '.png', SAIDA), Buffer.from(r.result.data, 'base64')); console.log('ok', nome); }
async function entrar(email) {
  await ir('/login');
  await avaliar(`(() => { document.querySelector('[name=username]').value = ${JSON.stringify(email)}; document.querySelector('[name=password]').value = 'teste123'; return true; })()`);
  const p = carregou(); await avaliar(`document.querySelector('form [type=submit]').closest('form').submit()`); await p; await preparar();
}
async function idProjeto(nome) { await ir("/projetos"); return avaliar(`(() => { const a = [...document.querySelectorAll("a")].find(a => a.getAttribute("href") && a.getAttribute("href").startsWith("/projetos/") && a.textContent.includes(${JSON.stringify(nome)})); return a ? a.getAttribute("href").split("/")[2] : null; })()`); }

const roteiro = (await import(new URL('./roteiro.mjs', import.meta.url))).default;
try { await roteiro({ ir, marcar, foto, entrar, idProjeto, avaliar, rolar, espera }); }
catch (e) { console.error(e); }
finally { ws.close(); chrome.kill(); }
