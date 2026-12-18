package br.edu.aesa.sgc.historico;

import java.util.Locale;

/** Do que trata um registro do histórico. Serve para filtrar o histórico de um projeto. */
public enum Assunto {
    DOCUMENTO("Documentos"),
    EQUIPE("Equipe"),
    TAREFA("Tarefas"),
    ORCAMENTO("Orçamento"),
    EDITAL("Editais"),
    PROJETO("Projeto");

    private final String rotulo;

    Assunto(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() { return rotulo; }

    /**
     * Descobre o assunto pelo texto da ação (ex.: "enviou o documento \"RG\" de Ana" → DOCUMENTO).
     * O que está entre aspas (nomes de projetos, tarefas, editais) é ignorado, para não confundir.
     * Também classifica os registros antigos, gravados antes de existir o assunto.
     */
    public static Assunto deduzir(String acao) {
        if (acao == null) {
            return PROJETO;
        }
        String t = acao.replaceAll("\"[^\"]*\"", "").toLowerCase(Locale.ROOT);
        if (t.contains("documento")) return DOCUMENTO;
        if (t.contains("tarefa")) return TAREFA;
        if (t.contains("orçamento")) return ORCAMENTO;
        if (t.contains("edital")) return EDITAL;
        if (t.contains("projeto")) return PROJETO;
        if (t.contains("equipe") || t.contains("papel") || t.contains("funções") || t.contains(" como ")) return EQUIPE;
        return PROJETO;
    }
}
