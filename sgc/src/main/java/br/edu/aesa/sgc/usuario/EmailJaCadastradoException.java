package br.edu.aesa.sgc.usuario;

public class EmailJaCadastradoException extends RuntimeException {

    /** A conta existente ainda não confirmou o e-mail: a tela oferece reenviar o link. */
    private final boolean aguardandoConfirmacao;

    public EmailJaCadastradoException() {
        this(false);
    }

    public EmailJaCadastradoException(boolean aguardandoConfirmacao) {
        super(aguardandoConfirmacao
                ? "Esse e-mail já foi cadastrado, mas ainda não foi confirmado."
                : "Já existe uma conta com esse e-mail.");
        this.aguardandoConfirmacao = aguardandoConfirmacao;
    }

    public boolean isAguardandoConfirmacao() { return aguardandoConfirmacao; }
}
