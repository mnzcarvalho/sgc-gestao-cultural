package br.edu.aesa.sgc.editalpe;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Catálogo de editais públicos de Pernambuco: busca nas fontes, guarda, filtra e deixa cada pessoa
 * salvar os que quer acompanhar ou levar para um projeto.
 */
@Service
public class EditaisPeService {

    private static final Logger log = LoggerFactory.getLogger(EditaisPeService.class);

    /** Quantos dias de editais encerrados ficam disponíveis no filtro "Encerrados". */
    static final int DIAS_DE_ENCERRADOS = 60;
    /** Intervalo mínimo entre duas buscas pedidas pelo botão "Atualizar agora". */
    static final int MINUTOS_ENTRE_BUSCAS_MANUAIS = 10;
    static final int POR_PAGINA = 20;

    public enum Faixa {
        ATE_10K("Até R$ 10 mil"), DE_10K_A_50K("R$ 10 mil a 50 mil"), DE_50K_A_200K("R$ 50 mil a 200 mil"),
        ACIMA_200K("Acima de R$ 200 mil"), NAO_INFORMADO("Valor não informado");

        private final String rotulo;

        Faixa(String rotulo) { this.rotulo = rotulo; }

        public String getRotulo() { return rotulo; }

        boolean aceita(BigDecimal v) {
            if (v == null) {
                return this == NAO_INFORMADO;
            }
            long n = v.longValue();
            return switch (this) {
                case ATE_10K -> n <= 10_000;
                case DE_10K_A_50K -> n > 10_000 && n <= 50_000;
                case DE_50K_A_200K -> n > 50_000 && n <= 200_000;
                case ACIMA_200K -> n > 200_000;
                case NAO_INFORMADO -> false;
            };
        }
    }

    public enum FiltroSituacao {
        ABERTAS("Inscrições abertas"), ENCERRANDO("Encerram em até 7 dias"), FUTURAS("Abrem em breve"),
        CONTINUO("Fluxo contínuo"), ENCERRADAS("Encerrados (últimos 60 dias)"), TODAS("Todas");

        private final String rotulo;

        FiltroSituacao(String rotulo) { this.rotulo = rotulo; }

        public String getRotulo() { return rotulo; }

        boolean aceita(SituacaoEdital s) {
            return switch (this) {
                case ABERTAS -> s.inscricoesAbertas();
                case ENCERRANDO -> s == SituacaoEdital.ENCERRANDO;
                case FUTURAS -> s == SituacaoEdital.FUTURA;
                case CONTINUO -> s == SituacaoEdital.CONTINUO;
                case ENCERRADAS -> s == SituacaoEdital.ENCERRADA;
                case TODAS -> true;
            };
        }
    }

    public enum Ordem {
        PRAZO("Prazo mais próximo"), NOVOS("Mais novos no sistema"), VALOR("Maior valor");

        private final String rotulo;

        Ordem(String rotulo) { this.rotulo = rotulo; }

        public String getRotulo() { return rotulo; }
    }

    /** O que a pessoa escolheu nos filtros. Campos vazios não filtram. */
    public record Filtro(String q, FiltroSituacao situacao, String area, String mecanismo, String abrangencia,
                         String municipio, String proponente, Faixa valor, Ordem ordem, boolean salvos, int pagina) {

        public Filtro {
            q = q == null ? "" : q.strip();
            situacao = situacao == null ? FiltroSituacao.ABERTAS : situacao;
            ordem = ordem == null ? Ordem.PRAZO : ordem;
            pagina = Math.max(1, pagina);
        }

        public static Filtro padrao() {
            return new Filtro(null, null, null, null, null, null, null, null, null, false, 1);
        }

        public boolean temFiltroExtra() {
            return !q.isEmpty() || vazio(area) || vazio(mecanismo) || vazio(abrangencia) || vazio(municipio)
                    || vazio(proponente) || valor != null || salvos || situacao != FiltroSituacao.ABERTAS;
        }

        private static boolean vazio(String s) {
            return s != null && !s.isBlank();
        }
    }

    public record Item(EditalPublico edital, SituacaoEdital situacao, Long diasRestantes, boolean salvo, boolean novo) { }

    /** Uma opção de filtro com quantos editais (da situação escolhida) têm aquele valor. */
    public record Opcao(String valor, long quantidade) { }

    public record Facetas(List<Opcao> areas, List<Opcao> mecanismos, List<Opcao> abrangencias, List<Opcao> municipios,
                          List<Opcao> proponentes) { }

    public record Resultado(List<Item> itens, int total, int pagina, int paginas, Facetas facetas, Filtro filtro,
                            Sincronizacao ultimaBusca, Sincronizacao ultimaBoa, boolean podeAtualizar,
                            Map<FiltroSituacao, Long> porSituacao) { }

