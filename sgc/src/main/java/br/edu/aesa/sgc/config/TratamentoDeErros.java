package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/** Transforma erros esperados em mensagens amigáveis, em vez de páginas de erro técnicas. */
@ControllerAdvice
public class TratamentoDeErros {

    private static final Logger log = LoggerFactory.getLogger(TratamentoDeErros.class);

    /** Arquivo maior que o limite configurado: volta para a página de onde veio, com um aviso. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String arquivoGrande(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("erro", "O arquivo é grande demais. O limite é 10 MB.");
        return "redirect:" + paginaDeOrigem(request);
    }

    /** Uma regra de negócio que nenhum controller tratou: avisa na página de origem em vez de dar erro 500. */
    @ExceptionHandler(RegraDeNegocioException.class)
    public String regraDeNegocio(RegraDeNegocioException e, HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("erro", e.getMessage());
        return "redirect:" + paginaDeOrigem(request);
    }

    /** Parâmetro faltando ou com formato inválido (data torta, papel inexistente...). */
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ModelAndView pedidoInvalido(Exception e) {
        log.debug("Pedido inválido: {}", e.getMessage());
        ModelAndView mv = new ModelAndView("error");
        mv.setStatus(HttpStatus.BAD_REQUEST);
        mv.addObject("status", 400);
        return mv;
    }

    /** Só aceita voltar para páginas do próprio sistema (nunca para um endereço externo). */
    static String paginaDeOrigem(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                if (uri.getHost() != null && uri.getHost().equalsIgnoreCase(request.getServerName()) && uri.getPath() != null
                        && uri.getPath().startsWith("/") && !uri.getPath().startsWith("//")) {
                    return uri.getPath();
                }
            } catch (IllegalArgumentException ignorado) {
                // referer malformado: cai no padrão
            }
        }
        return "/";
    }
}
