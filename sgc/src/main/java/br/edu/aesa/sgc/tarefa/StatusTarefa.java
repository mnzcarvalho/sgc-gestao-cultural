package br.edu.aesa.sgc.tarefa;

/** As colunas do quadro de tarefas, na ordem em que aparecem. */
public enum StatusTarefa {
    A_FAZER("A fazer"),
    FAZENDO("Fazendo"),
    FEITO("Feito");

    private final String rotulo;

    StatusTarefa(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() { return rotulo; }

    public StatusTarefa anterior() {
        return ordinal() == 0 ? null : values()[ordinal() - 1];
    }

    public StatusTarefa proximo() {
        return ordinal() == values().length - 1 ? null : values()[ordinal() + 1];
    }
}