    public record Detalhe(Item item, List<Projeto> projetosGestor, List<Item> parecidos) { }

    public record ResumoHome(long abertos, List<Item> encerrandoPrimeiro, long novosNaSemana) { }

    private final List<FonteEditais> fontes;
    private final EditalPublicoRepository editais;
    private final EditalSalvoRepository salvos;
    private final SincronizacaoRepository sincronizacoes;
    private final UsuarioRepository usuarios;
    private final ProjetoRepository projetos;
    private final Clock relogio;
    private final TransactionTemplate transacao;
    private final AtomicBoolean buscando = new AtomicBoolean(false);

    public EditaisPeService(List<FonteEditais> fontes, EditalPublicoRepository editais, EditalSalvoRepository salvos,
                            SincronizacaoRepository sincronizacoes, UsuarioRepository usuarios,
                            ProjetoRepository projetos, Clock relogio, PlatformTransactionManager transacoes) {
        this.fontes = fontes;
        this.editais = editais;
        this.salvos = salvos;
        this.sincronizacoes = sincronizacoes;
        this.usuarios = usuarios;
        this.projetos = projetos;
        this.relogio = relogio;
        this.transacao = new TransactionTemplate(transacoes);
    }

    // ---------- sincronização ----------

    /** Busca em todas as fontes. Se já houver uma busca em andamento, não começa outra. */
    public void sincronizarTodas() {
        if (!buscando.compareAndSet(false, true)) {
            return;
        }
        try {
            for (FonteEditais f : fontes) {
                sincronizar(f);
            }
        } finally {
            buscando.set(false);
        }
    }

    /**
     * Busca numa fonte e grava: cria os novos, atualiza os que já existiam e desativa os que sumiram da
     * fonte dentro da janela consultada. Um erro numa fonte fica registrado e não afeta as outras.
     */
    public Sincronizacao sincronizar(FonteEditais fonte) {
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalDate desde = agora.toLocalDate().minusDays(DIAS_DE_ENCERRADOS);
        List<EditalImportado> recebidos;
        try {
            recebidos = fonte.buscar(desde); // rede fora da transação
        } catch (RuntimeException e) {
            log.warn("Falha ao buscar editais em {}: {}", fonte.nome(), e.getMessage());
            return transacao.execute(s -> sincronizacoes.save(new Sincronizacao(fonte.codigo(), fonte.nome(), agora,
                    false, 0, 0, e.getMessage())));
        }
        return transacao.execute(s -> gravar(fonte, recebidos, agora, desde));
    }

    private Sincronizacao gravar(FonteEditais fonte, List<EditalImportado> recebidos, LocalDateTime agora, LocalDate desde) {
        Map<String, EditalPublico> existentes = editais.findByFonte(fonte.codigo()).stream()
                .collect(Collectors.toMap(EditalPublico::getIdExterno, Function.identity()));
        Set<String> vistos = new HashSet<>();
        int novos = 0;
        for (EditalImportado imp : recebidos) {
            if (!vistos.add(imp.idExterno())) {
                continue;
            }
            EditalPublico e = existentes.get(imp.idExterno());
            if (e == null) {
                e = new EditalPublico(fonte.codigo(), imp.idExterno(), agora);
                novos++;
            }
            e.atualizar(imp, agora);
            editais.save(e);
        }
        LocalDateTime inicioJanela = desde.atStartOfDay();
        for (EditalPublico e : existentes.values()) {
            boolean dentroDaJanela = e.getInscricoesAte() == null || !e.getInscricoesAte().isBefore(inicioJanela);
            if (e.isAtivo() && dentroDaJanela && !vistos.contains(e.getIdExterno())) {
                e.desativar();
            }
        }
        log.info("Editais de {}: {} recebidos, {} novos", fonte.nome(), vistos.size(), novos);
        return sincronizacoes.save(new Sincronizacao(fonte.codigo(), fonte.nome(), agora, true, vistos.size(), novos, null));
    }

    /** Botão "Atualizar agora": só busca se a última tentativa foi há mais de 10 minutos. */
    public boolean atualizarAgora() {
        if (!podeAtualizar()) {
            return false;
        }
        sincronizarTodas();
        return true;
    }

    private boolean podeAtualizar() {
        if (fontes.isEmpty() || buscando.get()) {
            return false;
        }
        return sincronizacoes.findFirstByOrderByQuandoDesc()
                .map(s -> s.getQuando().isBefore(LocalDateTime.now(relogio).minusMinutes(MINUTOS_ENTRE_BUSCAS_MANUAIS)))
                .orElse(true);
    }

