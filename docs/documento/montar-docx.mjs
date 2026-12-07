// Monta o relatório .docx a partir do template da disciplina e dos textos em texto/cap*.md.
// Uso: node montar-docx.mjs <pasta do template descompactado> <saida.docx>
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';
import { tabelas, ordem } from './fontes/dicionario.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const RAIZ = path.resolve(AQUI, '../..');
const [, , TEMPLATE, SAIDA] = process.argv;
const LARGURA = 9070; // largura útil da página A4 com margens 3/2 cm, em twips

// ---------- utilidades XML ----------
const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const FONTE = '<w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial" w:eastAsia="Arial"/>';
const MONO = '<w:rFonts w:ascii="Consolas" w:hAnsi="Consolas" w:cs="Consolas" w:eastAsia="Consolas"/>';

function run(texto, { b = false, i = false, sz = 24, mono = false, caps = false } = {}) {
  const rpr = (mono ? MONO : FONTE) + (b ? '<w:b/><w:bCs/>' : '') + (i ? '<w:i/><w:iCs/>' : '') + (caps ? '<w:caps/>' : '')
    + `<w:color w:val="000000"/><w:sz w:val="${sz}"/><w:szCs w:val="${sz}"/><w:lang w:val="pt-BR"/>`;
  return `<w:r><w:rPr>${rpr}</w:rPr><w:t xml:space="preserve">${esc(texto)}</w:t></w:r>`;
}

/** Texto com **negrito** e *itálico*. */
function inline(texto, base = {}) {
  return texto.split(/(\*\*[^*]+\*\*|\*[^*\s][^*]*\*)/).filter(Boolean).map(t => {
    if (t.startsWith('**')) return run(t.slice(2, -2), { ...base, b: true });
    if (t.startsWith('*') && t.length > 2) return run(t.slice(1, -1), { ...base, i: true });
    return run(t, base);
  }).join('');
}

function par(conteudo, { jc = 'both', recuo = 709, linha = 360, antes = 0, depois = 120, estilo = null, outline = null,
  keepNext = false, ind = null, extra = '', secao = '' } = {}) {
  const ppr = (estilo ? `<w:pStyle w:val="${estilo}"/>` : '') + (keepNext ? '<w:keepNext/>' : '') + extra
    + `<w:spacing w:before="${antes}" w:after="${depois}" w:line="${linha}" w:lineRule="auto"/>`
    + (ind ?? `<w:ind w:left="0" w:right="0" w:firstLine="${recuo}"/>`)
    + `<w:jc w:val="${jc}"/>` + (outline !== null ? `<w:outlineLvl w:val="${outline}"/>` : '') + secao;
  return `<w:p><w:pPr>${ppr}</w:pPr>${conteudo}</w:p>`;
}

// ---------- seções (cabeçalhos do template) ----------
const MARGENS = '<w:pgSz w:w="11909" w:h="16834" w:orient="portrait"/><w:pgMar w:top="1701" w:right="1134" w:bottom="1134" w:left="1701" w:header="720" w:footer="720" w:gutter="0"/>';
const SECAO_ABERTURA = `<w:sectPr><w:headerReference r:id="rId68" w:type="default"/><w:headerReference r:id="rId69" w:type="first"/><w:footerReference r:id="rId70" w:type="default"/><w:footerReference r:id="rId71" w:type="first"/><w:type w:val="nextPage"/>${MARGENS}</w:sectPr>`;
const SECAO_TEXTO = `<w:sectPr><w:headerReference r:id="rId72" w:type="default"/><w:headerReference r:id="rId72" w:type="first"/><w:footerReference r:id="rId74" w:type="default"/><w:footerReference r:id="rId74" w:type="first"/><w:type w:val="nextPage"/>${MARGENS}</w:sectPr>`;

