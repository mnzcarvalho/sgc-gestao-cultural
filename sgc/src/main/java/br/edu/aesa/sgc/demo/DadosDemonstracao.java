package br.edu.aesa.sgc.demo;

import br.edu.aesa.sgc.catalogo.CatalogoInicial;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.edital.StatusInscricao;
import br.edu.aesa.sgc.historico.Evento;
import br.edu.aesa.sgc.historico.EventoRepository;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.orcamento.EtapaOrcamento;
import br.edu.aesa.sgc.orcamento.ItemOrcamento;
import br.edu.aesa.sgc.orcamento.ItemOrcamentoRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.tarefa.StatusTarefa;
import br.edu.aesa.sgc.tarefa.Tarefa;
import br.edu.aesa.sgc.tarefa.TarefaRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;

/**
 * Dados de demonstração: 5 contas que colaboram entre si e 10 projetos em fases diferentes
 * (concluído, em execução, inscrito, em recurso, prestando contas, não contemplado...).
 *
 * Só roda com o perfil "demo":  mvn spring-boot:run -Dspring-boot.run.profiles=demo
 * Se as contas de demonstração já existirem, não faz nada (pode rodar de novo sem duplicar).
 * Todas as contas usam a senha {@value #SENHA}. Os dados são fictícios.
 */
@Component
@Profile("demo")
@Order(Ordered.LOWEST_PRECEDENCE)
public class DadosDemonstracao implements ApplicationRunner {

    public static final String SENHA = "teste123";
    /** E-mails das contas, na ordem: Marina, Rafael, Juliana, Tiago, Lúcia. */
    static final List<String> EMAILS = List.of(
            "teste1@sgc.com", "teste2@sgc.com", "teste3@sgc.com", "teste4@sgc.com", "teste5@sgc.com");

    private static final Logger log = LoggerFactory.getLogger(DadosDemonstracao.class);

    private final UsuarioRepository usuarios;
    private final ProjetoRepository projetos;
    private final ContatoRepository contatos;
    private final OpcaoRepository opcoes;
    private final TarefaRepository tarefas;
    private final EditalRepository editais;
    private final ItemOrcamentoRepository orcamento;
    private final DocumentoRepository documentos;
    private final EventoRepository eventos;
    private final ArmazenamentoDeArquivos armazenamento;
    private final PasswordEncoder encoder;
    private final CatalogoInicial catalogoInicial;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    /** 5 = cenário completo; 3 = cenário enxuto (Marina, Rafael e Juliana, 4 projetos). */
    @Value("${sgc.demo.contas:5}")
    private int quantidadeDeContas = 5;

    private LocalDate hoje;
    private Map<String, Opcao> funcoes;
    private Map<String, Opcao> categorias;
    private final Map<Long, Integer> posicoes = new HashMap<>();

    public DadosDemonstracao(UsuarioRepository usuarios, ProjetoRepository projetos, ContatoRepository contatos,
                             OpcaoRepository opcoes, TarefaRepository tarefas, EditalRepository editais,
                             ItemOrcamentoRepository orcamento, DocumentoRepository documentos, EventoRepository eventos,
                             ArmazenamentoDeArquivos armazenamento, PasswordEncoder encoder,
                             CatalogoInicial catalogoInicial, PlatformTransactionManager tm, Clock relogio) {
        this.usuarios = usuarios;
        this.projetos = projetos;
        this.contatos = contatos;
        this.opcoes = opcoes;
        this.tarefas = tarefas;
        this.editais = editais;
        this.orcamento = orcamento;
        this.documentos = documentos;
        this.eventos = eventos;
        this.armazenamento = armazenamento;
        this.encoder = encoder;
        this.catalogoInicial = catalogoInicial;
        this.transacao = new TransactionTemplate(tm);
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (usuarios.findByEmail(EMAILS.get(0)).isPresent()) {
            log.info("Dados de demonstração já existem; nada a fazer.");
            return;
        }
        catalogoInicial.run(args);   // garante funções e categorias padrão antes de usar
        if (quantidadeDeContas == 3) {
            transacao.executeWithoutResult(s -> criarEnxuto());
            log.info("Dados de demonstração criados: 3 contas ({} a {}).", EMAILS.get(0), EMAILS.get(2));
            return;
        }
        transacao.executeWithoutResult(s -> criarTudo());
        log.info("Dados de demonstração criados: 5 contas ({} a {}).", EMAILS.get(0), EMAILS.get(4));
    }

    // ------------------------------------------------------------------ cenário enxuto (3 contas)