    // ---------- consulta ----------

    @Transactional(readOnly = true)
    public Resultado buscar(Filtro f, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        LocalDateTime agora = LocalDateTime.now(relogio);
        Set<Long> meusSalvos = salvos.idsSalvos(eu.getId());

        List<Item> todos = editais.ativosTerminandoDesde(agora.minusDays(DIAS_DE_ENCERRADOS)).stream()
                .map(e -> item(e, agora, meusSalvos))
                .toList();

        Map<FiltroSituacao, Long> porSituacao = new EnumMap<>(FiltroSituacao.class);
        for (FiltroSituacao s : FiltroSituacao.values()) {
            porSituacao.put(s, todos.stream().filter(i -> s.aceita(i.situacao())).count());
        }

        List<Item> naSituacao = todos.stream()
                .filter(i -> f.situacao().aceita(i.situacao()))
                .filter(i -> !f.salvos() || i.salvo())
                .toList();
        Facetas facetas = facetas(naSituacao);

        String q = Classificacao.semAcento(f.q());
        List<Item> filtrados = naSituacao.stream()
                .filter(i -> q.isEmpty() || contem(i.edital(), q))
                .filter(i -> vazio(f.area()) || i.edital().getListaAreas().contains(f.area()))
                .filter(i -> vazio(f.mecanismo()) || f.mecanismo().equals(i.edital().getMecanismo()))
                .filter(i -> vazio(f.abrangencia()) || f.abrangencia().equals(i.edital().getAbrangencia()))
                .filter(i -> vazio(f.municipio()) || f.municipio().equals(i.edital().getMunicipio()))
                .filter(i -> vazio(f.proponente()) || i.edital().getListaProponentes().contains(f.proponente()))
                .filter(i -> f.valor() == null || f.valor().aceita(i.edital().getValor()))
                .sorted(ordem(f.ordem(), f.situacao()))
                .toList();

        int paginas = Math.max(1, (filtrados.size() + POR_PAGINA - 1) / POR_PAGINA);
        int pagina = Math.min(f.pagina(), paginas);
        List<Item> daPagina = filtrados.subList((pagina - 1) * POR_PAGINA, Math.min(filtrados.size(), pagina * POR_PAGINA));

        return new Resultado(daPagina, filtrados.size(), pagina, paginas, facetas, f,
                sincronizacoes.findFirstByOrderByQuandoDesc().orElse(null),
                sincronizacoes.findFirstBySucessoTrueOrderByQuandoDesc().orElse(null),
                podeAtualizar(), porSituacao);
    }

    @Transactional(readOnly = true)
    public Detalhe detalhe(Long id, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        LocalDateTime agora = LocalDateTime.now(relogio);
        EditalPublico e = editais.findById(id).orElseThrow(ProjetoNaoEncontradoException::new);
        Set<Long> meusSalvos = salvos.idsSalvos(eu.getId());
        List<Projeto> meusGestor = projetos.findDoUsuario(eu.getId()).stream().filter(p -> p.ehGestor(eu.getId())).toList();
        Set<String> areas = new HashSet<>(e.getListaAreas());
        areas.remove("Outra");
        List<Item> parecidos = editais.ativosTerminandoDesde(agora).stream()
                .filter(x -> !x.getId().equals(e.getId()))
                .filter(x -> x.getListaAreas().stream().anyMatch(areas::contains)
                        || (e.getMecanismo() != null && !Classificacao.OUTRO.equals(e.getMecanismo())
                            && e.getMecanismo().equals(x.getMecanismo())))
                .map(x -> item(x, agora, meusSalvos))
                .filter(x -> x.situacao().inscricoesAbertas())
                .sorted(ordem(Ordem.PRAZO, FiltroSituacao.ABERTAS))
                .limit(3)
                .toList();
        return new Detalhe(item(e, agora, meusSalvos), meusGestor, parecidos);
    }

    /** Resumo para a Home: quantos estão abertos e os três que acabam primeiro. */
    @Transactional(readOnly = true)
    public ResumoHome resumoHome(String emailLogado) {
        Usuario eu = usuario(emailLogado);
        LocalDateTime agora = LocalDateTime.now(relogio);
        Set<Long> meusSalvos = salvos.idsSalvos(eu.getId());
        List<Item> abertos = editais.ativosTerminandoDesde(agora).stream()
                .map(e -> item(e, agora, meusSalvos))
                .filter(i -> i.situacao().inscricoesAbertas())
                .toList();
        List<Item> primeiros = abertos.stream().filter(i -> i.edital().getInscricoesAte() != null)
                .sorted(ordem(Ordem.PRAZO, FiltroSituacao.ABERTAS)).limit(3).toList();
        long novos = abertos.stream().filter(Item::novo).count();
        return new ResumoHome(abertos.size(), primeiros, novos);
    }