// ---------- imagens ----------
const imagens = []; // {arquivo, rid, alvo}
let docPr = 1000;
function tamanhoPng(arquivo) {
  const b = fs.readFileSync(arquivo);
  return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) };
}
function imagem(rel, larguraCm, borda) {
  const arquivo = path.join(AQUI, rel);
  const { w, h } = tamanhoPng(arquivo);
  let cx = Math.round(larguraCm * 360000);
  let cy = Math.round(cx * h / w);
  const maxCy = 21 * 360000;
  if (cy > maxCy) { cx = Math.round(cx * maxCy / cy); cy = maxCy; }
  const n = imagens.length + 1;
  const rid = `rIdSgc${n}`;
  imagens.push({ arquivo, rid, alvo: `media/sgc${n}.png` });
  const id = docPr++;
  const ln = borda ? '<a:ln w="9525"><a:solidFill><a:srgbClr val="808080"/></a:solidFill></a:ln>' : '';
  return `<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="${cx}" cy="${cy}"/><wp:docPr id="${id}" name="Figura ${id}"/>`
    + '<wp:cNvGraphicFramePr><a:graphicFrameLocks xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" noChangeAspect="1"/></wp:cNvGraphicFramePr>'
    + '<a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">'
    + `<pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:nvPicPr><pic:cNvPr id="${id}" name="${esc(path.basename(rel))}"/><pic:cNvPicPr/></pic:nvPicPr>`
    + `<pic:blipFill><a:blip r:embed="${rid}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>`
    + `<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="${cx}" cy="${cy}"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom>${ln}</pic:spPr></pic:pic>`
    + '</a:graphicData></a:graphic></wp:inline></w:drawing></w:r>';
}

// ---------- blocos ----------
let nFigura = 0, nTabela = 0;
const legendas = [];
const legenda = (texto, keepNext = true) => par(run(texto, { sz: 20 }), { jc: 'center', recuo: 0, linha: 240, antes: 120, depois: 60, keepNext });
const fonte = (texto = 'Fonte: Autoria própria (2026).') => par(run(texto, { sz: 20 }), { jc: 'center', recuo: 0, linha: 240, antes: 60, depois: 240 });

function figura(rel, titulo, larguraCm) {
  nFigura++;
  legendas.push(`Figura ${nFigura} – ${titulo}`);
  const borda = rel.startsWith('manual/') || rel.startsWith('telas/');
  return legenda(`Figura ${nFigura} – ${titulo}`)
    + par(imagem(rel, larguraCm, borda), { jc: 'center', recuo: 0, linha: 240, depois: 0, keepNext: true })
    + fonte();
}

function celula(texto, largura, { cab = false, sz = 20 } = {}) {
  const shd = cab ? '<w:shd w:val="clear" w:color="auto" w:fill="D9D9D9"/>' : '';
  return `<w:tc><w:tcPr><w:tcW w:w="${largura}" w:type="dxa"/>${shd}</w:tcPr>`
    + par(inline(texto, { sz, b: cab }), { jc: 'left', recuo: 0, linha: 240, depois: 0 }) + '</w:tc>';
}

function tabelaXml(linhas, larguras) {
  const borda = v => `<w:${v} w:val="single" w:sz="4" w:space="0" w:color="000000"/>`;
  const grid = larguras.map(w => `<w:gridCol w:w="${w}"/>`).join('');
  const trs = linhas.map((cols, i) => `<w:tr><w:trPr><w:cantSplit/>${i === 0 ? '<w:tblHeader/>' : ''}</w:trPr>`
    + cols.map((c, j) => celula(c, larguras[j], { cab: i === 0 })).join('') + '</w:tr>').join('');
  return `<w:tbl><w:tblPr><w:tblW w:w="${larguras.reduce((a, b) => a + b, 0)}" w:type="dxa"/><w:jc w:val="center"/>`
    + `<w:tblBorders>${['top', 'left', 'bottom', 'right', 'insideH', 'insideV'].map(borda).join('')}</w:tblBorders>`
    + '<w:tblLayout w:type="fixed"/><w:tblCellMar><w:top w:w="40" w:type="dxa"/><w:left w:w="80" w:type="dxa"/><w:bottom w:w="40" w:type="dxa"/><w:right w:w="80" w:type="dxa"/></w:tblCellMar>'
    + `</w:tblPr><w:tblGrid>${grid}</w:tblGrid>${trs}</w:tbl>`;
}

function larguras(linhas) {
  const n = linhas[0].length;
  const peso = Array.from({ length: n }, (_, j) => Math.min(70, Math.max(8, ...linhas.map(l => (l[j] || '').length))));
  const total = peso.reduce((a, b) => a + b, 0);
  const ws = peso.map(p => Math.floor(LARGURA * p / total));
  ws[n - 1] += LARGURA - ws.reduce((a, b) => a + b, 0);
  return ws;
}

function tabela(titulo, linhas, ws = larguras(linhas), textoFonte) {
  nTabela++;
  legendas.push(`Tabela ${nTabela} – ${titulo}`);
  return legenda(`Tabela ${nTabela} – ${titulo}`) + tabelaXml(linhas, ws) + fonte(textoFonte);
}

