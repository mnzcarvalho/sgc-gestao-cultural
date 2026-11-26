package br.edu.aesa.sgc.edital;

import java.util.List;

/**
 * Listas prontas de documentos de habilitação por tipo de proponente, como pedem os editais da PNAB, da Lei
 * Paulo Gustavo e do Funcultura. Os nomes são os mesmos das categorias padrão de documento, para que a
 * conferência automática ache os arquivos enviados. Cada edital pode pedir algo a mais: a lista é um começo.
 */
public final class KitsHabilitacao {

    public record Kit(String codigo, String nome, String explicacao, List<String> documentos) { }

    public static final List<Kit> KITS = List.of(
            new Kit("PF", "Pessoa física", "Artista ou produtor inscrito com CPF.",
                    List.of("RG", "CPF", "Comprovante de residência", "Certidões negativas", "Currículo", "Portfólio")),
            new Kit("MEI", "MEI", "Microempreendedor individual.",
                    List.of("Certificado MEI (CCMEI)", "CNPJ (cartão)", "RG", "CPF", "Comprovante de residência",
                            "Certidões negativas", "Certidão negativa de débitos trabalhistas (CNDT)",
                            "Certidão de regularidade do FGTS", "Portfólio")),
            new Kit("PJ", "Pessoa jurídica", "Empresa, associação ou cooperativa.",
                    List.of("Contrato social ou estatuto", "Ata de eleição da diretoria", "CNPJ (cartão)", "RG", "CPF",
                            "Certidões negativas", "Certidão negativa de débitos trabalhistas (CNDT)",
                            "Certidão de regularidade do FGTS", "Portfólio")),
            new Kit("COLETIVO", "Coletivo sem CNPJ", "Grupo representado por uma pessoa física.",
                    List.of("Declaração de representação do coletivo", "RG", "CPF", "Comprovante de residência",
                            "Certidões negativas", "Portfólio")));

    private KitsHabilitacao() { }
}
