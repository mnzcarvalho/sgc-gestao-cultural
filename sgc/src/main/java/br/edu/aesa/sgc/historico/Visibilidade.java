package br.edu.aesa.sgc.historico;

/** Quem enxerga um evento do histórico. */
public enum Visibilidade {
    /** Toda a equipe com acesso ao projeto. */
    TODOS,
    /** Criador e gerentes (e o autor). Ex.: documentos de pessoas da equipe. */
    GESTORES,
    /** Só quem fez a ação. Ex.: tudo sobre a agenda particular. */
    AUTOR
}
