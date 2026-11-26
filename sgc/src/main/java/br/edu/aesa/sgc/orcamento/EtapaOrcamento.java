package br.edu.aesa.sgc.orcamento;

/**
 * Grupos da planilha orçamentária, na ordem usada pelos modelos de edital da PNAB e da Lei Paulo Gustavo
 * (pré-produção, produção, divulgação, pós-produção, custos administrativos e tributos).
 */
public enum EtapaOrcamento {
    PRE_PRODUCAO("Pré-produção"),
    PRODUCAO("Produção"),
    DIVULGACAO("Divulgação"),
    POS_PRODUCAO("Pós-produção"),
    ADMINISTRATIVO("Custos administrativos"),
    TRIBUTOS("Tributos e taxas");

    private final String rotulo;

    EtapaOrcamento(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() { return rotulo; }
}