    private void criarEnxuto() {
        hoje = LocalDate.now(relogio);
        funcoes = padroes(TipoOpcao.FUNCAO);
        categorias = padroes(TipoOpcao.CATEGORIA_DOC);

        Usuario marina = conta("Marina Albuquerque", EMAILS.get(0), new Color(0xC2410C),
                "Produtora cultural em Recife desde 2012. Coordenou o Festival Frevo na Rua e projetos do Funcultura e da PNAB.",
                "https://marina.sgc-demo.test");
        Usuario rafael = conta("Rafael Nascimento", EMAILS.get(1), new Color(0x1D4ED8),
                "Músico e produtor musical de Olinda. Pesquisa maracatu de baque solto e música eletrônica.",
                "https://rafael.sgc-demo.test");
        Usuario juliana = conta("Juliana Ferraz", EMAILS.get(2), new Color(0x7C3AED),
                "Cineasta de Caruaru. Dirigiu três curtas exibidos em festivais do Nordeste.", null);

        Contato biu = contato(marina, "Seu Biu do Pife", "81987651234", null,
                "Mestre de pífano, 40 anos de carreira. Participou do Festival de Inverno de Garanhuns.");
        Contato carla = contato(marina, "Carla Menezes", "81996543210", "carla.luz@sgc-demo.test",
                "Iluminadora cênica. Trabalhou em espetáculos de dança e circo no Recife.");
        Contato pedro = contato(juliana, "Pedro Lins", "81991112233", "pedro.lins@sgc-demo.test",
                "Diretor de fotografia. Formado em Cinema pela UFPE.");
        Contato zeRamos = contato(rafael, "Mestre Zé Ramos", "81973336666", null,
                "Percussionista, mestre de maracatu rural em Nazaré da Mata.");

        // 1. PREPARANDO INSCRIÇÃO: a conferência mostra o que falta
        Projeto frevo = projeto("Festival Frevo na Rua 2026",
                "Três dias de frevo de rua no Bairro do Recife, com orquestras, passistas e oficinas abertas.",
                hoje.plusMonths(6), marina, Map.of(rafael, Papel.GERENTE, juliana, Papel.COLABORADOR),
                new BigDecimal("120000"));
        funcoesDe(frevo, marina, "Direção geral", "Produção executiva");
        funcoesDe(frevo, rafael, "Músico", "Produção");
        funcoesDe(frevo, juliana, "Cinegrafista");
        Integrante iBiu = naEquipe(frevo, biu, "Músico");
        Integrante iCarla = naEquipe(frevo, carla, "Iluminador");
        editalDe(frevo, "Funcultura Geral 2026", "Fundarpe", hoje.plusDays(12),
                StatusInscricao.PREPARANDO, null, null, "RG", "CPF", "Currículo", "Portfólio", "Comprovante de residência");
        Integrante iMarina = frevo.garantirIntegrante(marina);
        Integrante iRafael = frevo.garantirIntegrante(rafael);
        tarefa(frevo, marina, "Montar o orçamento", iMarina, -10, StatusTarefa.FEITO);
        tarefa(frevo, marina, "Escrever a justificativa", iMarina, 4, StatusTarefa.FAZENDO);
        tarefa(frevo, rafael, "Fechar as orquestras", iRafael, -2, StatusTarefa.FAZENDO);   // atrasada
        tarefa(frevo, marina, "Pedir RG do Seu Biu", iBiu, 6, StatusTarefa.A_FAZER);
        tarefa(frevo, juliana, "Vídeo de apresentação", frevo.garantirIntegrante(juliana), 9, StatusTarefa.A_FAZER);
        itens(frevo, new Object[][]{
                {EtapaOrcamento.PRE_PRODUCAO, "Coordenação de produção", "mês", 4, "6000"},
                {EtapaOrcamento.PRODUCAO, "Cachê de orquestra de frevo", "cachê", 6, "8500"},
                {EtapaOrcamento.PRODUCAO, "Palco, som e luz", "diária", 3, "9800"},
                {EtapaOrcamento.DIVULGACAO, "Identidade visual e peças", "serviço", 1, "4500"},
                {EtapaOrcamento.TRIBUTOS, "ISS e taxas", "verba", 1, "3200"}});
        historico(frevo, marina, "criou o projeto", 40);
        documento(frevo, iMarina, "Currículo", "curriculo-marina.pdf", null);
        documento(frevo, iRafael, "Portfólio", "portfolio-rafael.pdf", null);
        documento(frevo, iCarla, "Comprovante de residência", "residencia-carla.pdf", hoje.plusDays(5));   // vence antes do prazo
        documento(frevo, iBiu, "CPF", "cpf-seu-biu.pdf", null);

        // 2. EM EXECUÇÃO
        Projeto mestres = projeto("Documentário Mestres do Agreste",
                "Longa documental sobre mestres de cultura popular de Caruaru, Bezerros e Arcoverde.",
                hoje.plusMonths(5), juliana, Map.of(marina, Papel.GERENTE, rafael, Papel.COLABORADOR),
                new BigDecimal("180000"));
        funcoesDe(mestres, juliana, "Direção geral", "Roteirista");
        funcoesDe(mestres, marina, "Produção executiva");
        funcoesDe(mestres, rafael, "Músico");
        Integrante iPedro = naEquipe(mestres, pedro, "Cinegrafista");
        editalDe(mestres, "PNAB Audiovisual Pernambuco", "Secult-PE", hoje.minusMonths(6),
                StatusInscricao.EM_EXECUCAO, "Relatório de execução", hoje.plusDays(18),
                "RG", "CPF", "Currículo", "Comprovante de residência");
        Integrante iJuliana = mestres.garantirIntegrante(juliana);
        Integrante iMarinaM = mestres.garantirIntegrante(marina);
        tarefa(mestres, juliana, "Gravar em Bezerros", iPedro, -40, StatusTarefa.FEITO);
        tarefa(mestres, juliana, "Gravar em Arcoverde", iPedro, 6, StatusTarefa.FAZENDO);
        tarefa(mestres, marina, "Relatório parcial para a Secult", iMarinaM, 18, StatusTarefa.A_FAZER);
        tarefa(mestres, juliana, "Contratar montador", iJuliana, -3, StatusTarefa.A_FAZER);   // atrasada
        tarefa(mestres, rafael, "Trilha sonora original", mestres.garantirIntegrante(rafael), 60, StatusTarefa.A_FAZER);
        itens(mestres, new Object[][]{
                {EtapaOrcamento.PRE_PRODUCAO, "Pesquisa e roteiro", "serviço", 1, "15000"},
                {EtapaOrcamento.PRODUCAO, "Diárias de equipe de filmagem", "diária", 20, "3200"},
                {EtapaOrcamento.POS_PRODUCAO, "Montagem", "mês", 3, "7000"},
                {EtapaOrcamento.DIVULGACAO, "Lançamento e cópias de exibição", "verba", 1, "9000"}});
        historico(mestres, juliana, "criou o projeto", 240);
        historico(mestres, marina, "mudou o edital \"PNAB Audiovisual Pernambuco\" para Em execução", 60);
        documento(mestres, iPedro, "RG", "rg-pedro-lins.pdf", hoje.plusYears(4));
        documento(mestres, iPedro, "Certidões negativas", "certidoes-pedro.pdf", hoje.plusDays(9));   // vence logo
        documento(mestres, iJuliana, "Comprovante de residência", "residencia-juliana.pdf", hoje.minusDays(5));   // vencido

        // 3. INSCRITO, esperando resultado
        Projeto disco = projeto("Disco Maracatu Eletrônico",
                "Álbum que mistura baque solto da Zona da Mata com sintetizadores, gravado com mestres de Nazaré da Mata.",
                hoje.plusMonths(10), rafael, Map.of(juliana, Papel.COLABORADOR), null);
        funcoesDe(disco, rafael, "Direção geral", "Músico");
        funcoesDe(disco, juliana, "Cinegrafista");
        Integrante iZe = naEquipe(disco, zeRamos, "Músico");
        editalDe(disco, "Funcultura Música 2026", "Fundarpe", hoje.minusDays(12),
                StatusInscricao.INSCRITO, "Resultado preliminar", hoje.plusDays(8),
                "RG", "CPF", "Currículo", "Portfólio", "Carta de anuência");
        Integrante iRafaelD = disco.garantirIntegrante(rafael);
        tarefa(disco, rafael, "Cartas de anuência dos mestres", iZe, -20, StatusTarefa.FEITO);
        tarefa(disco, rafael, "Enviar inscrição", iRafaelD, -12, StatusTarefa.FEITO);
        tarefa(disco, rafael, "Agendar estúdio (se aprovado)", iRafaelD, 30, StatusTarefa.A_FAZER);
        tarefa(disco, juliana, "Roteiro do clipe", disco.garantirIntegrante(juliana), 45, StatusTarefa.A_FAZER);
        itens(disco, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Estúdio de gravação", "diária", 12, "1200"},
                {EtapaOrcamento.PRODUCAO, "Cachê de músicos", "cachê", 8, "1500"},
                {EtapaOrcamento.POS_PRODUCAO, "Mixagem e masterização", "faixa", 10, "800"}});
        historico(disco, rafael, "criou o projeto", 70);
        historico(disco, rafael, "mudou o edital \"Funcultura Música 2026\" para Inscrito", 12);
        documento(disco, iZe, "Carta de anuência", "anuencia-ze-ramos.pdf", null);
        documento(disco, iRafaelD, "Portfólio", "portfolio-rafael.pdf", null);

