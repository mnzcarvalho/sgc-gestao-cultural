package br.edu.aesa.sgc.alerta;

import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ParticipacaoRepository;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.editalpe.EditalSalvo;
import br.edu.aesa.sgc.editalpe.EditalSalvoRepository;
import br.edu.aesa.sgc.tarefa.Tarefa;
import br.edu.aesa.sgc.tarefa.TarefaRepository;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Monta os alertas da Home: documentos vencidos ou a vencer, editais com prazo chegando e projetos com prazo final próximo.
 * Só entra o que a pessoa pode ver: gestores veem os documentos de todos; colaboradores, só os próprios.
 */
@Service
@Transactional(readOnly = true)
public class AlertaService {

    public record Alerta(String tipo, String texto, String link, SituacaoPrazo situacao, LocalDate data) { }

    private static final int MAX_ALERTAS = 50;
    static final int DIAS_DE_VENCIDOS = 90;
    /** Tarefas avisam mais perto do prazo que documentos: uma semana antes. */
    static final int DIAS_DE_AVISO_TAREFA = 7;

    private final UsuarioRepository usuarios;
    private final ParticipacaoRepository participacoes;
    private final br.edu.aesa.sgc.projeto.ArquivamentoRepository arquivamentos;
    private final ProjetoRepository projetos;
    private final DocumentoRepository documentos;
    private final EditalRepository editais;
    private final Clock relogio;
    private final TarefaRepository tarefas;
    private final EditalSalvoRepository editaisSalvos;

    public AlertaService(UsuarioRepository usuarios, ParticipacaoRepository participacoes, ProjetoRepository projetos,
                         DocumentoRepository documentos, EditalRepository editais, Clock relogio,
                         TarefaRepository tarefas, EditalSalvoRepository editaisSalvos,
                         br.edu.aesa.sgc.projeto.ArquivamentoRepository arquivamentos) {
        this.arquivamentos = arquivamentos;
        this.usuarios = usuarios;
        this.participacoes = participacoes;
        this.projetos = projetos;
        this.documentos = documentos;
        this.editais = editais;
        this.relogio = relogio;
        this.tarefas = tarefas;
        this.editaisSalvos = editaisSalvos;
    }