    // ---------- salvar e levar para projeto ----------

    /** Marca ou desmarca o edital como salvo. Devolve true se ficou salvo. */
    @Transactional
    public boolean alternarSalvo(Long editalId, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        EditalPublico e = editais.findById(editalId).orElseThrow(ProjetoNaoEncontradoException::new);
        Optional<EditalSalvo> atual = salvos.findByUsuarioIdAndEditalId(eu.getId(), e.getId());
        if (atual.isPresent()) {
            salvos.delete(atual.get());
            return false;
        }
        salvos.save(new EditalSalvo(eu, e, LocalDateTime.now(relogio)));
        return true;
    }

    /**
     * Endereço do formulário "Novo edital" do projeto já preenchido com os dados deste edital público.
     * A pessoa confere, acrescenta os documentos exigidos e salva; as regras normais do cadastro valem.
     */
    @Transactional(readOnly = true)
    public String enderecoParaProjeto(Long editalId, Long projetoId, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        EditalPublico e = editais.findById(editalId).orElseThrow(ProjetoNaoEncontradoException::new);
        Projeto p = projetos.findVisivel(projetoId == null ? -1L : projetoId, eu.getId())
                .orElseThrow(() -> new RegraDeNegocioException("Escolha um dos seus projetos."));
        if (!p.ehGestor(eu.getId())) {
            throw new RegraDeNegocioException("Só o criador e os gerentes do projeto cadastram editais nele.");
        }
        StringBuilder url = new StringBuilder("/projetos/" + p.getId() + "/editais/novo?origem=" + e.getId());
        return url.toString();
    }

    @Transactional(readOnly = true)
    public Optional<EditalPublico> buscarPorId(Long id) {
        return editais.findById(id);
    }

    // ---------- apoio ----------

    private Item item(EditalPublico e, LocalDateTime agora, Set<Long> meusSalvos) {
        SituacaoEdital s = e.situacao(agora);
        Long dias = null;
        if (e.getInscricoesAte() != null && s != SituacaoEdital.ENCERRADA) {
            dias = java.time.temporal.ChronoUnit.DAYS.between(agora.toLocalDate(), e.getInscricoesAte().toLocalDate());
        }
        boolean novo = e.getDescobertoEm() != null && e.getDescobertoEm().isAfter(agora.minusDays(7));
        return new Item(e, s, dias, meusSalvos.contains(e.getId()), novo);
    }

    private static Comparator<Item> ordem(Ordem ordem, FiltroSituacao situacao) {
        Comparator<Item> porPrazo = Comparator.comparing(
                (Item i) -> i.edital().getInscricoesAte(), Comparator.nullsLast(Comparator.naturalOrder()));
        if (situacao == FiltroSituacao.ENCERRADAS) {
            porPrazo = porPrazo.reversed();
        }
        return switch (ordem) {
            case NOVOS -> Comparator.comparing((Item i) -> i.edital().getDescobertoEm()).reversed().thenComparing(porPrazo);
            case VALOR -> Comparator.comparing((Item i) -> i.edital().getValor(),
                    Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder())).thenComparing(porPrazo);
            case PRAZO -> porPrazo.thenComparing(i -> i.edital().getTitulo());
        };
    }

    private static Facetas facetas(List<Item> itens) {
        return new Facetas(
                contar(itens, i -> i.edital().getListaAreas()),
                contar(itens, i -> lista(i.edital().getMecanismo())),
                contar(itens, i -> lista(i.edital().getAbrangencia())),
                contar(itens, i -> lista(i.edital().getMunicipio())),
                contar(itens, i -> i.edital().getListaProponentes()));
    }

    private static List<String> lista(String s) {
        return s == null ? List.of() : List.of(s);
    }

    private static List<Opcao> contar(List<Item> itens, Function<Item, List<String>> valores) {
        Map<String, Long> conta = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Item i : itens) {
            for (String v : valores.apply(i)) {
                conta.merge(v, 1L, Long::sum);
            }
        }
        return conta.entrySet().stream().map(x -> new Opcao(x.getKey(), x.getValue())).toList();
    }

    private static boolean contem(EditalPublico e, String q) {
        String alvo = Classificacao.semAcento(String.join(" ",
                Objects.toString(e.getTitulo(), ""), Objects.toString(e.getOrgao(), ""),
                Objects.toString(e.getDescricao(), ""), Objects.toString(e.getMunicipio(), "")));
        for (String palavra : q.split("\\s+")) {
            if (!alvo.contains(palavra)) {
                return false;
            }
        }
        return true;
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }
}
