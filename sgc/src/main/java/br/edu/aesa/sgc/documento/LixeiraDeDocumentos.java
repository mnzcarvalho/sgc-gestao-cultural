package br.edu.aesa.sgc.documento;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** De hora em hora, apaga de vez os documentos de perfil que estão na lixeira há mais de 10 dias. */
@Component
public class LixeiraDeDocumentos {

    private static final Logger log = LoggerFactory.getLogger(LixeiraDeDocumentos.class);

    private final PerfilDocumentoService documentos;

    public LixeiraDeDocumentos(PerfilDocumentoService documentos) {
        this.documentos = documentos;
    }

    @Scheduled(initialDelayString = "${sgc.lixeira.atraso-inicial-segundos:60}000", fixedDelay = 3_600_000)
    public void limpar() {
        int apagados = documentos.limparLixeira();
        if (apagados > 0) {
            log.info("Lixeira: {} documento(s) de perfil apagado(s) de vez depois de {} dias.",
                    apagados, DocumentoPessoal.DIAS_NA_LIXEIRA);
        }
    }
}
