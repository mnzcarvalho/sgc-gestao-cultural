package br.edu.aesa.sgc.catalogo;

/** Os dois catálogos que a pessoa pode personalizar. */
public enum TipoOpcao {
    FUNCAO("Funções", "função"),
    CATEGORIA_DOC("Categorias de documentos", "categoria");

    private final String titulo;
    private final String singular;

    TipoOpcao(String titulo, String singular) {
        this.titulo = titulo;
        this.singular = singular;
    }

    public String getTitulo() { return titulo; }
    public String getSingular() { return singular; }
}
