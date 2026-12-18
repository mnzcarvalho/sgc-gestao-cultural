package br.edu.aesa.sgc.projeto;

/**
 * Papéis possíveis de uma pessoa dentro de um projeto.
 * O nome da constante é o que fica gravado no banco; o rótulo é o que aparece na tela.
 */
public enum Papel {
    CRIADOR("Proprietário"),
    GERENTE("Gestor"),
    COLABORADOR("Membro da equipe");

    private final String rotulo;

    Papel(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Como o papel aparece para quem usa o sistema: "Proprietário", "Gestor", "Membro da equipe". */
    public String getRotulo() {
        return rotulo;
    }

    /** Rótulo a partir do nome gravado ("GERENTE" → "Gestor"); um texto que não é papel volta como veio. */
    public static String rotuloDe(String nome) {
        for (Papel p : values()) {
            if (p.name().equals(nome)) return p.rotulo;
        }
        return nome;
    }
}