function codigo(linhas) {
  const bdr = '<w:pBdr><w:top w:val="single" w:sz="4" w:space="4" w:color="BFBFBF"/><w:left w:val="single" w:sz="4" w:space="4" w:color="BFBFBF"/>'
    + '<w:bottom w:val="single" w:sz="4" w:space="4" w:color="BFBFBF"/><w:right w:val="single" w:sz="4" w:space="4" w:color="BFBFBF"/></w:pBdr>'
    + '<w:shd w:val="clear" w:color="auto" w:fill="F5F5F5"/>';
  return linhas.map(l => par(run(l.replace(/\t/g, '    ') || ' ', { mono: true, sz: 18 }),
    { jc: 'left', recuo: 0, linha: 240, depois: 0, extra: bdr, ind: '<w:ind w:left="113" w:right="113" w:firstLine="0"/>' })).join('')
    + par('', { depois: 120, linha: 240 });
}

function lerCodigo(arg) {
  const [rel, faixas] = arg.split('|').map(s => s.trim());
  const todas = fs.readFileSync(path.join(RAIZ, rel), 'utf8').replace(/\r/g, '').split('\n');
  let blocos;
  if (faixas) {
    blocos = faixas.split(',').map(f => { const [a, b] = f.trim().split('-').map(Number); return todas.slice(a - 1, b); });
  } else {
    blocos = [todas.filter(l => !/^(import|package) /.test(l))];
  }
  const saida = [];
  blocos.forEach((b, i) => {
    while (b.length && !b[0].trim()) b.shift();
    while (b.length && !b[b.length - 1].trim()) b.pop();
    if (i > 0) saida.push('    // (...)');
    saida.push(...b.filter((l, k, arr) => !(l.trim() === '' && (arr[k - 1] ?? '').trim() === '')));
  });
  return `// ${rel.replace('sgc/src/main/java/', '').replace('sgc/src/test/java/', '')}\n${saida.join('\n')}`.split('\n');
}

function dicionario() {
  const linhasTsv = fs.readFileSync(path.join(AQUI, 'fontes/esquema.tsv'), 'utf8').replace(/\r/g, '').split('\n').filter(Boolean).map(l => l.split('\t'));
  let xml = '';
  for (const t of ordem) {
    const info = tabelas[t];
    const cols = linhasTsv.filter(l => l[0] === t);
    const semIndent = { recuo: 0, depois: 0, keepNext: true };
    xml += par(run('Nome da tabela: ', { b: true }) + run(t), { ...semIndent, antes: 240 })
      + par(run('Serviço: ', { b: true }) + run(info.servico), semIndent)
      + par(run('Definição: ', { b: true }) + run(info.definicao), { ...semIndent, depois: 120 });
    const tipo = s => s.replace('character varying', 'varchar').replace('timestamp without time zone', 'timestamp');
    const restr = s => s.replace(/FK\?(\w+)/g, 'FK → $1');
    const linhas = [['Nome da coluna', 'Tipo de dados', 'Tamanho', 'Restrições', 'Valor padrão', 'Descrição'],
      ...cols.map(c => [c[1], tipo(c[2]), c[3], restr(c[4]), c[5],
        c[1] === 'id' ? 'Identificador único, gerado pelo banco' : (info.cols[c[1]] || (console.warn('sem descrição:', t, c[1]), '')),])];
    xml += tabela(`Dicionário de dados da tabela ${t}`, linhas, [1900, 1250, 900, 1900, 900, 2220]);
  }
  return xml;
}

function resultadoTestes() {
  const r = JSON.parse(fs.readFileSync(path.join(AQUI, 'fontes/testes.json'), 'utf8'));
  const intro = par(inline(`Resultado da execução do comando **mvn test** em 6 dez. 2026, extraído dos relatórios do Maven Surefire: **${r.T} testes** em ${r.rows.length} classes, **${r.F} falhas**, **${r.E} erros** e ${r.S} ignorados, em ${r.time.toFixed(1).replace('.', ',')} segundos de execução dos testes. A lista abaixo mostra a quantidade de testes por classe.`));
  const linhas = [['Classe de teste', 'Testes', 'Falhas e erros', 'Tempo (s)'],
    ...r.rows.map(([n, t, f, s]) => [n, String(t), String(f), s.toFixed(2).replace('.', ',')]),
    ['**Total**', `**${r.T}**`, `**${r.F + r.E}**`, `**${r.time.toFixed(1).replace('.', ',')}**`]];
  return intro + tabela('Resultado dos testes automatizados por classe', linhas, [4570, 1500, 1500, 1500], 'Fonte: Relatórios do Maven Surefire, autoria própria (2026).');
}