        // 4. CONCLUÍDO
        Projeto sarau = projeto("Sarau Literário Palavra Solta",
                "Doze saraus mensais na biblioteca municipal, com microfone aberto e cordelistas convidados.",
                hoje.minusMonths(4), marina, Map.of(juliana, Papel.COLABORADOR), new BigDecimal("24000"));
        funcoesDe(sarau, marina, "Direção geral", "Produção");
        funcoesDe(sarau, juliana, "Cinegrafista");
        editalDe(sarau, "Edital Literatura Viva 2025", "Prefeitura do Recife", hoje.minusMonths(16),
                StatusInscricao.CONCLUIDO, null, null, "RG", "CPF");
        tarefasFeitas(sarau, marina, -300, "Programação dos 12 saraus", "Convidar cordelistas", "Realizar os saraus",
                "Prestação de contas");
        itens(sarau, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Cachê de convidados", "cachê", 12, "1200"},
                {EtapaOrcamento.PRODUCAO, "Som", "diária", 12, "450"}});
        historico(sarau, marina, "criou o projeto", 500);
        historico(sarau, marina, "mudou o edital \"Edital Literatura Viva 2025\" para Concluído", 120);
    }

    // ------------------------------------------------------------------ cenário

    private void criarTudo() {
        hoje = LocalDate.now(relogio);
        funcoes = padroes(TipoOpcao.FUNCAO);
        categorias = padroes(TipoOpcao.CATEGORIA_DOC);

        Usuario marina = conta("Marina Albuquerque", EMAILS.get(0), new Color(0xC2410C),
                "Produtora cultural em Recife desde 2012. Coordenou o Festival Frevo na Rua e projetos do Funcultura e da PNAB.",
                "https://marina.sgc-demo.test");
        Usuario rafael = conta("Rafael Nascimento", EMAILS.get(1), new Color(0x1D4ED8),
                "Músico e produtor musical de Olinda. Pesquisa maracatu de baque solto e música eletrônica.",
                "https://rafael.sgc-demo.test");
        Usuario juliana = conta("Juliana Ferraz", EMAILS.get(2), new Color(0x7C3AED),
                "Cineasta de Caruaru. Dirigiu três curtas exibidos em festivais do Nordeste.",
                null);
        Usuario tiago = conta("Tiago Moura", EMAILS.get(3), new Color(0x0F766E),
                "Fotógrafo e designer gráfico. Assina a identidade visual de festivais e exposições em Pernambuco.",
                "https://tiago.sgc-demo.test");
        Usuario lucia = conta("Lúcia Barbosa", EMAILS.get(4), new Color(0xA16207),
                "Arte-educadora em Garanhuns. Leva xilogravura e literatura de cordel para escolas públicas.",
                null);

        // agenda particular (pessoas sem login)
        Contato biu = contato(marina, "Seu Biu do Pife", "81987651234", null,
                "Mestre de pífano, 40 anos de carreira. Participou do Festival de Inverno de Garanhuns.");
        Contato carla = contato(marina, "Carla Menezes", "81996543210", "carla.luz@sgc-demo.test",
                "Iluminadora cênica. Trabalhou em espetáculos de dança e circo no Recife.");
        Contato nana = contato(marina, "Dona Nanã Ribeiro", "8132214567", null,
                "Cozinheira tradicional, guardiã de receitas de família há três gerações.");
        Contato pedro = contato(juliana, "Pedro Lins", "81991112233", "pedro.lins@sgc-demo.test",
                "Diretor de fotografia. Formado em Cinema pela UFPE.");
        Contato anaClara = contato(juliana, "Ana Clara Souza", "81988887777", null,
                "Roteirista de documentários sobre cultura popular.");
        Contato bia = contato(rafael, "Bia Siqueira", "81985554444", "bia.canta@sgc-demo.test",
                "Cantora e compositora de coco e ciranda.");
        Contato zeRamos = contato(rafael, "Mestre Zé Ramos", "81973336666", null,
                "Percussionista, mestre de maracatu rural em Nazaré da Mata.");
        Contato josue = contato(lucia, "Josué Borges", "87999998888", null,
                "Xilogravurista de Bezerros, ilustrador de cordéis.");
        Contato renata = contato(tiago, "Renata Prado", "81984443322", "renata.prado@sgc-demo.test",
                "Assistente de fotografia e tratamento de imagem.");

        // 1. CONCLUÍDO
        Projeto frevo = projeto("Festival Frevo na Rua 2025",
                "Três dias de frevo de rua no Bairro do Recife, com orquestras, passistas e oficinas abertas.",
                hoje.minusMonths(7), marina, Map.of(rafael, Papel.GERENTE, tiago, Papel.COLABORADOR),
                new BigDecimal("120000"));
        funcoesDe(frevo, marina, "Direção geral", "Produção executiva");
        funcoesDe(frevo, rafael, "Músico", "Produção");
        funcoesDe(frevo, tiago, "Fotógrafo", "Designer");
        Integrante iBiu = naEquipe(frevo, biu, "Músico");
        Integrante iCarla = naEquipe(frevo, carla, "Iluminador");
        editalDe(frevo, "Funcultura Geral 2024/2025", "Fundarpe", hoje.minusMonths(16),
                StatusInscricao.CONCLUIDO, null, null, "RG", "CPF", "Currículo", "Portfólio");
        tarefasFeitas(frevo, marina, -260, "Montar o orçamento", "Escrever o projeto", "Inscrever no Funcultura",
                "Assinar o termo de compromisso", "Contratar orquestras", "Licença da prefeitura para a rua",
                "Montagem do palco", "Realizar o festival", "Relatório de execução", "Prestação de contas entregue");
        itens(frevo, new Object[][]{
                {EtapaOrcamento.PRE_PRODUCAO, "Coordenação de produção", "mês", 4, "6000"},
                {EtapaOrcamento.PRODUCAO, "Cachê de orquestra de frevo", "cachê", 6, "8500"},
                {EtapaOrcamento.PRODUCAO, "Palco, som e luz", "diária", 3, "9800"},
                {EtapaOrcamento.DIVULGACAO, "Identidade visual e peças", "serviço", 1, "4500"},
                {EtapaOrcamento.POS_PRODUCAO, "Registro em vídeo", "serviço", 1, "6000"},
                {EtapaOrcamento.TRIBUTOS, "ISS e taxas", "verba", 1, "3200"}});
        historico(frevo, marina, "criou o projeto", 420);
        historico(frevo, rafael, "mudou o edital \"Funcultura Geral 2024/2025\" para Contemplado", 330);
        historico(frevo, marina, "mudou o edital \"Funcultura Geral 2024/2025\" para Concluído", 40);
        documento(frevo, frevo.garantirIntegrante(rafael), "Currículo", "curriculo-rafael.pdf", null);
        documento(frevo, iBiu, "RG", "rg-seu-biu.pdf", null);
        documento(frevo, iCarla, "Portfólio", "portfolio-carla.pdf", null);

        // 2. EM EXECUÇÃO
        Projeto mestres = projeto("Documentário Mestres do Agreste",
                "Longa documental sobre mestres de cultura popular de Caruaru, Bezerros e Arcoverde.",
                hoje.plusMonths(5), juliana, Map.of(tiago, Papel.GERENTE, marina, Papel.COLABORADOR),
                new BigDecimal("180000"));
        funcoesDe(mestres, juliana, "Direção geral", "Roteirista");
        funcoesDe(mestres, tiago, "Fotógrafo", "Produção");
        funcoesDe(mestres, marina, "Produção executiva");
        Integrante iPedro = naEquipe(mestres, pedro, "Cinegrafista");
        Integrante iAnaClara = naEquipe(mestres, anaClara, "Roteirista");
        editalDe(mestres, "PNAB Audiovisual Pernambuco", "Secult-PE", hoje.minusMonths(6),
                StatusInscricao.EM_EXECUCAO, "Relatório de execução", hoje.plusDays(18),
                "RG", "CPF", "Currículo", "Comprovante de residência");
        Integrante iJuliana = mestres.garantirIntegrante(juliana);
        Integrante iTiago = mestres.garantirIntegrante(tiago);
        Integrante iMarinaM = mestres.garantirIntegrante(marina);
        tarefa(mestres, juliana, "Pesquisa de personagens", iAnaClara, -120, StatusTarefa.FEITO);
        tarefa(mestres, juliana, "Gravar em Bezerros", iPedro, -40, StatusTarefa.FEITO);
        tarefa(mestres, tiago, "Gravar em Arcoverde", iPedro, 6, StatusTarefa.FAZENDO);
        tarefa(mestres, juliana, "Decupagem do material bruto", iJuliana, 12, StatusTarefa.FAZENDO);
        tarefa(mestres, marina, "Relatório parcial para a Secult", iMarinaM, 18, StatusTarefa.A_FAZER);
        tarefa(mestres, juliana, "Contratar montador", iJuliana, -3, StatusTarefa.A_FAZER);   // atrasada
        tarefa(mestres, tiago, "Fotos still dos mestres", iTiago, 25, StatusTarefa.A_FAZER);
        tarefa(mestres, juliana, "Trilha sonora original", null, 60, StatusTarefa.A_FAZER);
        itens(mestres, new Object[][]{
                {EtapaOrcamento.PRE_PRODUCAO, "Pesquisa e roteiro", "serviço", 1, "15000"},
                {EtapaOrcamento.PRODUCAO, "Diárias de equipe de filmagem", "diária", 20, "3200"},
                {EtapaOrcamento.PRODUCAO, "Aluguel de câmera e lentes", "diária", 20, "900"},
                {EtapaOrcamento.PRODUCAO, "Transporte e hospedagem no Agreste", "verba", 1, "14000"},
                {EtapaOrcamento.POS_PRODUCAO, "Montagem", "mês", 3, "7000"},
                {EtapaOrcamento.POS_PRODUCAO, "Finalização de som e cor", "serviço", 1, "18000"},
                {EtapaOrcamento.DIVULGACAO, "Lançamento e cópias de exibição", "verba", 1, "9000"}});
        historico(mestres, juliana, "criou o projeto", 240);
        historico(mestres, tiago, "mudou o edital \"PNAB Audiovisual Pernambuco\" para Em execução", 60);
        historico(mestres, juliana, "moveu a tarefa \"Gravar em Bezerros\" para Feito", 38);
        documento(mestres, iPedro, "RG", "rg-pedro-lins.pdf", hoje.plusYears(4));
        documento(mestres, iPedro, "Certidões negativas", "certidoes-pedro.pdf", hoje.plusDays(9));   // vence logo
        documento(mestres, iJuliana, "Currículo", "curriculo-juliana.pdf", null);
        documento(mestres, iTiago, "Comprovante de residência", "residencia-tiago.pdf", hoje.minusDays(5));   // vencido

        // 3. INSCRITO, esperando resultado
        Projeto disco = projeto("Disco Maracatu Eletrônico",
                "Álbum que mistura baque solto da Zona da Mata com sintetizadores, gravado com mestres de Nazaré da Mata.",
                hoje.plusMonths(10), rafael, Map.of(juliana, Papel.COLABORADOR, lucia, Papel.COLABORADOR), null);
        funcoesDe(disco, rafael, "Direção geral", "Músico");
        funcoesDe(disco, juliana, "Cinegrafista");
        funcoesDe(disco, lucia, "Designer");
        Integrante iZe = naEquipe(disco, zeRamos, "Músico");
        Integrante iBia = naEquipe(disco, bia, "Músico");
        editalDe(disco, "Funcultura Música 2026", "Fundarpe", hoje.minusDays(12),
                StatusInscricao.INSCRITO, "Resultado preliminar", hoje.plusDays(8),
                "RG", "CPF", "Currículo", "Portfólio", "Carta de anuência");
        Integrante iRafael = disco.garantirIntegrante(rafael);
        tarefa(disco, rafael, "Pré-produção das faixas", iRafael, -30, StatusTarefa.FEITO);
        tarefa(disco, rafael, "Cartas de anuência dos mestres", iZe, -20, StatusTarefa.FEITO);
        tarefa(disco, rafael, "Enviar inscrição", iRafael, -12, StatusTarefa.FEITO);
        tarefa(disco, rafael, "Agendar estúdio (se aprovado)", iRafael, 30, StatusTarefa.A_FAZER);
        tarefa(disco, juliana, "Roteiro do clipe", disco.garantirIntegrante(juliana), 45, StatusTarefa.A_FAZER);
        tarefa(disco, lucia, "Rascunhos da capa", disco.garantirIntegrante(lucia), 20, StatusTarefa.FAZENDO);
        itens(disco, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Estúdio de gravação", "diária", 12, "1200"},
                {EtapaOrcamento.PRODUCAO, "Cachê de músicos", "cachê", 8, "1500"},
                {EtapaOrcamento.POS_PRODUCAO, "Mixagem e masterização", "faixa", 10, "800"},
                {EtapaOrcamento.DIVULGACAO, "Capa e encarte", "serviço", 1, "3500"}});
        historico(disco, rafael, "criou o projeto", 70);
        historico(disco, rafael, "mudou o edital \"Funcultura Música 2026\" para Inscrito", 12);
        documento(disco, iZe, "Carta de anuência", "anuencia-ze-ramos.pdf", null);
        documento(disco, iBia, "RG", "rg-bia.pdf", null);
        documento(disco, iRafael, "Portfólio", "portfolio-rafael.pdf", null);

        // 4. PRESTANDO CONTAS
        Projeto xilo = projeto("Oficinas de Xilogravura nas Escolas",
                "Oito oficinas de xilogravura e cordel em escolas públicas de Garanhuns, com exposição final.",
                hoje.minusDays(20), lucia, Map.of(marina, Papel.GERENTE), new BigDecimal("45000"));
        funcoesDe(xilo, lucia, "Direção geral", "Produção");
        funcoesDe(xilo, marina, "Produção executiva");
        Integrante iJosue = naEquipe(xilo, josue, "Designer");
        editalDe(xilo, "PNAB Garanhuns — Formação", "Prefeitura de Garanhuns", hoje.minusMonths(9),
                StatusInscricao.PRESTANDO_CONTAS, "Prestação de contas", hoje.plusDays(4),
                "RG", "CPF", "Comprovante de residência");
        Integrante iLucia = xilo.garantirIntegrante(lucia);
        Integrante iMarinaX = xilo.garantirIntegrante(marina);
        tarefasFeitas(xilo, lucia, -200, "Acordo com as escolas", "Compra de madeira e goivas", "Oficina 1 a 4",
                "Oficina 5 a 8", "Exposição final");
        tarefa(xilo, marina, "Juntar notas fiscais", iMarinaX, 2, StatusTarefa.FAZENDO);
        tarefa(xilo, lucia, "Relatório fotográfico", iLucia, 3, StatusTarefa.FAZENDO);
        tarefa(xilo, lucia, "Lista de presença assinada", iJosue, -2, StatusTarefa.A_FAZER);   // atrasada
        itens(xilo, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Cachê de oficineiro", "oficina", 8, "1800"},
                {EtapaOrcamento.PRODUCAO, "Material (madeira, tinta, papel)", "kit", 160, "45"},
                {EtapaOrcamento.DIVULGACAO, "Exposição final", "verba", 1, "6000"},
                {EtapaOrcamento.ADMINISTRATIVO, "Contador", "serviço", 1, "2500"}});
        historico(xilo, lucia, "criou o projeto", 300);
        historico(xilo, marina, "mudou o edital \"PNAB Garanhuns — Formação\" para Prestação de contas", 15);
        documento(xilo, iJosue, "RG", "rg-josue.pdf", null);
        documento(xilo, iLucia, "Certidões negativas", "certidoes-lucia.pdf", hoje.plusDays(25));

        // 5. PREPARANDO INSCRIÇÃO (prazo perto)
        Projeto mostra = projeto("Mostra de Cinema de Bairro",
                "Sessões gratuitas ao ar livre em cinco bairros do Recife, com debate e oficina de celular.",
                hoje.plusMonths(8), juliana, Map.of(rafael, Papel.GERENTE, tiago, Papel.COLABORADOR), new BigDecimal("60000"));
        funcoesDe(mostra, juliana, "Direção geral");
        funcoesDe(mostra, rafael, "Produção");
        funcoesDe(mostra, tiago, "Designer");
        editalDe(mostra, "Edital de Mostras e Festivais 2026", "Secult-PE", hoje.plusDays(9),
                StatusInscricao.PREPARANDO, null, null, "RG", "CPF", "Currículo", "Portfólio", "Comprovante de residência");
        Integrante iJulianaM = mostra.garantirIntegrante(juliana);
        Integrante iRafaelM = mostra.garantirIntegrante(rafael);
        Integrante iTiagoM = mostra.garantirIntegrante(tiago);
        tarefa(mostra, juliana, "Escrever a justificativa", iJulianaM, 3, StatusTarefa.FAZENDO);
        tarefa(mostra, rafael, "Orçamento detalhado", iRafaelM, -1, StatusTarefa.FAZENDO);   // atrasada
        tarefa(mostra, juliana, "Cartas das associações de bairro", iRafaelM, 6, StatusTarefa.A_FAZER);
        tarefa(mostra, tiago, "Portfólio em PDF", iTiagoM, 5, StatusTarefa.A_FAZER);
        tarefa(mostra, juliana, "Curadoria de filmes", iJulianaM, 7, StatusTarefa.A_FAZER);
        tarefa(mostra, juliana, "Definir os cinco bairros", iJulianaM, -10, StatusTarefa.FEITO);
        itens(mostra, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Projetor, tela e som", "diária", 10, "1500"},
                {EtapaOrcamento.PRODUCAO, "Licenciamento de filmes", "filme", 15, "600"},
                {EtapaOrcamento.DIVULGACAO, "Cartazes e redes", "verba", 1, "5000"}});
        historico(mostra, juliana, "criou o projeto", 30);
        documento(mostra, iJulianaM, "Currículo", "curriculo-juliana.pdf", null);

        // 6. CONTEMPLADO, esperando o termo
        Projeto mangue = projeto("Exposição Fotográfica Mangue Vivo",
                "Fotografias de pescadores e marisqueiras do manguezal de Itamaracá, com catálogo impresso.",
                hoje.plusMonths(6), tiago, Map.of(lucia, Papel.COLABORADOR, marina, Papel.COLABORADOR), new BigDecimal("38000"));
        funcoesDe(mangue, tiago, "Direção geral", "Fotógrafo");
        funcoesDe(mangue, lucia, "Produção");
        funcoesDe(mangue, marina, "Produção executiva");
        Integrante iRenata = naEquipe(mangue, renata, "Fotógrafo");
        editalDe(mangue, "Prêmio Fotografia Pernambucana", "Fundarpe", hoje.minusMonths(2),
                StatusInscricao.CONTEMPLADO, "Assinatura do termo", hoje.plusDays(12), "RG", "CPF", "Portfólio");
        Integrante iTiagoG = mangue.garantirIntegrante(tiago);
        tarefa(mangue, tiago, "Ensaio em Itamaracá", iTiagoG, -50, StatusTarefa.FEITO);
        tarefa(mangue, tiago, "Seleção das 40 fotos", iRenata, -15, StatusTarefa.FEITO);
        tarefa(mangue, tiago, "Assinar o termo de compromisso", iTiagoG, 12, StatusTarefa.A_FAZER);
        tarefa(mangue, lucia, "Reservar galeria", mangue.garantirIntegrante(lucia), 40, StatusTarefa.A_FAZER);
        tarefa(mangue, tiago, "Orçar gráfica do catálogo", iRenata, 30, StatusTarefa.FAZENDO);
        itens(mangue, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Impressão fine art", "foto", 40, "350"},
                {EtapaOrcamento.PRODUCAO, "Molduras", "unidade", 40, "180"},
                {EtapaOrcamento.DIVULGACAO, "Catálogo impresso", "exemplar", 500, "28"}});
        historico(mangue, tiago, "criou o projeto", 120);
        historico(mangue, tiago, "mudou o edital \"Prêmio Fotografia Pernambucana\" para Contemplado", 6);
        documento(mangue, iRenata, "RG", "rg-renata.pdf", null);
        documento(mangue, iTiagoG, "Portfólio", "portfolio-tiago.pdf", null);

        // 7. NÃO CONTEMPLADO (pausado)
        Projeto circo = projeto("Circo Itinerante Sertão Adentro",
                "Lona de circo que passaria por seis cidades do Sertão do Pajeú. Vamos tentar de novo no próximo ciclo.",
                null, marina, Map.of(juliana, Papel.COLABORADOR), null);
        funcoesDe(circo, marina, "Direção geral");
        funcoesDe(circo, juliana, "Cinegrafista");
        naEquipe(circo, carla, "Iluminador");
        editalDe(circo, "Funcultura Circo 2025", "Fundarpe", hoje.minusMonths(5),
                StatusInscricao.NAO_CONTEMPLADO, null, null, "RG", "CPF", "Currículo");
        tarefa(circo, marina, "Ler o parecer e ajustar o projeto", circo.garantirIntegrante(marina), 60, StatusTarefa.A_FAZER);
        tarefa(circo, marina, "Enviar inscrição", circo.garantirIntegrante(marina), -150, StatusTarefa.FEITO);
        historico(circo, marina, "criou o projeto", 200);
        historico(circo, marina, "mudou o edital \"Funcultura Circo 2025\" para Não contemplado", 90);

        // 8. CONCLUÍDO (ano passado)
        Projeto sarau = projeto("Sarau Literário Palavra Solta",
                "Doze saraus mensais na biblioteca municipal de Garanhuns, com microfone aberto e cordelistas convidados.",
                hoje.minusMonths(11), lucia, Map.of(rafael, Papel.COLABORADOR), new BigDecimal("24000"));
        funcoesDe(sarau, lucia, "Direção geral", "Produção");
        funcoesDe(sarau, rafael, "Músico");
        naEquipe(sarau, josue, "Designer");
        editalDe(sarau, "Edital Literatura Viva 2024", "Prefeitura de Garanhuns", hoje.minusMonths(24),
                StatusInscricao.CONCLUIDO, null, null, "RG", "CPF");
        tarefasFeitas(sarau, lucia, -400, "Programação dos 12 saraus", "Convidar cordelistas", "Realizar os saraus",
                "Prestação de contas");
        itens(sarau, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Cachê de convidados", "cachê", 12, "1200"},
                {EtapaOrcamento.PRODUCAO, "Som", "diária", 12, "450"},
                {EtapaOrcamento.DIVULGACAO, "Cordel impresso do projeto", "exemplar", 300, "8"}});
        historico(sarau, lucia, "criou o projeto", 700);
        historico(sarau, lucia, "mudou o edital \"Edital Literatura Viva 2024\" para Concluído", 320);

        // 9. IDEIA (só interesse)
        Projeto coral = projeto("Coral Comunitário Vozes do Capibaribe",
                "Coral aberto para moradores das margens do Capibaribe, com ensaios semanais e apresentação no fim do ano.",
                hoje.plusMonths(14), rafael, Map.of(lucia, Papel.GERENTE, marina, Papel.COLABORADOR), null);
        funcoesDe(coral, rafael, "Direção geral", "Músico");
        funcoesDe(coral, lucia, "Produção");
        naEquipe(coral, bia, "Músico");
        editalDe(coral, "PNAB Recife 2027 (previsto)", "Prefeitura do Recife", hoje.plusMonths(3),
                StatusInscricao.INTERESSE, null, null, "RG", "CPF", "Comprovante de residência");
        tarefa(coral, rafael, "Conversar com as associações de moradores", coral.garantirIntegrante(rafael), 20, StatusTarefa.A_FAZER);
        tarefa(coral, lucia, "Procurar espaço de ensaio", coral.garantirIntegrante(lucia), 35, StatusTarefa.A_FAZER);
        tarefa(coral, marina, "Rascunho do orçamento", coral.garantirIntegrante(marina), 40, StatusTarefa.A_FAZER);
        historico(coral, rafael, "criou o projeto", 5);

        // 10. EM RECURSO
        Projeto cozinha = projeto("Websérie Cozinha de Terreiro",
                "Seis episódios sobre cozinhas tradicionais de Pernambuco e as histórias de quem cozinha.",
                hoje.plusMonths(9), marina, Map.of(tiago, Papel.GERENTE, juliana, Papel.COLABORADOR), new BigDecimal("90000"));
        funcoesDe(cozinha, marina, "Direção geral", "Roteirista");
        funcoesDe(cozinha, tiago, "Fotógrafo", "Designer");
        funcoesDe(cozinha, juliana, "Cinegrafista");
        Integrante iNana = naEquipe(cozinha, nana, "Ator/Atriz");
        editalDe(cozinha, "PNAB Audiovisual — Websérie", "Secult-PE", hoje.minusDays(45),
                StatusInscricao.EM_RECURSO, "Resultado final", hoje.plusDays(15), "RG", "CPF", "Currículo", "Carta de anuência");
        Integrante iMarinaC = cozinha.garantirIntegrante(marina);
        tarefa(cozinha, marina, "Escrever o recurso", iMarinaC, -4, StatusTarefa.FEITO);
        tarefa(cozinha, marina, "Anexar carta de anuência da Dona Nanã", iNana, -6, StatusTarefa.FEITO);
        tarefa(cozinha, tiago, "Teaser para as redes", cozinha.garantirIntegrante(tiago), 10, StatusTarefa.FAZENDO);
        tarefa(cozinha, juliana, "Lista de locações", cozinha.garantirIntegrante(juliana), 20, StatusTarefa.A_FAZER);
        itens(cozinha, new Object[][]{
                {EtapaOrcamento.PRODUCAO, "Diárias de gravação", "diária", 12, "3500"},
                {EtapaOrcamento.POS_PRODUCAO, "Montagem por episódio", "episódio", 6, "3000"},
                {EtapaOrcamento.DIVULGACAO, "Impulsionamento", "verba", 1, "4000"}});
        historico(cozinha, marina, "criou o projeto", 100);
        historico(cozinha, tiago, "mudou o edital \"PNAB Audiovisual — Websérie\" para Em recurso", 5);
        documento(cozinha, iNana, "Carta de anuência", "anuencia-dona-nana.pdf", null);
    }

    // ------------------------------------------------------------------ ajudantes

    private Map<String, Opcao> padroes(TipoOpcao tipo) {
        Map<String, Opcao> mapa = new HashMap<>();
        opcoes.visiveis(tipo, List.of(-1L)).forEach(o -> mapa.put(o.getNome(), o));
        return mapa;
    }

    private Usuario conta(String nome, String email, Color cor, String mini, String link) {
        Usuario u = new Usuario(nome, email, encoder.encode(SENHA));
        u.definirPerfil(mini, link);
        u.definirFoto(armazenamento.guardarBytes(avatar(nome, cor), "png"));
        return usuarios.save(u);
    }

    private Contato contato(Usuario dono, String nome, String telefone, String email, String mini) {
        Contato c = new Contato(dono, nome, email, telefone, null);
        c.definirPerfil(mini, null);
        return contatos.save(c);
    }

    private Projeto projeto(String nome, String descricao, LocalDate prazo, Usuario criador,
                            Map<Usuario, Papel> outros, BigDecimal teto) {
        Projeto p = new Projeto(nome, descricao, prazo);
        p.adicionarPessoa(criador, Papel.CRIADOR);
        outros.entrySet().stream()
                .sorted(Comparator.comparing(e -> e.getValue().ordinal()))
                .forEach(e -> p.adicionarPessoa(e.getKey(), e.getValue()));
        p.definirLimiteOrcamento(teto);
        return projetos.saveAndFlush(p);
    }

    private void funcoesDe(Projeto p, Usuario u, String... nomes) {
        p.garantirIntegrante(u).definirFuncoes(Arrays.stream(nomes).map(funcoes::get).filter(Objects::nonNull).toList());
    }

    private Integrante naEquipe(Projeto p, Contato c, String... nomesFuncoes) {
        Integrante i = p.adicionarContato(c);
        i.definirFuncoes(Arrays.stream(nomesFuncoes).map(funcoes::get).filter(Objects::nonNull).toList());
        projetos.saveAndFlush(p);
        return p.getIntegrantes().stream().filter(x -> x.getContato() == c).findFirst().orElseThrow();
    }

    private void editalDe(Projeto p, String nome, String orgao, LocalDate prazo, StatusInscricao status,
                          String marco, LocalDate dataMarco, String... exigidos) {
        Edital e = new Edital(p, nome, orgao, prazo, null, List.of(exigidos));
        e.acompanhar(status, marco, dataMarco);
        editais.save(e);
    }

    private void tarefa(Projeto p, Usuario autor, String titulo, Integrante responsavel, int prazoEmDias, StatusTarefa status) {
        projetos.flush();
        long chave = p.getId() * 10 + status.ordinal();
        int pos = posicoes.merge(chave, 1, Integer::sum) - 1;
        LocalDateTime quando = status == StatusTarefa.FEITO
                ? hoje.plusDays(Math.min(prazoEmDias, 0)).atTime(16, 0) : LocalDateTime.now(relogio);
        tarefas.save(new Tarefa(p, autor, titulo, null, responsavel, hoje.plusDays(prazoEmDias), status, pos, quando));
    }

    private void tarefasFeitas(Projeto p, Usuario autor, int inicioEmDias, String... titulos) {
        Integrante eu = p.garantirIntegrante(autor);
        for (int k = 0; k < titulos.length; k++) {
            tarefa(p, autor, titulos[k], eu, inicioEmDias + k * 20, StatusTarefa.FEITO);
        }
    }

    private void itens(Projeto p, Object[][] linhas) {
        int pos = 0;
        for (Object[] l : linhas) {
            orcamento.save(new ItemOrcamento(p, (EtapaOrcamento) l[0], (String) l[1], null, (String) l[2],
                    new BigDecimal(l[3].toString()), new BigDecimal((String) l[4]), null, pos++));
        }
    }

    private void historico(Projeto p, Usuario autor, String acao, int diasAtras) {
        eventos.save(new Evento(p, autor, autor.getNome() + " " + acao,
                hoje.minusDays(diasAtras).atTime(10 + diasAtras % 8, (diasAtras * 7) % 60), Visibilidade.TODOS));
    }

    private void documento(Projeto p, Integrante dono, String categoria, String nomeArquivo, LocalDate validade) {
        projetos.flush();
        byte[] pdf = pdf("Documento de demonstração do SGC: " + categoria + " de " + dono.getNome() + ".");
        String guardado = armazenamento.guardarBytes(pdf, "pdf");
        documentos.save(new Documento(p, dono, categorias.get(categoria), nomeArquivo, guardado, "application/pdf",
                pdf.length, validade, LocalDateTime.now(relogio).minusDays(3)));
    }

    /** Foto de perfil fictícia: círculo colorido com as iniciais. */
    static byte[] avatar(String nome, Color cor) {
        int lado = 256;
        BufferedImage img = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, cor.brighter(), lado, lado, cor.darker()));
            g.fillRect(0, 0, lado, lado);
            String[] partes = nome.split(" ");
            String iniciais = ("" + partes[0].charAt(0) + partes[partes.length - 1].charAt(0)).toUpperCase();
            g.setColor(new Color(0xF5F1EA));
            g.setFont(new Font(Font.SERIF, Font.BOLD, 104));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(iniciais, (lado - fm.stringWidth(iniciais)) / 2, (lado - fm.getHeight()) / 2 + fm.getAscent());
        } finally {
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** PDF mínimo de uma página com uma linha de texto (para os documentos de exemplo abrirem de verdade). */
    static byte[] pdf(String texto) {
        String seguro = texto.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
        String conteudo = "BT /F1 14 Tf 60 780 Td (" + seguro + ") Tj ET";
        List<String> objetos = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
                "<< /Length " + conteudo.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + conteudo + "\nendstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
        StringBuilder sb = new StringBuilder("%PDF-1.4\n");
        List<Integer> posicoesObj = new ArrayList<>();
        for (int k = 0; k < objetos.size(); k++) {
            posicoesObj.add(sb.toString().getBytes(StandardCharsets.ISO_8859_1).length);
            sb.append(k + 1).append(" 0 obj\n").append(objetos.get(k)).append("\nendobj\n");
        }
        int xref = sb.toString().getBytes(StandardCharsets.ISO_8859_1).length;
        sb.append("xref\n0 ").append(objetos.size() + 1).append("\n0000000000 65535 f \n");
        posicoesObj.forEach(p -> sb.append(String.format("%010d 00000 n \n", p)));
        sb.append("trailer\n<< /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF\n");
        return sb.toString().getBytes(StandardCharsets.ISO_8859_1);
    }
}
