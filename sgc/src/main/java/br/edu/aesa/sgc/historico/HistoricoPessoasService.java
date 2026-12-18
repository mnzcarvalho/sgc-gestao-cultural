package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Histórico de Pessoas: o que aconteceu com os perfis e seus documentos. Só o dono do perfil vê. */
@Service
@Transactional
public class HistoricoPessoasService {

    /** Uma pessoa no filtro: id do perfil, nome e quantos registros tem. */
    public record Pessoa(Long contatoId, String nome, long registros) { }

    /** Um dia do histórico de Pessoas. */
    public record Dia(LocalDate data, List<RegistroPessoa> registros) { }

    /** O histórico de Pessoas já filtrado e cortado. */
    public record DePessoas(Long filtro, List<Pessoa> pessoas, List<Dia> dias, long total, long filtrados,
                            int mostrando, boolean temMais) { }

    private final RegistroPessoaRepository registros;
    private final UsuarioRepository usuarios;
    private final Clock relogio;

    public HistoricoPessoasService(RegistroPessoaRepository registros, UsuarioRepository usuarios, Clock relogio) {
        this.registros = registros;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    /** Registra algo feito pela pessoa logada no perfil. Participa da transação de quem chamou. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Contato contato, RegistroPessoa.Tipo tipo, String acao) {
        registros.save(new RegistroPessoa(contato.getDono(), contato.getId(), contato.getNome(), tipo, acao,
                false, LocalDateTime.now(relogio)));
    }

    /** Registra algo que o sistema fez sozinho (ex.: a lixeira apagou depois de 10 dias). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarAutomatico(Contato contato, RegistroPessoa.Tipo tipo, String texto) {
        registros.save(new RegistroPessoa(contato.getDono(), contato.getId(), contato.getNome(), tipo, texto,
                true, LocalDateTime.now(relogio)));
    }

    /** Meu histórico de Pessoas, do mais novo para o mais velho, agrupado por dia; filtra por perfil se pedido. */
    @Transactional(readOnly = true)
    public DePessoas listar(String emailLogado, Long contatoId, int quantos) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        List<RegistroPessoa> todos = registros.findByDonoIdOrderByQuandoDescIdDesc(eu.getId(),
                PageRequest.of(0, HistoricoService.TETO_PROJETO));

        Map<Long, Pessoa> porPessoa = new LinkedHashMap<>();
        for (RegistroPessoa r : todos) {   // o nome mais recente de cada perfil
            porPessoa.merge(r.getContatoId(), new Pessoa(r.getContatoId(), r.getContatoNome(), 1),
                    (a, b) -> new Pessoa(a.contatoId(), a.nome(), a.registros() + 1));
        }
        List<Pessoa> pessoas = new ArrayList<>(porPessoa.values());
        pessoas.sort(Comparator.comparing(Pessoa::nome, String.CASE_INSENSITIVE_ORDER));

        Long filtro = contatoId != null && porPessoa.containsKey(contatoId) ? contatoId : null;
        List<RegistroPessoa> filtrados = filtro == null ? todos
                : todos.stream().filter(r -> r.getContatoId().equals(filtro)).toList();
        int limite = Math.max(HistoricoService.POR_PAGINA, Math.min(quantos, HistoricoService.TETO_PROJETO));
        List<RegistroPessoa> pagina = filtrados.subList(0, Math.min(limite, filtrados.size()));

        Map<LocalDate, List<RegistroPessoa>> porDia = new LinkedHashMap<>();
        pagina.forEach(r -> porDia.computeIfAbsent(r.getQuando().toLocalDate(), d -> new ArrayList<>()).add(r));
        List<Dia> dias = porDia.entrySet().stream().map(d -> new Dia(d.getKey(), d.getValue())).toList();
        return new DePessoas(filtro, pessoas, dias, todos.size(), filtrados.size(), pagina.size(),
                filtrados.size() > pagina.size());
    }
}
