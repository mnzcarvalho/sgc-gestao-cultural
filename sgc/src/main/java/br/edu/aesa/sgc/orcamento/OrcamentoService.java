package br.edu.aesa.sgc.orcamento;

import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;

/**
 * Planilha orçamentária do projeto. Toda a equipe com login vê; só o criador mexe.
 * Os valores são digitados no jeito brasileiro ("1.234,56") e guardados como número exato (BigDecimal).
 */
@Service
@Transactional
public class OrcamentoService {

    public record Grupo(EtapaOrcamento etapa, List<ItemOrcamento> itens, BigDecimal subtotal, int percentual) { }

    public record Painel(Projeto projeto, List<Grupo> grupos, BigDecimal total, BigDecimal limite,
                         BigDecimal diferenca, int usoDoLimite, boolean podeEditar, int quantidadeItens) {

        public boolean passouDoLimite() {
            return limite != null && total.compareTo(limite) > 0;
        }
    }

    public record Form(EtapaOrcamento etapa, String descricao, String justificativa, String unidade,
                       String quantidade, String valorUnitario, String referenciaPreco) { }

    static final BigDecimal MAXIMO = new BigDecimal("999999999999.99");

    private final ItemOrcamentoRepository itens;
    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;

    public OrcamentoService(ItemOrcamentoRepository itens, ProjetoService projetos, UsuarioRepository usuarios,
                            HistoricoService historico) {
        this.itens = itens;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.historico = historico;
    }

