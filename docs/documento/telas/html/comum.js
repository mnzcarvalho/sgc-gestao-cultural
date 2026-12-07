// Telas estáticas do SGC para o relatório (wireframes e mockups).
// "#wf" no endereço liga o modo wireframe (baixa fidelidade).
if (location.hash === '#wf') document.documentElement.classList.add('wf');

document.addEventListener('DOMContentLoaded', () => {
    const app = document.querySelector('.app[data-ativo]');
    if (!app) return;
    const ativo = app.dataset.ativo, titulo = app.dataset.titulo;
    const ic = {
        home: '<path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/>',
        projetos: '<path d="M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"/>',
        'editais-pe': '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><path d="M9 13h6M9 17h4"/>',
        pessoas: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
        historico: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
        chat: '<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>'
    };
    const itens = [['home', 'Home'], ['projetos', 'Projetos'], ['editais-pe', 'Editais PE'],
        ['pessoas', 'Pessoas'], ['historico', 'Histórico'], ['chat', 'Chat']];
    const svg = p => `<svg class="ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${p}</svg>`;
    const nav = itens.map(([k, l]) => `<a href="#" class="${k === ativo ? 'ativo' : ''}">${svg(ic[k])}${l}${k === 'chat' ? '<span class="menu-contador">3</span>' : ''}</a>`).join('');
    app.insertAdjacentHTML('afterbegin', `<aside class="menu">
        <div class="marca"><span class="selo-marca">S</span><span>SGC<small>Sistema de Gestão Cultural</small></span></div>
        <nav>${nav}</nav>
        <div class="conta"><a class="perfil" href="#"><span class="avatar">A</span><span>Minha conta<br><small>Ana Teste</small></span></a>
        <form><button class="sair" type="button">Sair</button></form></div></aside>`);
    app.querySelector('.principal').insertAdjacentHTML('afterbegin',
        `<header class="topo"><span class="trilha"><span>Sistema de Gestão Cultural</span><i>/</i><b>${titulo}</b></span><time>06.12.2026</time></header>`);
});
