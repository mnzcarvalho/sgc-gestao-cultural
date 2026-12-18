package br.edu.aesa.sgc.usuario;

/** Envia um e-mail de texto simples. Fica atrás de uma interface para os testes trocarem por um falso. */
public interface Correio {

    void enviar(String para, String assunto, String texto);
}