    @Transactional(readOnly = true)
    public Painel painel(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        boolean gestor = projetos.podeEditar(projeto, emailLogado);   // só o criador altera
        List<ItemOrcamento> todos = itens.findByProjetoIdOrderByEtapaAscPosicaoAscIdAsc(projetoId);
        BigDecimal total = todos.stream().map(ItemOrcamento::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Grupo> grupos = new ArrayList<>();
        for (EtapaOrcamento etapa : EtapaOrcamento.values()) {
            List<ItemOrcamento> daEtapa = todos.stream().filter(i -> i.getEtapa() == etapa)
                    .sorted(Comparator.comparingInt(ItemOrcamento::getPosicao).thenComparing(ItemOrcamento::getId))
                    .toList();
            BigDecimal subtotal = daEtapa.stream().map(ItemOrcamento::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            grupos.add(new Grupo(etapa, daEtapa, subtotal, percentual(subtotal, total)));
        }
        BigDecimal limite = projeto.getLimiteOrcamento();
        BigDecimal diferenca = limite == null ? null : limite.subtract(total);
        return new Painel(projeto, grupos, total, limite, diferenca, limite == null ? 0 : percentual(total, limite),
                gestor, todos.size());
    }

    public ItemOrcamento adicionar(Long projetoId, Form form, String emailLogado) {
        Projeto projeto = gestorDe(projetoId, emailLogado);
        Dados d = validar(form);
        int fim = (int) itens.countByProjetoIdAndEtapa(projetoId, d.etapa());
        ItemOrcamento item = itens.save(new ItemOrcamento(projeto, d.etapa(), d.descricao(), d.justificativa(), d.unidade(),
                d.quantidade(), d.valorUnitario(), d.referencia(), fim));
        historico.registrar(projeto, emailLogado, "incluiu \"" + d.descricao() + "\" no orçamento (" + reais(item.getTotal()) + ")",
                Visibilidade.TODOS);
        return item;
    }

    @Transactional(readOnly = true)
    public ItemOrcamento paraEdicao(Long itemId, String emailLogado) {
        return itemDeGestor(itemId, emailLogado);
    }

    public ItemOrcamento editar(Long itemId, Form form, String emailLogado) {
        ItemOrcamento item = itemDeGestor(itemId, emailLogado);
        Dados d = validar(form);
        if (d.etapa() != item.getEtapa()) {
            item.posicionar((int) itens.countByProjetoIdAndEtapa(item.getProjeto().getId(), d.etapa()));
        }
        item.alterar(d.etapa(), d.descricao(), d.justificativa(), d.unidade(), d.quantidade(), d.valorUnitario(), d.referencia());
        historico.registrar(item.getProjeto(), emailLogado, "alterou \"" + d.descricao() + "\" no orçamento", Visibilidade.TODOS);
        return item;
    }

    public Long excluir(Long itemId, String emailLogado) {
        ItemOrcamento item = itemDeGestor(itemId, emailLogado);
        Long projetoId = item.getProjeto().getId();
        historico.registrar(item.getProjeto(), emailLogado, "tirou \"" + item.getDescricao() + "\" do orçamento", Visibilidade.TODOS);
        itens.delete(item);
        return projetoId;
    }

    /** Teto do orçamento (normalmente o valor máximo do edital). Vazio tira o teto. */
    public void definirLimite(Long projetoId, String valor, String emailLogado) {
        Projeto projeto = gestorDe(projetoId, emailLogado);
        BigDecimal limite = valor == null || valor.isBlank() ? null : dinheiro(valor, "teto");
        projeto.definirLimiteOrcamento(limite);
    }

    /** Planilha em CSV para abrir no Excel/LibreOffice em português (separador ";" e vírgula decimal). */
    @Transactional(readOnly = true)
    public String csv(Long projetoId, String emailLogado) {
        Painel p = painel(projetoId, emailLogado);
        StringBuilder sb = new StringBuilder("﻿"); // BOM: o Excel reconhece os acentos
        sb.append("Etapa;Descrição;Justificativa;Unidade;Quantidade;Valor unitário;Valor total;Referência de preço\r\n");
        for (Grupo g : p.grupos()) {
            for (ItemOrcamento i : g.itens()) {
                sb.append(celula(g.etapa().getRotulo())).append(';')
                        .append(celula(i.getDescricao())).append(';')
                        .append(celula(i.getJustificativa())).append(';')
                        .append(celula(i.getUnidade())).append(';')
                        .append(numero(i.getQuantidade())).append(';')
                        .append(numero(i.getValorUnitario())).append(';')
                        .append(numero(i.getTotal())).append(';')
                        .append(celula(i.getReferenciaPreco())).append("\r\n");
            }
            if (!g.itens().isEmpty()) {
                sb.append(celula("Subtotal " + g.etapa().getRotulo())).append(";;;;;;").append(numero(g.subtotal())).append(";\r\n");
            }
        }
        sb.append("Total geral;;;;;;").append(numero(p.total())).append(";\r\n");
        return sb.toString();
    }

    /** Usado ao duplicar um projeto: copia as linhas do orçamento e o teto. */
    public void copiar(Projeto origem, Projeto destino) {
        for (ItemOrcamento i : itens.findByProjetoIdOrderByEtapaAscPosicaoAscIdAsc(origem.getId())) {
            itens.save(new ItemOrcamento(destino, i.getEtapa(), i.getDescricao(), i.getJustificativa(), i.getUnidade(),
                    i.getQuantidade(), i.getValorUnitario(), i.getReferenciaPreco(), i.getPosicao()));
        }
        destino.definirLimiteOrcamento(origem.getLimiteOrcamento());
    }

    // ---------- validação ----------

    private record Dados(EtapaOrcamento etapa, String descricao, String justificativa, String unidade,
                         BigDecimal quantidade, BigDecimal valorUnitario, String referencia) { }

    private Dados validar(Form f) {
        if (f.etapa() == null) {
            throw new RegraDeNegocioException("Escolha a etapa do item.");
        }
        String descricao = texto(f.descricao(), 160, "A descrição");
        if (descricao == null) {
            throw new RegraDeNegocioException("Descreva o item (ex.: cachê de músico, aluguel de som).");
        }
        String unidade = texto(f.unidade(), 30, "A unidade");
        BigDecimal quantidade = dinheiro(f.quantidade() == null || f.quantidade().isBlank() ? "1" : f.quantidade(), "quantidade");
        BigDecimal valor = dinheiro(f.valorUnitario(), "valor unitário");
        if (quantidade.signum() <= 0) {
            throw new RegraDeNegocioException("A quantidade precisa ser maior que zero.");
        }
        if (quantidade.multiply(valor).compareTo(MAXIMO) > 0) {
            throw new RegraDeNegocioException("O valor total do item está grande demais.");
        }
        return new Dados(f.etapa(), descricao, texto(f.justificativa(), 500, "A justificativa"),
                unidade == null ? "unidade" : unidade, quantidade, valor, texto(f.referenciaPreco(), 160, "A referência"));
    }

    /**
     * Lê valores escritos como "1.234,56", "1234,56", "1234.56", "R$ 1.234" ou "2". Com vírgula, ela é a parte
     * decimal e os pontos são milhar; sem vírgula, um único ponto seguido de 1 ou 2 dígitos é decimal.
     */
    static BigDecimal dinheiro(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new RegraDeNegocioException("Informe o " + campo + ".");
        }
        String t = texto.replace("R$", "").replace(" ", "").replace(" ", "").trim();
        if (t.contains(",")) {
            t = t.replace(".", "").replace(",", ".");
        } else if (t.chars().filter(c -> c == '.').count() > 1 || !t.matches(".*\\.\\d{1,2}$")) {
            t = t.replace(".", "");
        }
        try {
            BigDecimal v = new BigDecimal(t).setScale(2, RoundingMode.HALF_UP);
            if (v.signum() < 0) {
                throw new RegraDeNegocioException("O " + campo + " não pode ser negativo.");
            }
            if (v.compareTo(MAXIMO) > 0) {
                throw new RegraDeNegocioException("O " + campo + " está grande demais.");
            }
            return v;
        } catch (NumberFormatException e) {
            throw new RegraDeNegocioException("Não entendi o " + campo + " \"" + texto.trim() + "\". Use, por exemplo, 1.500,00.");
        }
    }

    private static String texto(String s, int max, String nome) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.strip();
        if (t.length() > max) {
            throw new RegraDeNegocioException(nome + " pode ter até " + max + " caracteres.");
        }
        return t;
    }

    private static int percentual(BigDecimal parte, BigDecimal todo) {
        if (todo == null || todo.signum() == 0) {
            return 0;
        }
        return parte.multiply(BigDecimal.valueOf(100)).divide(todo, 0, RoundingMode.HALF_UP).intValue();
    }

    static String reais(BigDecimal v) {
        return "R$ " + numero(v);
    }

    private static String numero(BigDecimal v) {
        DecimalFormat f = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));
        return f.format(v);
    }

    /** Célula de CSV: aspas em volta quando precisa; nunca começa com "=", "+", "-" ou "@" (evita fórmula no Excel). */
    private static String celula(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace("\r", " ").replace("\n", " ");
        if (!t.isEmpty() && "=+-@".indexOf(t.charAt(0)) >= 0) {
            t = "'" + t;
        }
        if (t.contains(";") || t.contains("\"")) {
            t = "\"" + t.replace("\"", "\"\"") + "\"";
        }
        return t;
    }

    // ---------- permissões ----------

    private Projeto gestorDe(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        if (!projetos.podeEditar(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o proprietário do projeto mexe no orçamento.");
        }
        return projeto;
    }

    private ItemOrcamento itemDeGestor(Long itemId, String emailLogado) {
        ItemOrcamento item = itens.findById(itemId).orElseThrow(ProjetoNaoEncontradoException::new);
        gestorDe(item.getProjeto().getId(), emailLogado);
        return item;
    }
}
