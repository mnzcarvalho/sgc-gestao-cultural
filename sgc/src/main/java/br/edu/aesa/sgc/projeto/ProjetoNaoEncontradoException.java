package br.edu.aesa.sgc.projeto;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Também é usada quando o projeto existe mas a pessoa não participa: ela não deve nem saber que existe. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ProjetoNaoEncontradoException extends RuntimeException {

    public ProjetoNaoEncontradoException() {
        super("Projeto não encontrado.");
    }
}
