package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@Controller
public class DocumentoController {

    private final DocumentoService service;

    public DocumentoController(DocumentoService service) {
        this.service = service;
    }

    @GetMapping("/projetos/{id}/documentos")
    public String lista(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("painel", service.painel(id, auth.getName()));
        return "documentos";
    }

    @PostMapping("/projetos/{id}/documentos")
    public String enviar(@PathVariable Long id,
                         @RequestParam(required = false) Long donoId,
                         @RequestParam String tipo,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         @RequestParam MultipartFile arquivo,
                         Authentication auth, RedirectAttributes flash) {
        try {
            service.enviar(id, donoId, tipo, validade, arquivo, auth.getName());
            flash.addFlashAttribute("msg", "Documento enviado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/documentos";
    }

    @GetMapping("/documentos/{docId}/arquivo")
    public ResponseEntity<Resource> baixar(@PathVariable Long docId, Authentication auth) {
        Documento doc = service.buscar(docId, auth.getName());
        Resource arquivo = service.arquivo(doc);
        MediaType tipo = doc.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(doc.getContentType());
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(doc.getNomeOriginal(), StandardCharsets.UTF_8).build().toString())
                .body(arquivo);
    }

    @GetMapping("/documentos/{docId}/editar")
    public String editar(@PathVariable Long docId, Authentication auth, Model model) {
        model.addAttribute("documento", service.buscar(docId, auth.getName()));
        return "documento-form";
    }

    @PostMapping("/documentos/{docId}")
    public String salvar(@PathVariable Long docId, @RequestParam String tipo,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.buscar(docId, auth.getName()).getProjeto().getId();
        try {
            service.editar(docId, tipo, validade, auth.getName());
            flash.addFlashAttribute("msg", "Documento atualizado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/documentos/" + docId + "/editar";
        }
        return "redirect:/projetos/" + projetoId + "/documentos";
    }

    @PostMapping("/documentos/{docId}/excluir")
    public String excluir(@PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.buscar(docId, auth.getName()).getProjeto().getId();
        service.excluir(docId, auth.getName());
        flash.addFlashAttribute("msg", "Documento excluído.");
        return "redirect:/projetos/" + projetoId + "/documentos";
    }

    /** Arquivo maior que o limite configurado. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String arquivoGrande(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("erro", "O arquivo é grande demais. O limite é 10 MB.");
        return "redirect:" + request.getRequestURI();
    }
}
