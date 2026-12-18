/*
 * SGC - comportamento da interface.
 * Tudo aqui é melhoria: sem este script as telas continuam funcionando com formulários comuns.
 *
 * Movimento (referência: emilkowalski/skills):
 * - arrastar segue o ponteiro 1:1, sem atraso; soltar assenta em 200ms com ease-out forte;
 * - os vizinhos abrem espaço com FLIP (só transform), em 220ms;
 * - no toque, segurar 250ms para pegar, assim a rolagem da página continua livre;
 * - quem pede menos movimento recebe as mudanças sem animação.
 */
(() => {
    'use strict';

    const EASE = 'cubic-bezier(0.23, 1, 0.32, 1)';
    const menosMovimento = matchMedia('(prefers-reduced-motion: reduce)');
    const LIMIAR = 6;          // px antes de virar arraste (evita arrastar sem querer ao clicar)
    const SEGURAR_TOQUE = 250; // ms segurando no toque para pegar

    // ---------- servidor ----------

    function enviar(url, dados) {
        const token = document.querySelector('meta[name="csrf"]')?.content;
        const cabecalho = document.querySelector('meta[name="csrf-cabecalho"]')?.content;
        const headers = { 'X-SGC-Script': '1' };
        if (token && cabecalho) headers[cabecalho] = token;
        return fetch(url, { method: 'POST', headers, body: dados, credentials: 'same-origin' }).then(async r => {
            if (!r.ok) {
                const texto = r.status === 422 ? await r.text() : '';
                throw new Error(texto || 'Não foi possível salvar. Recarregue a página e tente de novo.');
            }
        });
    }

    // ---------- aviso flutuante ----------

    let avisoAtual;
    function avisar(texto, erro) {
        avisoAtual?.remove();
        const el = document.createElement('div');
        el.className = 'aviso-flutuante' + (erro ? ' erro' : '');
        el.setAttribute('role', erro ? 'alert' : 'status');
        el.textContent = texto;
        document.body.appendChild(el);
        avisoAtual = el;
        requestAnimationFrame(() => el.classList.add('visivel'));
        setTimeout(() => {
            el.classList.remove('visivel');
            setTimeout(() => el.remove(), 250);
        }, erro ? 5000 : 2200);
    }

    // ---------- FLIP: mede antes, muda o DOM, anima do lugar antigo até o novo ----------

    function medir(elementos) {
        return new Map(elementos.map(e => [e, e.getBoundingClientRect()]));
    }

    function animarDe(antes, ignorar) {
        if (menosMovimento.matches) return;
        antes.forEach((r, el) => {
            if (el === ignorar || !el.isConnected) return;
            const agora = el.getBoundingClientRect();
            const dx = r.left - agora.left;
            const dy = r.top - agora.top;
            if (Math.abs(dx) < 1 && Math.abs(dy) < 1) return;
            el.animate([{ transform: `translate(${dx}px, ${dy}px)` }, { transform: 'none' }],
                { duration: 220, easing: EASE });
        });
    }

    // ---------- arrastar e soltar genérico ----------

    /**
     * cfg.listas()     -> contêineres onde os itens podem ficar
     * cfg.item         -> seletor dos itens
     * cfg.alca         -> seletor da alça (opcional; sem ela, o item inteiro pega)
     * cfg.zona(lista)  -> área de soltar da lista (opcional; padrão: a própria lista)
     * cfg.clonar(el)   -> cria o "fantasma" que segue o ponteiro (opcional)
     * cfg.inclinar     -> inclina levemente o fantasma (cartões)
     * cfg.aoSoltar(el) -> Promise que salva no servidor; se falhar, o item volta
     */
    function arrastavel(cfg) {
        let e = null; // estado do arraste atual

        const itensDe = lista => [...lista.children].filter(c => c.matches(cfg.item));

        document.addEventListener('pointerdown', ev => {
            if (ev.button !== 0 || e) return;
            const el = ev.target.closest(cfg.item);
            if (!el || !cfg.listas().some(l => l === el.parentElement)) return;
            if (cfg.alca) {
                if (!ev.target.closest(cfg.alca)) return;
            } else if (ev.target.closest('button, a, input, select, textarea, summary, label, form')) {
                return;
            }
            e = { el, x0: ev.clientX, y0: ev.clientY, x: ev.clientX, y: ev.clientY, ativo: false,
                toque: ev.pointerType !== 'mouse', pronto: ev.pointerType === 'mouse' };
            if (e.toque) {
                e.timer = setTimeout(() => {
                    if (!e) return;
                    e.pronto = true;
                    iniciar();
                    navigator.vibrate?.(8);
                }, SEGURAR_TOQUE);
            }
        });

        document.addEventListener('pointermove', ev => {
            if (!e) return;
            e.x = ev.clientX;
            e.y = ev.clientY;
            if (!e.ativo) {
                const longe = Math.hypot(e.x - e.x0, e.y - e.y0) > LIMIAR;
                if (longe && !e.pronto) { cancelar(); return; } // no toque, mexeu antes de segurar: é rolagem
                if (longe) iniciar();
                return;
            }
            mover();
        });

        document.addEventListener('pointerup', () => e && (e.ativo ? soltar() : cancelar()));
        document.addEventListener('pointercancel', () => e && (e.ativo ? soltar() : cancelar()));
        // enquanto arrasta no toque, a página não rola
        document.addEventListener('touchmove', ev => { if (e?.ativo) ev.preventDefault(); }, { passive: false });
        document.addEventListener('dragstart', ev => { if (ev.target.closest?.(cfg.item)) ev.preventDefault(); });

        function cancelar() {
            clearTimeout(e?.timer);
            e = null;
        }

        function iniciar() {
            const { el } = e;
            const r = el.getBoundingClientRect();
            const f = cfg.clonar ? cfg.clonar(el, r) : el.cloneNode(true);
            f.classList.add('fantasma');
            f.removeAttribute('id');
            f.setAttribute('aria-hidden', 'true');
            Object.assign(f.style, { width: r.width + 'px', height: r.height + 'px' });
            document.body.appendChild(f);
            e.f = f;
            e.dx = e.x0 - r.left;
            e.dy = e.y0 - r.top;
            e.origem = { lista: el.parentElement, prox: el.nextElementSibling };
            e.ativo = true;
            el.classList.add('lugar');
            document.body.classList.add('arrastando');
            posicionarFantasma();
            requestAnimationFrame(() => f.classList.add('erguido'));
            rolarSozinho();
        }

        function posicionarFantasma() {
            const giro = cfg.inclinar && !menosMovimento.matches ? ' rotate(-1.2deg)' : '';
            e.f.style.transform = `translate(${e.x - e.dx}px, ${e.y - e.dy}px)${giro}`;
        }

        function mover() {
            posicionarFantasma();
            const listas = cfg.listas();
            const lista = listas.length === 1 ? listas[0] : listas.find(l => {
                const b = (cfg.zona ? cfg.zona(l) : l).getBoundingClientRect();
                return e.x >= b.left && e.x <= b.right;
            });
            if (!lista) return;
            const vizinhos = itensDe(lista).filter(c => c !== e.el);
            const ref = vizinhos.find(c => {
                const b = c.getBoundingClientRect();
                return e.y < b.top + b.height / 2;
            }) || null;
            const fim = cfg.fimDaLista ? cfg.fimDaLista(lista) : null;
            const alvo = ref || fim;
            if (e.el.parentElement === lista && (e.el.nextElementSibling === alvo || (!alvo && !e.el.nextElementSibling))) return;
            const afetados = [...new Set([...itensDe(lista), ...itensDe(e.el.parentElement)])];
            const antes = medir(afetados);
            lista.insertBefore(e.el, alvo);
            animarDe(antes, e.el);
            cfg.aoMudar?.();
        }

        function rolarSozinho() {
            if (!e?.ativo) return;
            const margem = 72;
            const h = innerHeight;
            let v = 0;
            if (e.y < margem) v = -Math.ceil((margem - e.y) / 6);
            else if (e.y > h - margem) v = Math.ceil((e.y - (h - margem)) / 6);
            if (v) {
                scrollBy(0, v);
                mover();
            }
            requestAnimationFrame(rolarSozinho);
        }

        function soltar() {
            clearTimeout(e.timer);
            const atual = e;
            e = null;
            const { el, f, origem } = atual;
            const destino = el.getBoundingClientRect();
            let terminou = false;
            const terminar = () => {
                if (terminou) return;
                terminou = true;
                f.remove();
                el.classList.remove('lugar');
                document.body.classList.remove('arrastando');
            };
            if (menosMovimento.matches) {
                terminar();
            } else {
                f.classList.remove('erguido');
                f.animate([{ transform: f.style.transform }, { transform: `translate(${destino.left}px, ${destino.top}px)` }],
                    { duration: 200, easing: EASE, fill: 'forwards' }).finished.then(terminar, terminar);
                setTimeout(terminar, 260); // aba em segundo plano pode segurar a animação: garante a limpeza
            }
            const mudou = el.parentElement !== origem.lista || el.nextElementSibling !== origem.prox;
            if (mudou) salvar(el, origem);
        }

        function salvar(el, origem) {
            cfg.aoSoltar(el).catch(erro => {
                origem.lista.insertBefore(el, origem.prox);
                cfg.aoMudar?.();
                avisar(erro.message, true);
            });
        }

        // teclado: move o item com as setas e salva (para quem não usa mouse)
        arrastavel.teclado = arrastavel.teclado || [];
        return { salvar, itensDe };
    }

    // ---------- quadro de tarefas ----------

    function iniciarQuadro(quadro) {
        const listas = () => [...quadro.querySelectorAll('[data-lista]')];

        function atualizarContagens() {
            let total = 0;
            let feitas = 0;
            quadro.querySelectorAll('[data-coluna]').forEach(col => {
                const n = col.querySelectorAll('.tarefa').length;
                col.querySelector('[data-contador]').textContent = n;
                total += n;
                if (col.dataset.coluna === 'FEITO') feitas = n;
                col.querySelectorAll('.tarefa').forEach(t => atualizarSetas(t, col));
            });
            const pct = total ? Math.round(feitas * 100 / total) : 0;
            const faixa = document.querySelector('.progresso-faixa');
            if (faixa) {
                faixa.querySelector('.progresso-numero span').textContent = pct;
                faixa.querySelector('.barra-progresso span').style.width = pct + '%';
                faixa.querySelector('.barra-progresso').setAttribute('aria-valuenow', pct);
                faixa.querySelector('.progresso-corpo .suave').textContent = total
                    ? `${feitas} de ${total} tarefas feitas` : 'Nenhuma tarefa ainda. Comece pela coluna A fazer.';
            }
        }

        // as setas ← → de cada cartão mudam de destino quando o cartão troca de coluna
        const colunas = () => [...quadro.querySelectorAll('[data-coluna]')];
        function atualizarSetas(cartao, col) {
            const i = colunas().indexOf(col);
            const formularios = cartao.querySelectorAll('.tarefa-acoes form');
            formularios.forEach(f => f.remove());
            const acoes = cartao.querySelector('.tarefa-acoes');
            const mover = cartao.dataset.mover;
            const criar = (destino, seta) => {
                const f = document.createElement('form');
                f.method = 'post';
                f.action = mover;
                f.innerHTML = `<input type="hidden" name="status" value="${destino.dataset.coluna}">`
                    + `<button class="icone" type="submit" title="Mover para ${destino.querySelector('h2').textContent}"`
                    + ` aria-label="Mover para ${destino.querySelector('h2').textContent}">${seta}</button>`;
                const token = document.querySelector('meta[name="csrf"]')?.content;
                if (token) f.insertAdjacentHTML('beforeend', `<input type="hidden" name="_csrf" value="${token}">`);
                f.addEventListener('submit', ev => {
                    ev.preventDefault();
                    moverPorTeclado(cartao, destino, null);
                });
                return f;
            };
            const anterior = colunas()[i - 1];
            const proxima = colunas()[i + 1];
            if (proxima) acoes.prepend(criar(proxima, '→'));
            if (anterior) acoes.prepend(criar(anterior, '←'));
        }

        function salvarCartao(cartao) {
            const col = cartao.closest('[data-coluna]');
            const posicao = [...col.querySelectorAll('.tarefa')].indexOf(cartao);
            const dados = new URLSearchParams({ status: col.dataset.coluna, posicao });
            return enviar(cartao.dataset.mover, dados);
        }

        const dnd = arrastavel({
            listas,
            item: '.tarefa',
            zona: lista => lista.closest('[data-coluna]'),
            inclinar: true,
            aoSoltar: salvarCartao,
            aoMudar: atualizarContagens,
        });

        // teclado: com o cartão em foco, ← → trocam de coluna e ↑ ↓ mudam a ordem
        function moverPorTeclado(cartao, colunaDestino, direcao) {
            const origem = { lista: cartao.parentElement, prox: cartao.nextElementSibling };
            const listaDestino = colunaDestino ? colunaDestino.querySelector('[data-lista]') : cartao.parentElement;
            const afetados = [...new Set([...listaDestino.querySelectorAll('.tarefa'), ...cartao.parentElement.querySelectorAll('.tarefa')])];
            const antes = medir(afetados);
            if (colunaDestino) {
                listaDestino.appendChild(cartao);
            } else if (direcao < 0 && cartao.previousElementSibling) {
                cartao.parentElement.insertBefore(cartao, cartao.previousElementSibling);
            } else if (direcao > 0 && cartao.nextElementSibling) {
                cartao.parentElement.insertBefore(cartao.nextElementSibling, cartao);
            } else {
                return;
            }
            animarDe(antes);
            atualizarContagens();
            cartao.focus();
            dnd.salvar(cartao, origem);
        }

        quadro.addEventListener('keydown', ev => {
            const cartao = ev.target.closest('.tarefa');
            if (!cartao || ev.target !== cartao) return;
            const i = colunas().indexOf(cartao.closest('[data-coluna]'));
            const mapa = { ArrowLeft: [colunas()[i - 1], 0], ArrowRight: [colunas()[i + 1], 0], ArrowUp: [null, -1], ArrowDown: [null, 1] };
            const acao = mapa[ev.key];
            if (!acao || (acao[1] === 0 && !acao[0])) return;
            ev.preventDefault();
            moverPorTeclado(cartao, acao[0], acao[1]);
        });

        // os botões ← → já existentes passam a mover sem recarregar a página
        quadro.querySelectorAll('.tarefa').forEach(t => atualizarSetas(t, t.closest('[data-coluna]')));
    }

    // ---------- equipe: ordem arrastável ----------

    function iniciarEquipe(corpo) {
        const salvarOrdem = () => {
            const dados = new URLSearchParams();
            corpo.querySelectorAll('tr[data-id]').forEach(tr => dados.append('ids', tr.dataset.id));
            return enviar(corpo.dataset.url, dados).then(() => avisar('Ordem da equipe salva.'));
        };

        const dnd = arrastavel({
            listas: () => [corpo],
            item: 'tr[data-id]',
            alca: '.alca',
            aoSoltar: salvarOrdem,
            // uma linha de tabela fora da tabela perde as larguras: o fantasma é uma mini-tabela com as mesmas colunas
            clonar: (tr) => {
                const tabela = document.createElement('table');
                tabela.className = 'tabela equipe';
                const tb = document.createElement('tbody');
                const copia = tr.cloneNode(true);
                [...tr.children].forEach((td, i) => { copia.children[i].style.width = td.getBoundingClientRect().width + 'px'; });
                tb.appendChild(copia);
                tabela.appendChild(tb);
                return tabela;
            },
        });

        corpo.addEventListener('keydown', ev => {
            if (!ev.target.matches('.alca') || (ev.key !== 'ArrowUp' && ev.key !== 'ArrowDown')) return;
            ev.preventDefault();
            const tr = ev.target.closest('tr');
            const origem = { lista: corpo, prox: tr.nextElementSibling };
            const antes = medir([...corpo.children]);
            if (ev.key === 'ArrowUp' && tr.previousElementSibling) corpo.insertBefore(tr, tr.previousElementSibling);
            else if (ev.key === 'ArrowDown' && tr.nextElementSibling) corpo.insertBefore(tr.nextElementSibling, tr);
            else return;
            animarDe(antes);
            ev.target.focus();
            dnd.salvar(tr, origem);
        });
    }

    // ---------- seletor com busca (funções) ----------

    const semAcento = s => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim();

    function iniciarSeletor(busca) {
        const painel = busca.closest('.seletor-painel');
        const rotulos = [...painel.querySelectorAll('.seletor-lista label')];
        const vazio = painel.querySelector('.seletor-vazio');
        const criar = painel.querySelector('[data-criar]');
        const contagem = painel.querySelector('[data-contagem]');

        const contar = () => {
            if (!contagem) return;
            const n = rotulos.filter(l => l.querySelector('input').checked).length;
            contagem.textContent = n === 0 ? 'Nenhuma escolhida' : n === 1 ? '1 escolhida' : `${n} escolhidas`;
        };
        const filtrar = () => {
            const q = semAcento(busca.value);
            let visiveis = 0;
            rotulos.forEach(l => {
                const ok = !q || semAcento(l.textContent).includes(q);
                l.hidden = !ok;
                if (ok) visiveis++;
            });
            if (vazio) vazio.hidden = visiveis > 0;
            if (criar) {   // "+ Criar “Iluminador”": cria a função com o que foi digitado
                const termo = busca.value.trim();
                criar.hidden = termo.length < 2;
                criar.value = termo;
                criar.textContent = '+ Criar “' + termo + '”';
            }
        };

        busca.addEventListener('input', filtrar);
        busca.addEventListener('keydown', ev => {
            if (ev.key !== 'Enter') return;
            ev.preventDefault(); // Enter marca a primeira opção visível em vez de enviar o formulário
            const primeira = rotulos.find(l => !l.hidden)?.querySelector('input');
            if (!primeira && criar && !criar.hidden) {   // nada com esse nome: Enter cria
                criar.click();
                return;
            }
            if (primeira) {
                primeira.checked = !primeira.checked;
                contar();
                busca.select();
            }
        });
        painel.addEventListener('change', contar);
        contar();

        const detalhes = busca.closest('details');
        if (detalhes) {
            detalhes.addEventListener('toggle', () => {
                if (detalhes.open) {
                    document.querySelectorAll('details.seletor[open]').forEach(d => d !== detalhes && (d.open = false));
                    busca.value = '';
                    filtrar();
                    busca.focus();
                }
            });
        }
    }

    // fecha o seletor aberto ao clicar fora ou apertar Esc
    document.addEventListener('click', ev => {
        document.querySelectorAll('details.seletor[open]').forEach(d => { if (!d.contains(ev.target)) d.open = false; });
    });
    document.addEventListener('keydown', ev => {
        if (ev.key !== 'Escape') return;
        const aberto = document.querySelector('details.seletor[open]');
        if (aberto) {
            aberto.open = false;
            aberto.querySelector('summary').focus();
        }
    });

    // ---------- editais de PE: filtros aplicam sozinhos, estrela salva sem recarregar ----------

    function iniciarFiltros(form) {
        // selects e caixa de marcar enviam na hora; a busca de texto envia ao parar de digitar
        form.addEventListener('change', ev => {
            if (ev.target.matches('select, input[type="checkbox"]')) form.requestSubmit();
        });
        const busca = form.querySelector('input[type="search"]');
        let espera;
        busca?.addEventListener('input', () => {
            clearTimeout(espera);
            espera = setTimeout(() => form.requestSubmit(), 450);
        });
        // ao voltar com a página já filtrada pela busca, o cursor continua no campo
        if (busca && new URLSearchParams(location.search).has('q') && document.referrer.includes('/editais-pe')) {
            busca.focus();
            busca.setSelectionRange(busca.value.length, busca.value.length);
        }
    }

    document.addEventListener('submit', ev => {
        const form = ev.target;
        if (!form.matches('.form-estrela')) return;
        ev.preventDefault();
        enviarEstrela(form);
    });

    // a estrela usa a resposta "salvo"/"removido" para trocar o estado
    function enviarEstrela(form) {
        const botao = form.querySelector('.estrela');
        const token = document.querySelector('meta[name="csrf"]')?.content;
        const cabecalho = document.querySelector('meta[name="csrf-cabecalho"]')?.content;
        const headers = { 'X-SGC-Script': '1' };
        if (token && cabecalho) headers[cabecalho] = token;
        fetch(form.action, { method: 'POST', headers, credentials: 'same-origin' })
            .then(r => (r.ok ? r.text() : Promise.reject()))
            .then(estado => {
                const salvo = estado === 'salvo';
                botao.classList.toggle('salvo', salvo);
                botao.setAttribute('aria-pressed', String(salvo));
                const rotulo = salvo ? 'Remover dos salvos' : 'Salvar edital';
                botao.setAttribute('aria-label', rotulo);
                botao.title = salvo ? 'Remover dos salvos' : 'Salvar para acompanhar';
                if (salvo && !menosMovimento.matches) {
                    botao.classList.remove('pulsar');
                    void botao.offsetWidth;
                    botao.classList.add('pulsar');
                }
                avisar(salvo ? 'Edital salvo. Você recebe alerta perto do prazo.' : 'Removido dos salvos.');
            })
            .catch(() => form.submit());
    }

    // ---------- kits de habilitação: acrescenta os documentos que ainda não estão na lista ----------

    document.addEventListener('click', ev => {
        const botao = ev.target.closest('[data-kit]');
        if (!botao) return;
        const area = document.getElementById('documentosExigidos');
        if (!area) return;
        const atuais = area.value.split(/\r?\n/).map(l => l.trim()).filter(Boolean);
        const chaves = new Set(atuais.map(semAcento));
        const novos = botao.dataset.documentos.split('|').filter(d => !chaves.has(semAcento(d)));
        area.value = [...atuais, ...novos].join('\n');
        area.dispatchEvent(new Event('input', { bubbles: true }));
        avisar(novos.length ? `${novos.length} ${novos.length === 1 ? 'documento acrescentado' : 'documentos acrescentados'}.`
            : 'Todos esses documentos já estavam na lista.');
        area.focus();
    });

    // ---------- ficha técnica: copiar como texto simples ----------

    document.addEventListener('click', ev => {
        const botao = ev.target.closest('[data-copiar]');
        if (!botao) return;
        const alvo = document.querySelector(botao.dataset.copiar);
        if (!alvo) return;
        const blocos = [...alvo.querySelectorAll('.ficha-pessoa')].map(p => {
            const nome = p.querySelector('h3').textContent.trim();
            const funcoes = p.querySelector('.ficha-funcoes').textContent.replace(/\s+/g, ' ').trim();
            const mini = p.querySelector('.ficha-mini')?.textContent.trim();
            const link = p.querySelector('.ficha-link')?.textContent.trim();
            return [`${nome} (${funcoes})`, mini, link].filter(Boolean).join('\n');
        });
        const texto = blocos.join('\n\n');
        navigator.clipboard.writeText(texto)
            .then(() => avisar('Ficha técnica copiada. Cole no formulário do edital.'))
            .catch(() => avisar('Não foi possível copiar. Selecione o texto e copie à mão.', true));
    });

    // ---------- contador de caracteres em campos longos ----------

    function iniciarContador(campo) {
        const max = Number(campo.getAttribute('maxlength'));
        if (!max) return;
        const saida = document.createElement('span');
        saida.className = 'contador-caracteres';
        saida.setAttribute('aria-live', 'polite');
        campo.insertAdjacentElement('afterend', saida);
        const atualizar = () => {
            const n = campo.value.length;
            saida.textContent = `${n} de ${max} caracteres`;
            saida.classList.toggle('perto', n > max * 0.9);
        };
        campo.addEventListener('input', atualizar);
        atualizar();
    }

    // ---------- lista com "Outra…": o campo de texto só aparece quando ela é escolhida ----------

    function iniciarOutra(select) {
        const campo = document.querySelector(`[data-campo-outra="${select.dataset.outra}"]`);
        if (!campo) return;
        const entrada = campo.querySelector('input');
        const atualizar = foco => {
            const outra = select.value === 'OUTRA';
            campo.hidden = !outra;
            entrada.required = outra;
            if (outra && foco) entrada.focus();
        };
        select.addEventListener('change', () => atualizar(true));
        atualizar(false);
    }

    // ---------- máscara de telefone: (81) 99999-9999 enquanto digita ----------

    function mascaraTelefone(valor) {
        if (valor.trim().startsWith('+') && !valor.trim().startsWith('+55')) return valor; // estrangeiro
        if (/[^\d\s()+.-]/.test(valor)) return valor; // tem texto (ex.: ramal): não mexe
        let d = valor.replace(/\D/g, '');
        if (valor.trim().startsWith('+55')) d = d.slice(2);
        d = d.slice(0, 11);
        if (d.length === 0) return '';
        if (d.length <= 2) return `(${d}`;
        const ddd = d.slice(0, 2), resto = d.slice(2);
        if (resto.length <= 4) return `(${ddd}) ${resto}`;
        const corte = resto.length === 9 ? 5 : 4;
        return `(${ddd}) ${resto.slice(0, corte)}-${resto.slice(corte)}`;
    }

    function iniciarTelefone(campo) {
        campo.addEventListener('input', ev => {
            if (ev.inputType && ev.inputType.startsWith('delete')) return; // apagar não reformata (não "prende" o cursor)
            const novo = mascaraTelefone(campo.value);
            if (novo !== campo.value) campo.value = novo;
        });
        campo.addEventListener('blur', () => { campo.value = mascaraTelefone(campo.value); });
        if (campo.value) campo.value = mascaraTelefone(campo.value);
    }

    // ---------- foto: mostra a escolhida antes de enviar ----------

    function iniciarPrevia(campo) {
        const moldura = document.querySelector('.foto-grande');
        if (!moldura) return;
        let url = null;
        campo.addEventListener('change', () => {
            const arquivo = campo.files && campo.files[0];
            if (!arquivo || !arquivo.type.startsWith('image/')) return;
            if (url) URL.revokeObjectURL(url);
            url = URL.createObjectURL(arquivo);
            moldura.innerHTML = '';
            const img = document.createElement('img');
            img.src = url;
            img.alt = '';
            moldura.appendChild(img);
        });
    }

    // ---------- chat ----------
    // Envia sem recarregar e busca mensagens novas a cada poucos segundos (só com a aba visível).

    function iniciarChat(secao) {
        const rolagem = secao.querySelector('.chat-rolagem');
        const lista = secao.querySelector('.chat-mensagens');
        const form = secao.querySelector('form[data-chat-envio]');
        const urlNovas = secao.dataset.novas;
        let ultimo = Number(secao.dataset.ultimo || 0);
        let buscando = false;
        let pendente = false; // pediram de novo enquanto buscava (ex.: acabou de enviar)

        const noFim = () => rolagem.scrollHeight - rolagem.scrollTop - rolagem.clientHeight < 80;
        const descer = () => { rolagem.scrollTop = rolagem.scrollHeight; };
        rolagem.style.scrollBehavior = 'auto';
        descer();
        rolagem.style.scrollBehavior = '';

        function buscar() {
            if (buscando) { pendente = true; return Promise.resolve(); }
            buscando = true;
            return fetch(urlNovas + '?depois=' + ultimo, { credentials: 'same-origin', headers: { 'X-SGC-Script': '1' } })
                .then(r => r.ok ? r.text() : '')
                .then(html => {
                    if (!html.trim()) return;
                    const estavaNoFim = noFim();
                    const molde = document.createElement('template');
                    molde.innerHTML = html;
                    molde.content.querySelectorAll('li[data-id]').forEach(li => {
                        const id = Number(li.dataset.id);
                        if (id <= ultimo) return;
                        li.classList.add('nova');
                        lista.appendChild(li);
                        ultimo = id;
                    });
                    secao.querySelector('.chat-comeco')?.remove();
                    if (estavaNoFim) descer();
                })
                .catch(() => { /* sem rede: tenta de novo na próxima volta */ })
                .finally(() => {
                    buscando = false;
                    if (pendente) { pendente = false; buscar().then(descer); }
                });
        }

        setInterval(() => { if (!document.hidden) buscar(); }, 4000);
        document.addEventListener('visibilitychange', () => { if (!document.hidden) buscar(); });

        if (!form) return;
        const campo = form.querySelector('textarea');
        const ajustar = () => {
            campo.style.height = 'auto';
            if (campo.value) campo.style.height = Math.min(campo.scrollHeight, 160) + 'px'; // vazio: volta a uma linha
        };
        campo.addEventListener('input', ajustar);
        campo.addEventListener('keydown', e => {
            if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
                e.preventDefault();
                form.requestSubmit();
            }
        });
        form.addEventListener('submit', e => {
            e.preventDefault();
            const texto = campo.value.trim();
            if (!texto) return;
            const botao = form.querySelector('button');
            botao.disabled = true;
            enviar(form.action, new URLSearchParams({ texto }))
                .then(() => {
                    campo.value = '';
                    ajustar();
                    return buscar().then(descer);
                })
                .catch(erro => avisar(erro.message, true))
                .finally(() => { botao.disabled = false; campo.focus(); });
        });
    }

    // ---------- perfil: painéis que abrem e fecham (adicionar documento, editar) ----------
    function iniciarAlterna(botao) {
        botao.addEventListener('click', () => {
            const alvo = document.getElementById(botao.dataset.alterna);
            if (!alvo) return;
            const abrir = alvo.hidden;
            alvo.hidden = !abrir;
            document.querySelectorAll('[data-alterna="' + botao.dataset.alterna + '"][aria-expanded]')
                .forEach(b => b.setAttribute('aria-expanded', String(abrir)));
            if (abrir) {
                const primeiro = alvo.querySelector('select, textarea, input:not([type=hidden])');
                if (primeiro) primeiro.focus({ preventScroll: true });
                alvo.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
            }
        });
    }

    // formulários com data-confirmar pedem confirmação antes de enviar
    // ---------- caixa de confirmação dentro da página (no lugar do confirm() do navegador) ----------
    // Uso: <form data-confirmar="Excluir este documento? O arquivo é apagado.">.
    // A primeira frase vira o título; o resto, a explicação. O botão de confirmar usa o texto do botão
    // que enviou o formulário (ou data-confirmar-botao) e fica vermelho em ações que apagam.
    let caixa = null;

    function montarCaixa() {
        caixa = document.createElement('dialog');
        caixa.className = 'confirmacao';
        caixa.setAttribute('aria-labelledby', 'confirmacao-titulo');
        caixa.setAttribute('aria-describedby', 'confirmacao-texto');
        caixa.innerHTML =
            '<form method="dialog" class="confirmacao-corpo">' +
            '<p class="confirmacao-rotulo" aria-hidden="true"></p>' +
            '<h2 id="confirmacao-titulo"></h2><p id="confirmacao-texto"></p>' +
            '<div class="confirmacao-botoes">' +
            '<button class="botao sec" value="nao" data-cancelar-caixa>Cancelar</button>' +
            '<button class="botao" value="sim" data-confirmar-caixa>Confirmar</button>' +
            '</div></form>';
        document.body.appendChild(caixa);
        // clicar fora da caixa cancela
        caixa.addEventListener('click', e => { if (e.target === caixa) caixa.close('nao'); });
    }

    const PERIGO = /^(excluir|apagar|tirar|remover|deletar)/i;

    function confirmar(mensagem, rotulo) {
        if (!caixa) montarCaixa();
        const quebra = mensagem.search(/[?.!](\s|$)/);
        const titulo = quebra >= 0 ? mensagem.slice(0, quebra + 1) : mensagem;
        const texto = quebra >= 0 ? mensagem.slice(quebra + 1).trim() : '';
        const perigo = PERIGO.test(rotulo) || PERIGO.test(titulo);
        caixa.querySelector('h2').textContent = titulo;
        const p = caixa.querySelector('#confirmacao-texto');
        p.textContent = texto;
        p.hidden = !texto;
        const ok = caixa.querySelector('[data-confirmar-caixa]');
        ok.textContent = rotulo || 'Confirmar';
        ok.classList.toggle('perigo', perigo);
        caixa.classList.toggle('perigo', perigo);
        caixa.querySelector('.confirmacao-rotulo').textContent = perigo ? 'Atenção' : 'Confirmação';
        caixa.returnValue = '';
        caixa.showModal();
        // em ações que apagam, o foco começa em Cancelar (Enter não apaga sem querer)
        (perigo ? caixa.querySelector('[data-cancelar-caixa]') : ok).focus();
        return new Promise(resolve => {
            caixa.addEventListener('close', () => resolve(caixa.returnValue === 'sim'), { once: true });
        });
    }
    window.sgcConfirmar = confirmar;

    function rotuloDoBotao(form, submitter) {
        if (form.dataset.confirmarBotao) return form.dataset.confirmarBotao;
        const b = submitter || form.querySelector('button[type=submit], button:not([type])');
        if (!b) return 'Confirmar';
        const texto = b.textContent.trim();
        // botões só com ícone (×, lixeira): usa a primeira palavra do aria-label ("Excluir", "Arquivar")
        if (!texto || texto.length <= 2) {
            const aria = (b.getAttribute('aria-label') || '').trim().split(' ')[0];
            return aria || 'Confirmar';
        }
        return texto;
    }

    document.addEventListener('submit', e => {
        const form = e.target;
        if (!(form instanceof HTMLFormElement)) return;
        // data-confirmar-se-arquivo: só pede confirmação quando um arquivo foi escolhido (ex.: substituir)
        const comArquivo = [...form.querySelectorAll('input[type=file]')].some(i => i.files && i.files.length);
        const mensagem = form.dataset.confirmar || (comArquivo ? form.dataset.confirmarSeArquivo : null);
        if (!mensagem) return;
        if (form.dataset.confirmado === '1') {   // já confirmado: deixa seguir
            delete form.dataset.confirmado;
            return;
        }
        e.preventDefault();
        e.stopImmediatePropagation();
        const submitter = e.submitter;
        confirmar(mensagem, rotuloDoBotao(form, submitter)).then(sim => {
            if (!sim) return;
            form.dataset.confirmado = '1';
            if (form.requestSubmit) form.requestSubmit(submitter && submitter.form === form ? submitter : undefined);
            else form.submit();
        });
    }, true);

    // ---------- perfil: área de soltar arquivo mostra o nome escolhido ----------
    function iniciarSoltar(input) {
        const area = input.closest('.soltar');
        const nome = area.querySelector('[data-soltar-nome]');
        const dica = nome.textContent;
        const textoOriginal = area.querySelector('.soltar-texto').innerHTML;
        const mostrar = () => {
            const arq = input.files && input.files[0];
            area.classList.toggle('escolhido', !!arq);
            nome.textContent = arq ? arq.name + ' · ' + Math.max(1, Math.round(arq.size / 1024)) + ' KB' : dica;
            area.querySelector('.soltar-icone').textContent = arq ? '✓' : '↑';
            area.querySelector('.soltar-texto').innerHTML = arq ? '<b>Arquivo escolhido</b> (clique para trocar)' : textoOriginal;
        };
        input.addEventListener('change', mostrar);
        ['dragenter', 'dragover'].forEach(t => input.addEventListener(t, () => area.classList.add('sobre')));
        ['dragleave', 'drop'].forEach(t => input.addEventListener(t, () => area.classList.remove('sobre')));
    }

    // ---------- perfil: caixas de cada projeto (contagem, marcar todos, salvar só com mudança) ----------
    const naoSalvos = new Set();
    function iniciarInclusoes(form) {
        const caixas = [...form.querySelectorAll('input[type=checkbox][name=documentos]')];
        const cartao = form.closest('.proj-docs');
        const contagem = cartao.querySelector('[data-contagem]');
        const barra = cartao.querySelector('[data-progresso]');
        const cancelar = form.querySelector('[data-cancelar]');
        const salvar = form.querySelector('[data-salvar]');
        const inicial = caixas.map(c => c.checked);

        const atualizar = () => {
            const marcadas = caixas.filter(c => c.checked).length;
            if (contagem) contagem.textContent = marcadas;
            if (barra) barra.style.width = (caixas.length ? marcadas * 100 / caixas.length : 0) + '%';
            const mudou = caixas.some((c, i) => c.checked !== inicial[i]);
            cancelar.hidden = !mudou;
            salvar.disabled = !mudou;
            mudou ? naoSalvos.add(form) : naoSalvos.delete(form);
        };
        caixas.forEach(c => c.addEventListener('change', atualizar));
        form.querySelectorAll('[data-marcar]').forEach(b => b.addEventListener('click', () => {
            caixas.forEach(c => { c.checked = b.dataset.marcar === 'todos'; });
            atualizar();
        }));
        // Cancelar volta as caixas para como estavam salvas
        cancelar.addEventListener('click', () => {
            caixas.forEach((c, i) => { c.checked = inicial[i]; });
            atualizar();
        });
        form.addEventListener('submit', () => naoSalvos.clear());
        atualizar();
    }
    window.addEventListener('beforeunload', e => {
        if (naoSalvos.size) { e.preventDefault(); e.returnValue = ''; }
    });

    // ---------- perfil: aviso "Desfazer" some sozinho depois de alguns segundos ----------
    function iniciarDesfazer(aviso) {
        const segundos = Number(aviso.dataset.desfazer) || 5;
        aviso.style.setProperty('--tempo', segundos + 's');
        let saiu = false;
        const sair = () => {
            if (saiu) return;
            saiu = true;
            aviso.classList.add('saindo');
            setTimeout(() => aviso.remove(), 220);
        };
        setTimeout(sair, segundos * 1000);
    }

    // ---------- início ----------

    document.querySelectorAll('[data-chat]').forEach(iniciarChat);

    document.querySelectorAll('[data-quadro]').forEach(iniciarQuadro);
    document.querySelectorAll('tbody[data-ordenavel]').forEach(iniciarEquipe);
    document.querySelectorAll('[data-filtro]').forEach(iniciarSeletor);
    document.querySelectorAll('form[data-auto-envio]').forEach(iniciarFiltros);
    document.querySelectorAll('textarea[data-contador]').forEach(iniciarContador);
    document.querySelectorAll('select[data-outra]').forEach(iniciarOutra);
    document.querySelectorAll('input[data-telefone]').forEach(iniciarTelefone);
    document.querySelectorAll('input[type=file][data-previa]').forEach(iniciarPrevia);
    // Documentos: "+ 2 versões anteriores" abre e fecha as linhas das versões antigas
    document.addEventListener('click', ev => {
        const botao = ev.target.closest('[data-versoes]');
        if (!botao) return;
        const abrir = botao.getAttribute('aria-expanded') !== 'true';
        document.querySelectorAll('tr[data-versao-de="' + botao.dataset.versoes + '"]').forEach(tr => { tr.hidden = !abrir; });
        botao.setAttribute('aria-expanded', String(abrir));
        if (!botao.dataset.rotulo) botao.dataset.rotulo = botao.textContent;
        botao.textContent = abrir ? '− Esconder versões anteriores' : botao.dataset.rotulo;
    });
    document.querySelectorAll('[data-alterna]').forEach(iniciarAlterna);
    // fechar uma edição pelo Cancelar desfaz o que foi mexido (campos e arquivo escolhido)
    document.querySelectorAll('[data-desfaz-edicao]').forEach(b => b.addEventListener('click', () => {
        const form = b.closest('form');
        if (!form) return;
        form.reset();
        form.querySelectorAll('input[type=file][data-soltar]').forEach(i => i.dispatchEvent(new Event('change')));
    }));
    document.querySelectorAll('input[type=file][data-soltar]').forEach(iniciarSoltar);
    document.querySelectorAll('form[data-inclusoes]').forEach(iniciarInclusoes);
    document.querySelectorAll('[data-desfazer]').forEach(iniciarDesfazer);
})();
