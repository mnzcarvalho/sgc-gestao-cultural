package br.edu.aesa.sgc.catalogo;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Cria as funções e categorias padrão. Na primeira vez cria todas; nas próximas, só as que entraram numa
 * versão nova do sistema (pelo nome), sem mexer nas que já existem.
 */
@Component
public class CatalogoInicial implements ApplicationRunner {

    static final List<String> FUNCOES = List.of(
            "Direção geral", "Produção executiva", "Produção", "Cinegrafista", "Fotógrafo", "Músico",
            "Ator/Atriz", "Iluminador", "Roteirista", "Designer");

    static final List<String> CATEGORIAS = List.of(
            "RG", "CPF", "Currículo", "Comprovante de residência", "Certidões negativas", "Portfólio",
            "Carta de anuência",
            // usadas pelos kits de habilitação dos editais (MEI, pessoa jurídica e coletivo)
            "CNPJ (cartão)", "Certificado MEI (CCMEI)", "Contrato social ou estatuto", "Ata de eleição da diretoria",
            "Declaração de representação do coletivo", "Certidão negativa de débitos trabalhistas (CNDT)",
            "Certidão de regularidade do FGTS");

    private final OpcaoRepository opcoes;

    public CatalogoInicial(OpcaoRepository opcoes) {
        this.opcoes = opcoes;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        criarQueFaltam(TipoOpcao.FUNCAO, FUNCOES);
        criarQueFaltam(TipoOpcao.CATEGORIA_DOC, CATEGORIAS);
    }

    private void criarQueFaltam(TipoOpcao tipo, List<String> nomes) {
        java.util.Set<String> existentes = new java.util.HashSet<>();
        for (Opcao o : opcoes.visiveis(tipo, java.util.Set.of(-1L))) {
            if (o.getDono() == null) {
                existentes.add(o.getNome());
            }
        }
        nomes.stream().filter(n -> !existentes.contains(n)).forEach(n -> opcoes.save(new Opcao(n, tipo, null)));
    }
}
