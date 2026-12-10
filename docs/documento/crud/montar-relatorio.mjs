// Monta o "Relatório de Testes CRUD" (.docx) a partir de resultados.json e das evidências, sem bibliotecas externas.
// Uso: node montar-relatorio.mjs <saida.docx>
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const SAIDA = process.argv[2] || path.join(AQUI, 'Relatorio-Testes-CRUD.docx');
const { executadoEm, usuario, resultados } = JSON.parse(fs.readFileSync(path.join(AQUI, 'resultados.json'), 'utf8'));
const LARGURA = 9070; // largura útil A4 com margens 3 cm / 2 cm, em twips
const dataExec = new Date(executadoEm).toLocaleString('pt-BR', { timeZone: 'America/Recife', dateStyle: 'short', timeStyle: 'short' });

// ---------- XML ----------
const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
function run(texto, { b = false, i = false, sz = 24, mono = false, cor = '000000' } = {}) {
  const f = mono ? 'Consolas' : 'Arial';
  return `<w:r><w:rPr><w:rFonts w:ascii="${f}" w:hAnsi="${f}" w:cs="${f}"/>${b ? '<w:b/>' : ''}${i ? '<w:i/>' : ''}<w:color w:val="${cor}"/><w:sz w:val="${sz}"/><w:szCs w:val="${sz}"/></w:rPr><w:t xml:space="preserve">${esc(texto)}</w:t></w:r>`;
}
/** Texto com **negrito** e `código`. */
const inline = (t, base = {}) => t.split(/(\*\*[^*]+\*\*|`[^`]+`)/).filter(Boolean)
  .map(p => p.startsWith('**') ? run(p.slice(2, -2), { ...base, b: true }) : p.startsWith('`') ? run(p.slice(1, -1), { ...base, mono: true, sz: (base.sz || 24) - 2 }) : run(p, base)).join('');
function par(conteudo, { jc = 'both', recuo = 709, linha = 360, antes = 0, depois = 120, estilo, keepNext = false, quebra = false } = {}) {
  return `<w:p><w:pPr>${estilo ? `<w:pStyle w:val="${estilo}"/>` : ''}${keepNext ? '<w:keepNext/>' : ''}${quebra ? '<w:pageBreakBefore/>' : ''}`
    + `<w:spacing w:before="${antes}" w:after="${depois}" w:line="${linha}" w:lineRule="auto"/><w:ind w:firstLine="${recuo}"/><w:jc w:val="${jc}"/></w:pPr>${conteudo}</w:p>`;
}
const texto = t => par(inline(t));
const titulo = (t, nivel = 1, quebra = false) => par(run(nivel === 1 ? t.toUpperCase() : t, { b: true }), { estilo: `Titulo${nivel}`, jc: 'left', recuo: 0, antes: nivel === 1 ? 0 : 240, depois: 240, keepNext: true, quebra });
const item = t => `<w:p><w:pPr><w:spacing w:after="60" w:line="360" w:lineRule="auto"/><w:ind w:left="1069" w:hanging="360"/><w:jc w:val="both"/></w:pPr>${run('•\t')}${inline(t)}</w:p>`;
const legenda = t => par(run(t, { sz: 20 }), { jc: 'center', recuo: 0, linha: 240, antes: 120, depois: 60, keepNext: true });
const fonte = () => par(run('Fonte: Autoria própria (2026).', { sz: 20 }), { jc: 'center', recuo: 0, linha: 240, antes: 60, depois: 240 });

// ---------- imagens ----------
const imagens = [];
function imagem(rel, larguraMaxCm) {
  const arq = path.join(AQUI, rel);
  const b = fs.readFileSync(arq);
  const w = b.readUInt32BE(16), h = b.readUInt32BE(20);
  const larguraCm = Math.min(larguraMaxCm, w * 0.0185); // telas de 1280 px ficam com 15 cm; terminais menores, proporcionais
  const cx = Math.round(larguraCm * 360000), cy = Math.round(cx * h / w);
  const n = imagens.length + 1, rid = `rIdImg${n}`;
  imagens.push({ arq, rid, alvo: `media/img${n}.png` });
  return `<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="${cx}" cy="${cy}"/><wp:docPr id="${n}" name="Imagem ${n}"/>`
    + '<wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1"/></wp:cNvGraphicFramePr><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">'
    + `<pic:pic><pic:nvPicPr><pic:cNvPr id="${n}" name="${esc(path.basename(rel))}"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="${rid}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>`
    + `<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="${cx}" cy="${cy}"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom><a:ln w="9525"><a:solidFill><a:srgbClr val="808080"/></a:solidFill></a:ln></pic:spPr></pic:pic>`
    + '</a:graphicData></a:graphic></wp:inline></w:drawing></w:r>';
}
let nFig = 0, nTab = 0;
function figura(rel, t, larguraCm = 15) {
  nFig++;
  return legenda(`Figura ${nFig} – ${t}`) + par(imagem(rel, larguraCm), { jc: 'center', recuo: 0, linha: 240, depois: 0, keepNext: true }) + fonte();
}

// ---------- tabelas ----------
function celula(conteudo, largura, { cab = false, fundo, sz = 20, b = false } = {}) {
  const shd = cab ? 'D9D9D9' : fundo;
  return `<w:tc><w:tcPr><w:tcW w:w="${largura}" w:type="dxa"/>${shd ? `<w:shd w:val="clear" w:color="auto" w:fill="${shd}"/>` : ''}</w:tcPr>`
    + par(inline(conteudo, { sz, b: cab || b }), { jc: 'left', recuo: 0, linha: 240, depois: 0 }) + '</w:tc>';
}
function tabelaXml(linhas, ws, { cabecalho = true, estilos = [] } = {}) {
  const borda = v => `<w:${v} w:val="single" w:sz="4" w:space="0" w:color="000000"/>`;
  const trs = linhas.map((cols, i) => `<w:tr><w:trPr><w:cantSplit/>${i === 0 && cabecalho ? '<w:tblHeader/>' : ''}</w:trPr>`
    + cols.map((c, j) => celula(c, ws[j], { cab: i === 0 && cabecalho, ...(estilos[i]?.[j] || {}) })).join('') + '</w:tr>').join('');
  return `<w:tbl><w:tblPr><w:tblW w:w="${ws.reduce((a, b) => a + b, 0)}" w:type="dxa"/><w:jc w:val="center"/>`
    + `<w:tblBorders>${['top', 'left', 'bottom', 'right', 'insideH', 'insideV'].map(borda).join('')}</w:tblBorders><w:tblLayout w:type="fixed"/>`
    + '<w:tblCellMar><w:top w:w="40" w:type="dxa"/><w:left w:w="80" w:type="dxa"/><w:bottom w:w="40" w:type="dxa"/><w:right w:w="80" w:type="dxa"/></w:tblCellMar>'
    + `</w:tblPr><w:tblGrid>${ws.map(w => `<w:gridCol w:w="${w}"/>`).join('')}</w:tblGrid>${trs}</w:tbl>`;
}
function tabela(t, linhas, ws, opcoes) { nTab++; return legenda(`Tabela ${nTab} – ${t}`) + tabelaXml(linhas, ws, opcoes) + fonte(); }
const verde = 'E2EFDA', vermelho = 'F8CBAD';

// ---------- conteúdo ----------
const modulos = [...new Set(resultados.map(r => r.modulo))];
const tabelaDo = { Projetos: 'projetos (e participacoes)', Tarefas: 'tarefas', Contatos: 'contatos', Editais: 'editais (e edital_documentos_exigidos)', 'Orçamento': 'itens_orcamento', Documentos: 'documentos', 'Catálogo': 'opcoes' };
const aprovados = resultados.filter(r => r.status === 'Aprovado').length;
const operacoes = ['Create', 'Read', 'Update', 'Delete', 'Validação', 'Registro inexistente'];
const nomeOp = { Create: 'Create (cadastro)', Read: 'Read (consulta)', Update: 'Update (atualização)', Delete: 'Delete (exclusão)', 'Validação': 'Dados inválidos', 'Registro inexistente': 'Registro inexistente' };

let corpo = '';
// capa simples
corpo += par(run('SISTEMA DE GESTÃO CULTURAL (SGC)', { b: true, sz: 28 }), { jc: 'center', recuo: 0, antes: 2400, depois: 240 });
corpo += par(run('RELATÓRIO DE TESTES DE INTEGRAÇÃO COM O BANCO DE DADOS (CRUD)', { b: true }), { jc: 'center', recuo: 0, depois: 240 });
corpo += par(run('Projeto de Desenvolvimento de Sistemas Web — AESA/CESA', {}), { jc: 'center', recuo: 0, depois: 4800 });
corpo += par(run(`Testes executados em ${dataExec}`, {}), { jc: 'center', recuo: 0, depois: 0 });
corpo += par(run('Arcoverde – PE, 2026', {}), { jc: 'center', recuo: 0, depois: 0 });

corpo += titulo('1 Objetivo', 1, true);
corpo += texto('Este relatório demonstra a integração entre o SGC e o banco de dados PostgreSQL. Ele comprova que as informações persistem e que as operações de criação, consulta, atualização e exclusão (CRUD) funcionam em todos os módulos do sistema que mantêm registros. Também comprova a validação de dados inválidos e o tratamento de consultas a registros inexistentes.');
corpo += texto(`Foram executados **${resultados.length} casos de teste** em **${modulos.length} módulos**: ${modulos.join(', ')}. Para cada caso são apresentados o cenário testado, o resultado esperado, o resultado obtido, o status e as evidências: a tela do sistema e a consulta ao banco no cliente do SGBD (psql).`);

corpo += titulo('2 Ambiente de teste', 1);
corpo += tabela('Ambiente utilizado', [
  ['Item', 'Descrição'],
  ['Aplicação', 'SGC, Java 21 com Spring Boot 3.3.5 (Spring MVC, Spring Security, Thymeleaf)'],
  ['Acesso ao banco', 'Spring Data JPA com Hibernate; driver JDBC do PostgreSQL'],
  ['SGBD', 'PostgreSQL 16, banco `sgc` em localhost:5432'],
  ['Cliente do SGBD', 'psql 16 (cliente de linha de comando do PostgreSQL)'],
  ['Navegador', 'Google Chrome, janela de 1280 × 800 px'],
  ['Usuário de teste', `${usuario} (conta de demonstração, perfil Criador dos projetos que cria)`],
  ['Data da execução', dataExec],
], [2600, LARGURA - 2600]);

corpo += titulo('3 Integração com o banco de dados', 1);
corpo += titulo('3.1 Conexão', 2);
corpo += texto('A conexão é configurada em `sgc/src/main/resources/application.properties`. O endereço, o usuário e a senha vêm das variáveis de ambiente `SGC_DB_URL`, `SGC_DB_USUARIO` e `SGC_DB_SENHA`. A senha não tem valor padrão no código: ela é definida no arquivo `sgc/.env`, lido pela aplicação na inicialização e ignorado pelo Git (`.gitignore`). O repositório traz só o modelo `sgc/.env.exemplo`, sem a senha real.');
corpo += texto('Se a senha não estiver definida, a aplicação não inicia. Assim, nenhuma credencial fica exposta no repositório.');
corpo += titulo('3.2 Estrutura do banco', 2);
corpo += texto('O script `sgc/banco/esquema.sql` registra a estrutura do banco: 18 tabelas, chaves primárias, chaves estrangeiras, restrições de verificação e índices. Ele foi exportado do banco em uso com o `pg_dump --schema-only` e cria o banco do zero com `psql -U postgres -d sgc -f banco/esquema.sql`. Durante a execução, o Hibernate mantém as tabelas alinhadas às entidades (`ddl-auto=update`).');
corpo += titulo('3.3 Operações, validação e tratamento de erros', 2);
corpo += item('**CRUD:** cada módulo tem uma entidade JPA, um repositório Spring Data (`save`, `findById`, `delete`) e um serviço com as regras de negócio e as permissões por papel.');
corpo += item('**Validação:** Bean Validation nos formulários (`@NotBlank`, `@Email`, `@Size`, `@Pattern`) e regras no serviço (`RegraDeNegocioException`). A mensagem aparece junto ao campo ou no topo da página, e nada é gravado.');
corpo += item('**Registro inexistente:** a busca por id usa `orElseThrow`. O sistema responde HTTP 404 com a página "Não encontramos isso", também quando o registro existe mas o usuário não tem acesso a ele.');
corpo += item('**Erros inesperados:** a classe `TratamentoDeErros` (`@ControllerAdvice`) troca erros técnicos por mensagens amigáveis.');

corpo += titulo('4 Metodologia', 1);
corpo += texto('Os testes foram executados pelo roteiro `docs/documento/crud/testes-crud.mjs`, que opera o sistema no navegador como um usuário: preenche e envia os formulários das telas. Depois de cada passo, o roteiro tira um print da tela e executa no psql a consulta que confere o banco. O resultado obtido é comparado ao esperado (mensagem exibida, código HTTP e conteúdo do banco), e isso define o status.');
corpo += texto('Nos testes de dados inválidos, os formulários foram enviados sem a validação do navegador, para comprovar que o próprio servidor recusa os dados. Nos testes de registro inexistente foi usado o id 999999, que não existe em nenhuma tabela. As exclusões do sistema são físicas: a linha é removida da tabela. Ao final, o roteiro apagou os registros de teste que sobraram (o projeto de teste), e o banco voltou ao estado anterior.');

corpo += titulo('5 Resumo dos resultados', 1);
const resumo = [['Módulo (tabela)', ...operacoes.map(o => nomeOp[o].replace(/ \(.*/, ''))]];
const estilosResumo = [[]];
for (const m of modulos) {
  const linha = [`${m} (\`${tabelaDo[m].split(' ')[0]}\`)`]; const est = [{}];
  for (const o of operacoes) {
    const r = resultados.find(x => x.modulo === m && x.operacao === o);
    linha.push(r ? `${r.id} ${r.status === 'Aprovado' ? '✔' : '✘'}` : 'Não se aplica¹');
    est.push(r ? { fundo: r.status === 'Aprovado' ? verde : vermelho } : {});
  }
  resumo.push(linha); estilosResumo.push(est);
}
corpo += tabela('Casos de teste por módulo e operação', resumo, [2170, 1150, 1150, 1150, 1150, 1150, 1150], { estilos: estilosResumo });
corpo += texto(`Resultado geral: **${aprovados} de ${resultados.length} casos aprovados** (${Math.round(100 * aprovados / resultados.length)}%).`);
corpo += par(run('¹ O SGC não oferece exclusão de projetos: um projeto guarda o histórico, os documentos e a prestação de contas de toda a equipe, e o DDE não prevê essa operação. A exclusão física foi testada nos demais seis módulos.', { sz: 20 }), { recuo: 0, linha: 240 });

corpo += titulo('6 Casos de teste', 1);
let secao = 0;
for (const m of modulos) {
  secao++;
  corpo += titulo(`6.${secao} ${m} (tabela ${tabelaDo[m]})`, 2);
  for (const r of resultados.filter(x => x.modulo === m)) {
    corpo += par(run(`${r.id} – ${nomeOp[r.operacao]}`, { b: true }), { jc: 'left', recuo: 0, antes: 240, depois: 120, keepNext: true });
    corpo += tabela(`${r.id}: ${m}, ${nomeOp[r.operacao]}`, [
      ['Campo', 'Descrição'],
      ['Cenário testado', r.cenario],
      ['Resultado esperado', r.esperado],
      ['Resultado obtido', r.obtido],
      ['Status', r.status],
    ], [2200, LARGURA - 2200], { estilos: [[], [], [], [], [{}, { fundo: r.status === 'Aprovado' ? verde : vermelho, b: true }]] });
    corpo += figura(r.tela, `${r.id}: tela do sistema`);
    if (r.banco) corpo += figura(r.banco.imagem, `${r.id}: consulta no banco (psql)`, 15);
  }
}

corpo += titulo('7 Conclusão', 1);
corpo += texto(`Os ${resultados.length} casos de teste mostram que o SGC grava, consulta, atualiza e exclui registros no PostgreSQL em todos os módulos que mantêm dados. Os dados inválidos são recusados antes de chegar ao banco, e o acesso a registros inexistentes responde com a página 404 do sistema, sem erro técnico. A estrutura do banco está registrada em \`sgc/banco/esquema.sql\`, e a senha de acesso fica fora do repositório, no arquivo \`.env\` local.`);
corpo += texto('Estes testes de aceitação complementam os testes automatizados do projeto (`mvn test`), que rodam em um banco H2 em memória e cobrem as mesmas regras de forma repetível.');

// ---------- pacote ----------
const NS = 'xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"';
const sect = '<w:sectPr><w:headerReference w:type="default" r:id="rIdCab"/><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1701" w:right="1134" w:bottom="1134" w:left="1701" w:header="709" w:footer="709" w:gutter="0"/><w:titlePg/></w:sectPr>';
const documento = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document ${NS}><w:body>${corpo}${sect}</w:body></w:document>`;
const cabecalho = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:hdr ${NS}><w:p><w:pPr><w:jc w:val="right"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial"/><w:sz w:val="20"/></w:rPr><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial"/><w:sz w:val="20"/></w:rPr><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r><w:r><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial"/><w:sz w:val="20"/></w:rPr><w:fldChar w:fldCharType="separate"/></w:r><w:r><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial"/><w:sz w:val="20"/></w:rPr><w:t>1</w:t></w:r><w:r><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial"/><w:sz w:val="20"/></w:rPr><w:fldChar w:fldCharType="end"/></w:r></w:p></w:hdr>`;
const estilos = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial" w:eastAsia="Arial"/><w:sz w:val="24"/><w:szCs w:val="24"/><w:lang w:val="pt-BR"/></w:rPr></w:rPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
<w:style w:type="paragraph" w:styleId="Titulo1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Titulo2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/></w:rPr></w:style>
</w:styles>`;
const arquivos = new Map([
  ['[Content_Types].xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/></Types>`],
  ['_rels/.rels', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/></Relationships>`],
  ['docProps/core.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Relatório de Testes CRUD - SGC</dc:title><dc:language>pt-BR</dc:language></cp:coreProperties>`],
  ['word/document.xml', documento],
  ['word/styles.xml', estilos],
  ['word/header1.xml', cabecalho],
  ['word/_rels/document.xml.rels', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdEst" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rIdCab" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>${imagens.map(im => `<Relationship Id="${im.rid}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${im.alvo}"/>`).join('')}</Relationships>`],
]);
for (const im of imagens) arquivos.set(`word/${im.alvo}`, fs.readFileSync(im.arq));

// ---------- zip ----------
const tabCrc = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = buf => { let c = 0xFFFFFFFF; for (const b of buf) c = tabCrc[(c ^ b) & 0xFF] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
const partes = [], central = []; let offset = 0;
for (const [nome, conteudo] of arquivos) {
  const dados = Buffer.isBuffer(conteudo) ? conteudo : Buffer.from(conteudo, 'utf8');
  const comp = zlib.deflateRawSync(dados, { level: 9 }), nb = Buffer.from(nome, 'utf8'), crc = crc32(dados);
  const l = Buffer.alloc(30);
  l.writeUInt32LE(0x04034b50, 0); l.writeUInt16LE(20, 4); l.writeUInt16LE(0x0800, 6); l.writeUInt16LE(8, 8);
  l.writeUInt32LE(crc, 14); l.writeUInt32LE(comp.length, 18); l.writeUInt32LE(dados.length, 22); l.writeUInt16LE(nb.length, 26);
  partes.push(l, nb, comp);
  const c = Buffer.alloc(46);
  c.writeUInt32LE(0x02014b50, 0); c.writeUInt16LE(20, 4); c.writeUInt16LE(20, 6); c.writeUInt16LE(0x0800, 8); c.writeUInt16LE(8, 10);
  c.writeUInt32LE(crc, 16); c.writeUInt32LE(comp.length, 20); c.writeUInt32LE(dados.length, 24); c.writeUInt16LE(nb.length, 28); c.writeUInt32LE(offset, 42);
  central.push(c, nb);
  offset += 30 + nb.length + comp.length;
}
const tam = central.reduce((a, b) => a + b.length, 0), fim = Buffer.alloc(22);
fim.writeUInt32LE(0x06054b50, 0); fim.writeUInt16LE(arquivos.size, 8); fim.writeUInt16LE(arquivos.size, 10); fim.writeUInt32LE(tam, 12); fim.writeUInt32LE(offset, 16);
fs.writeFileSync(SAIDA, Buffer.concat([...partes, ...central, fim]));
console.log(`ok: ${SAIDA}\n${resultados.length} casos (${aprovados} aprovados), ${nFig} figuras, ${nTab} tabelas`);