    public List<Alerta> alertasDe(String emailLogado) {
        Long usuarioId = usuarios.findByEmail(emailLogado).orElseThrow().getId();
        LocalDate hoje = LocalDate.now(relogio);
        LocalDate limite = hoje.plusDays(SituacaoPrazo.DIAS_DE_AVISO);

        List<Participacao> minhas = participacoes.findDoUsuario(usuarioId);
        Set<Long> arquivados = arquivamentos.mapaDoUsuario(usuarioId).keySet();   // arquivei para mim: sem alertas
        Set<Long> idsProjetos = new LinkedHashSet<>();
        Set<Long> idsGestor = new HashSet<>();
        for (Participacao pa : minhas) {
            if (arquivados.contains(pa.getProjeto().getId())) {
                continue;
            }
            idsProjetos.add(pa.getProjeto().getId());
            if (pa.getPapel() == Papel.CRIADOR || pa.getPapel() == Papel.GERENTE) {
                idsGestor.add(pa.getProjeto().getId());
            }
        }
        List<Alerta> alertas = new ArrayList<>();

        // editais públicos salvos: avisa na última semana de inscrições
        java.time.LocalDateTime agora = java.time.LocalDateTime.now(relogio);
        for (EditalSalvo s : editaisSalvos.terminandoEntre(usuarioId, agora, agora.plusDays(DIAS_DE_AVISO_TAREFA))) {
            LocalDate fim = s.getEdital().getInscricoesAte().toLocalDate();
            alertas.add(new Alerta("Edital PE", "Inscrições de " + s.getEdital().getTitulo() + " " + quandoInscricao(fim, hoje),
                    "/editais-pe/" + s.getEdital().getId(), SituacaoPrazo.PROXIMO, fim));
        }

        if (idsProjetos.isEmpty()) {
            alertas.sort(Comparator.comparing(Alerta::data));
            return alertas;
        }

        // documentos vencidos há mais de 90 dias deixam de alertar (senão alertariam para sempre)
        for (Documento d : documentos.comValidadeEntre(idsProjetos, hoje.minusDays(DIAS_DE_VENCIDOS), limite)) {
            boolean veEste = d.visivelPara(usuarioId, idsGestor.contains(d.getProjeto().getId()));
            if (veEste && !documentos.foiRenovado(d)) {   // a versão antiga de um documento renovado não alerta
                alertas.add(new Alerta("Documento",
                        d.getTipo() + " de " + d.getDono().getNome() + " (" + d.getProjeto().getNome() + ") " + quando(d.getValidade(), hoje),
                        "/projetos/" + d.getProjeto().getId() + "/documentos",
                        SituacaoPrazo.de(d.getValidade(), hoje), d.getValidade()));
            }
        }

        for (Edital e : editais.comPrazoEntre(idsProjetos, hoje, limite)) {
            if (!e.getStatus().antesDaInscricao()) {
                continue; // já se inscreveu: o fim das inscrições não importa mais
            }
            alertas.add(new Alerta("Edital",
                    "Inscrições do edital " + e.getNome() + " (" + e.getProjeto().getNome() + ") " + quandoInscricao(e.getPrazoInscricao(), hoje),
                    e.getEndereco(), SituacaoPrazo.de(e.getPrazoInscricao(), hoje), e.getPrazoInscricao()));
        }

        for (Edital e : editais.comProximaDataEntre(idsProjetos, hoje.minusDays(DIAS_DE_AVISO_TAREFA), hoje.plusDays(DIAS_DE_AVISO_TAREFA))) {
            String etapa = e.getProximaEtapa() == null ? "Próxima etapa" : e.getProximaEtapa();
            alertas.add(new Alerta("Edital", etapa + " do edital " + e.getNome() + " (" + e.getProjeto().getNome() + ") "
                    + quando(e.getProximaData(), hoje).replace("vence", "é").replace("venceu", "foi"),
                    e.getEndereco(), SituacaoPrazo.de(e.getProximaData(), hoje), e.getProximaData()));
        }

        for (Projeto p : projetos.findDoUsuario(usuarioId)) {
            if (arquivados.contains(p.getId())) {
                continue;
            }
            LocalDate prazo = p.getPrazoFinal();
            if (prazo != null && !prazo.isAfter(limite) && !prazo.isBefore(hoje.minusDays(SituacaoPrazo.DIAS_DE_AVISO))) {
                alertas.add(new Alerta("Projeto", "Prazo final do projeto " + p.getNome() + " " + quando(prazo, hoje),
                        "/projetos/" + p.getId(), SituacaoPrazo.de(prazo, hoje), prazo));
            }
        }

        for (Tarefa t : tarefas.abertasComPrazoAte(idsProjetos, hoje.plusDays(DIAS_DE_AVISO_TAREFA))) {
            if (t.getPrazo().isBefore(hoje.minusDays(DIAS_DE_VENCIDOS))) {
                continue;
            }
            long dias = ChronoUnit.DAYS.between(hoje, t.getPrazo());
            String quando = dias < 0 ? "atrasada há " + (-dias) + (dias == -1 ? " dia" : " dias")
                    : dias == 0 ? "vence hoje" : "vence em " + dias + (dias == 1 ? " dia" : " dias");
            alertas.add(new Alerta("Tarefa", "Tarefa \"" + t.getTitulo() + "\" (" + t.getProjeto().getNome() + ") " + quando,
                    "/projetos/" + t.getProjeto().getId() + "/tarefas",
                    dias < 0 ? SituacaoPrazo.VENCIDO : SituacaoPrazo.PROXIMO, t.getPrazo()));
        }

        alertas.sort(Comparator.comparing(Alerta::data));
        return alertas.size() > MAX_ALERTAS ? alertas.subList(0, MAX_ALERTAS) : alertas;
    }

    static String quando(LocalDate data, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(hoje, data);
        if (dias == 0) {
            return "vence hoje";
        }
        return dias > 0 ? "vence em " + dias + (dias == 1 ? " dia" : " dias")
                : "venceu há " + (-dias) + (dias == -1 ? " dia" : " dias");
    }

    private static String quandoInscricao(LocalDate data, LocalDate hoje) {
        long dias = ChronoUnit.DAYS.between(hoje, data);
        if (dias == 0) {
            return "terminam hoje";
        }
        return "terminam em " + dias + (dias == 1 ? " dia" : " dias");
    }
}
