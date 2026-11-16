package br.edu.aesa.sgc.catalogo;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Cria as funções e categorias padrão na primeira vez que o sistema roda. */
@Component
public class CatalogoInicial implements ApplicationRunner {

    static final List<String> FUNCOES = List.of(
            "Direção geral", "Produção executiva", "Produção", "Cinegrafista", "Fotógrafo", "Músico",
            "Ator/Atriz", "Iluminador", "Roteirista", "Designer");

    static final List<String> CATEGORIAS = List.of(
            "RG", "CPF", "Currículo", "Comprovante de residência", "Certidões negativas", "Portfólio",
            "Carta de anuência");

    private final OpcaoRepository opcoes;

    public CatalogoInicial(OpcaoRepository opcoes) {
        this.opcoes = opcoes;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (opcoes.countByDonoIsNull() > 0) {
            return;
        }
        FUNCOES.forEach(nome -> opcoes.save(new Opcao(nome, TipoOpcao.FUNCAO, null)));
        CATEGORIAS.forEach(nome -> opcoes.save(new Opcao(nome, TipoOpcao.CATEGORIA_DOC, null)));
    }
}