const PRIOR = { E: 'Essencial', I: 'Importante', D: 'Desejável' };
const prioridade = p => Object.entries(PRIOR).map(([k, v]) => `${k === p ? '☒' : '☐'} ${v}`).join('   ');
const linhaRotulo = (rotulo, texto, extra = {}) => par(run(rotulo, { b: true }) + inline(texto), { recuo: 0, depois: 0, ...extra });

function requisito(tipo, campos) {
  if (tipo === 'req') {
    const [id, nome, desc, atores, p, crit] = campos;
    return par(run(`[${id}] ${nome}:`, { b: true }), { recuo: 0, antes: 120, depois: 0, keepNext: true })
      + par(inline(desc), { recuo: 0, depois: 0, keepNext: true })
      + linhaRotulo('Atores: ', atores, { keepNext: true }) + linhaRotulo('Prioridade: ', prioridade(p), { keepNext: true })
      + linhaRotulo('Critério de aceitação: ', crit, { depois: 120 });
  }
  if (tipo === 'nf') {
    const [id, nome, desc, p, med] = campos;
    return par(run(`[${id}] (${nome}):`, { b: true }), { recuo: 0, antes: 120, depois: 0, keepNext: true })
      + par(inline(desc), { recuo: 0, depois: 0, keepNext: true })
      + linhaRotulo('Prioridade: ', prioridade(p), { keepNext: true }) + linhaRotulo('Critério de medição: ', med, { depois: 120 });
  }
  const [id, nome, desc, p] = campos;
  return par(run(`[${id}] ${nome}:`, { b: true }), { recuo: 0, antes: 120, depois: 0, keepNext: true })
    + par(inline(desc), { recuo: 0, depois: 0, keepNext: true }) + linhaRotulo('Prioridade: ', prioridade(p), { depois: 120 });
}

