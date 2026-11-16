package br.edu.aesa.sgc.projeto;

/** Erro "esperado" que merece uma mensagem amigável na tela (ex.: e-mail não cadastrado). */
public class RegraDeNegocioException extends IllegalArgumentException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