// ---------- conversão dos capítulos ----------
const sumario = []; // [nivel, texto]
function capitulo(md, ultimo) {
  const linhas = md.replace(/\r/g, '').split('\n');
  let xml = '';
  let i = 0;
  let referencias = false;
  while (i < linhas.length) {
    const l = linhas[i];
    if (!l.trim()) { i++; continue; }
    if (l.startsWith('@capitulo ')) {
      const t = l.slice(10).trim();
      xml += par(run(t, { b: true, sz: 32 }), { jc: 'center', recuo: 0, antes: 5600, depois: 0, linha: 360, secao: SECAO_ABERTURA });
      xml += par(run(t, { b: true, caps: true }), { estilo: 'Heading1', outline: 0, jc: 'left', recuo: 0, depois: 360, keepNext: true });
      sumario.push([0, t]);
      i++; continue;
    }
    const h = l.match(/^(#{2,3}) (.*)$/);
    if (h) {
      const nivel = h[1].length - 1;
      const t = h[2].trim();
      xml += nivel === 1
        ? par(run(t, { caps: true }), { estilo: 'Heading2', outline: 1, jc: 'left', recuo: 0, antes: 360, depois: 240, keepNext: true })
        : par(run(t, { b: true }), { estilo: 'Heading3', outline: 2, jc: 'left', recuo: 0, antes: 240, depois: 240, keepNext: true });
      sumario.push([nivel, t]);
      i++; continue;
    }
    if (l.startsWith('!figura ')) {
      const [rel, titulo, larg] = l.slice(8).split('|').map(s => s.trim());
      xml += figura(rel, titulo, Number(larg || 15));
      i++; continue;
    }
    if (l.startsWith('!tabela ')) {
      const titulo = l.slice(8).trim();
      const rows = [];
      i++;
      while (i < linhas.length && linhas[i].startsWith('|')) {
        rows.push(linhas[i].replace(/^\|/, '').replace(/\|\s*$/, '').split('|').map(s => s.trim()));
        i++;
      }
      xml += tabela(titulo, rows);
      continue;
    }
    if (l.startsWith('!req ') || l.startsWith('!nf ') || l.startsWith('!rn ')) {
      const tipo = l.slice(1, l.indexOf(' '));
      xml += requisito(tipo, l.slice(l.indexOf(' ') + 1).split('|').map(s => s.trim()));
      i++; continue;
    }
    if (l.trim() === '!dicionario') { xml += dicionario(); i++; continue; }
    if (l.trim() === '!resultado-testes') { xml += resultadoTestes(); i++; continue; }
    if (l.trim() === '!referencias') { referencias = true; i++; continue; }
    if (l.startsWith('!codigo ')) { xml += codigo(lerCodigo(l.slice(8))); i++; continue; }
    if (l.startsWith('```')) {
      const bloco = [];
      i++;
      while (i < linhas.length && !linhas[i].startsWith('```')) bloco.push(linhas[i++]);
      i++;
      xml += codigo(bloco);
      continue;
    }
    if (l.startsWith('- ')) {
      xml += par(run('•\t') + inline(l.slice(2)), { ind: '<w:ind w:left="1066" w:hanging="357"/>', extra: '<w:tabs><w:tab w:val="left" w:pos="1066"/></w:tabs>', depois: 60 });
      i++; continue;
    }
    const num = l.match(/^(\d+)\. (.*)$/);
    if (num) {
      xml += par(run(`${num[1]}.\t`) + inline(num[2]), { ind: '<w:ind w:left="1066" w:hanging="357"/>', extra: '<w:tabs><w:tab w:val="left" w:pos="1066"/></w:tabs>', depois: 60 });
      i++; continue;
    }
    if (referencias) {
      xml += par(inline(l), { jc: 'left', recuo: 0, linha: 240, depois: 240 });
      i++; continue;
    }
    if (l.startsWith('>')) { xml += par(inline(l.slice(1).trim()), { recuo: 0, antes: 120 }); i++; continue; }
    xml += par(inline(l));
    i++;
  }
  // fecha a seção do capítulo (o último usa o sectPr final do corpo)
  if (!ultimo) xml += par('', { linha: 240, depois: 0, secao: SECAO_TEXTO });
  return xml;
}

// ---------- montagem ----------
const docPath = path.join(TEMPLATE, 'word/document.xml');
const doc = fs.readFileSync(docPath, 'utf8');
const ini = doc.indexOf('<w:body>') + 8;
const fim = doc.lastIndexOf('</w:body>');
const corpo = doc.slice(ini, fim);
const elementos = [];
const re = /<w:p[ >][\s\S]*?<\/w:p>|<w:tbl>[\s\S]*?<\/w:tbl>/g;
let m;
while ((m = re.exec(corpo))) elementos.push(m[0]);

// histórico de revisão: nova linha
function comTexto(tc, texto) {
  const semRuns = tc.replace(/<w:r[ >][\s\S]*?<\/w:r>/g, '');
  return semRuns.replace('</w:p>', `${run(texto, { sz: 22 })}</w:p>`);
}
let historico = elementos[114];
const trs = historico.match(/<w:tr>[\s\S]*?<\/w:tr>/g);
const modelo = trs[1].replace(/ w14:paraId="[^"]*"/g, '');
const tcs = modelo.match(/<w:tc>[\s\S]*?<\/w:tc>/g);
const novaLinha = modelo.replace(tcs[0], comTexto(tcs[0], '06/12/2026')).replace(tcs[1], comTexto(tcs[1], '2.0'))
  .replace(tcs[2], comTexto(tcs[2], 'Relatório completo: DDE, ERS, DEM, DEI, documentação técnica, manual do usuário, referências e apêndice.'));
const vazia = trs.find(tr => !tr.replace(/<[^>]+>/g, '').trim());
historico = vazia ? historico.replace(vazia, novaLinha) : historico.replace(/<\/w:tbl>$/, novaLinha + '</w:tbl>');

// capítulos
const caps = fs.readdirSync(path.join(AQUI, 'texto')).filter(f => /^cap\d\.md$/.test(f)).sort();
const capitulosXml = caps.map((f, k) => capitulo(fs.readFileSync(path.join(AQUI, 'texto', f), 'utf8'), k === caps.length - 1)).join('');

// sumário como campo TOC (o Word atualiza as páginas ao abrir)
const secaoSumario = elementos[179].match(/<w:sectPr[\s\S]*?<\/w:sectPr>/)[0];
const entradas = sumario.map(([n, t], k) => {
  const abre = k === 0 ? '<w:r><w:fldChar w:fldCharType="begin" w:dirty="true"/></w:r><w:r><w:instrText xml:space="preserve"> TOC \\o "1-3" \\h \\z \\u </w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate"/></w:r>' : '';
  const fecha = k === sumario.length - 1 ? '<w:r><w:fldChar w:fldCharType="end"/></w:r>' : '';
  return par(abre + run(t, { b: n === 0, caps: n < 2 }) + fecha, { jc: 'left', recuo: 0, linha: 360, depois: 0,
    ind: `<w:ind w:left="${n * 284}" w:firstLine="0"/>`, extra: `<w:tabs><w:tab w:val="right" w:leader="dot" w:pos="${LARGURA}"/></w:tabs>` });
}).join('');
const fechaSumario = par('', { linha: 240, depois: 0, extra: secaoSumario.replace(/<w:pgNumType[^>]*\/>/, '') });

const novoCorpo = elementos.slice(22, 114).join('') + historico + elementos.slice(115, 123).join('')
  + entradas + fechaSumario + capitulosXml + SECAO_TEXTO;
let novoDoc = doc.slice(0, ini) + novoCorpo + doc.slice(fim);
if (!novoDoc.includes('xmlns:wp=')) novoDoc = novoDoc.replace('<w:document ', '<w:document xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" ');

// ---------- arquivos do pacote ----------
const arquivos = new Map();
function lerPasta(dir, base = '') {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const rel = base ? `${base}/${e.name}` : e.name;
    if (e.isDirectory()) lerPasta(path.join(dir, e.name), rel);
    else arquivos.set(rel, fs.readFileSync(path.join(dir, e.name)));
  }
}
lerPasta(TEMPLATE);
arquivos.set('word/document.xml', Buffer.from(novoDoc, 'utf8'));
let rels = arquivos.get('word/_rels/document.xml.rels').toString('utf8');
rels = rels.replace('</Relationships>', imagens.map(im =>
  `<Relationship Id="${im.rid}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${im.alvo}"/>`).join('') + '</Relationships>');
arquivos.set('word/_rels/document.xml.rels', Buffer.from(rels, 'utf8'));
for (const im of imagens) arquivos.set(`word/${im.alvo}`, fs.readFileSync(im.arquivo));
let settings = arquivos.get('word/settings.xml').toString('utf8');
if (!settings.includes('w:updateFields')) settings = settings.replace(/(<w:settings[^>]*>)/, '$1<w:updateFields w:val="true"/>');
arquivos.set('word/settings.xml', Buffer.from(settings, 'utf8'));

// ---------- zip (sem entradas de pasta) ----------
const tabelaCrc = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = buf => { let c = 0xFFFFFFFF; for (const b of buf) c = tabelaCrc[(c ^ b) & 0xFF] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
const nomes = ['[Content_Types].xml', ...[...arquivos.keys()].filter(n => n !== '[Content_Types].xml')];
const partes = [];
const central = [];
let offset = 0;
for (const nome of nomes) {
  const dados = arquivos.get(nome);
  const comp = zlib.deflateRawSync(dados, { level: 9 });
  const nomeBuf = Buffer.from(nome, 'utf8');
  const crc = crc32(dados);
  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(20, 4); local.writeUInt16LE(0x0800, 6); local.writeUInt16LE(8, 8);
  local.writeUInt32LE(0, 10); local.writeUInt32LE(crc, 14); local.writeUInt32LE(comp.length, 18); local.writeUInt32LE(dados.length, 22);
  local.writeUInt16LE(nomeBuf.length, 26); local.writeUInt16LE(0, 28);
  partes.push(local, nomeBuf, comp);
  const c = Buffer.alloc(46);
  c.writeUInt32LE(0x02014b50, 0); c.writeUInt16LE(20, 4); c.writeUInt16LE(20, 6); c.writeUInt16LE(0x0800, 8); c.writeUInt16LE(8, 10);
  c.writeUInt32LE(0, 12); c.writeUInt32LE(crc, 16); c.writeUInt32LE(comp.length, 20); c.writeUInt32LE(dados.length, 24);
  c.writeUInt16LE(nomeBuf.length, 28); c.writeUInt32LE(offset, 42);
  central.push(c, nomeBuf);
  offset += 30 + nomeBuf.length + comp.length;
}
const tamCentral = central.reduce((a, b) => a + b.length, 0);
const eocd = Buffer.alloc(22);
eocd.writeUInt32LE(0x06054b50, 0); eocd.writeUInt16LE(nomes.length, 8); eocd.writeUInt16LE(nomes.length, 10);
eocd.writeUInt32LE(tamCentral, 12); eocd.writeUInt32LE(offset, 16);
fs.writeFileSync(SAIDA, Buffer.concat([...partes, ...central, eocd]));
console.log(`ok: ${SAIDA}\n${nFigura} figuras, ${nTabela} tabelas, ${imagens.length} imagens`);
console.log(legendas.filter(l => l.startsWith('Figura')).join('\n'));
