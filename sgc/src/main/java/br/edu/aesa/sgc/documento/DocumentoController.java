package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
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
                         @RequestParam(required = false) Long categoriaId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         @RequestParam MultipartFile arquivo,
                         @RequestParam(required = false) Long contato,
                         @RequestParam(required = false) Long colega,
                         Authentication auth, RedirectAttributes flash) {
        try {
            service.enviar(id, donoId, categoriaId, validade, arquivo, auth.getName());
            flash.addFlashAttribute("msg", "Documento enviado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(contato, colega, id, "redirect:/projetos/" + id + "/documentos");
    }

    @GetMapping("/documentos/{docId}/arquivo")
    public ResponseEntity<Resource> baixar(@PathVariable Long docId, Authentication auth) {
        Documento doc = service.buscar(docId, auth.getName());
        Resource arquivo = service.arquivo(doc);
        return ResponseEntity.ok()
                .contentType(tipoSeguro(doc.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(doc.getNomeOriginal(), StandardCharsets.UTF_8).build().toString())
                .body(arquivo);
    }

    /** Um tipo gravado errado (dado antigo ou editado à mão) nunca derruba o download. */
    private static MediaType tipoSeguro(String contentType) {
        if (contentType == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType);
        } catch (org.springframework.http.InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    @GetMapping("/documentos/{docId}/editar")
    public String editar(@PathVariable Long docId, Authentication auth, Model model) {
        Documento doc = service.buscar(docId, auth.getName());
        model.addAttribute("documento", doc);
        model.addAttribute("categorias", service.categoriasPara(doc, auth.getName()));
        return "documento-form";
    }

    @PostMapping("/documentos/{docId}")
    public String salvar(@PathVariable Long docId, @RequestParam(required = false) Long categoriaId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         @RequestParam(required = false) MultipartFile arquivo,
                         @RequestParam(required = false) Long contato,
                         @RequestParam(required = false) Long colega,
                         Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.buscar(docId, auth.getName()).getProjeto().getId();
        try {
            if (arquivo != null && !arquivo.isEmpty()) {
                service.novaVersao(docId, categoriaId, validade, arquivo, auth.getName());
                flash.addFlashAttribute("msg", "Novo arquivo enviado. O anterior ficou guardado como versão anterior.");
            } else {
                service.editar(docId, categoriaId, validade, auth.getName());
                flash.addFlashAttribute("msg", "Documento atualizado.");
            }
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return voltar(contato, colega, projetoId, "redirect:/documentos/" + docId + "/editar");
        }
        return voltar(contato, colega, projetoId, "redirect:/projetos/" + projetoId + "/documentos");
    }

    @PostMapping("/documentos/{docId}/excluir")
    public String excluir(@PathVariable Long docId, @RequestParam(required = false) Long contato,
                          @RequestParam(required = false) Long colega,
                          Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.buscar(docId, auth.getName()).getProjeto().getId();
        service.excluir(docId, auth.getName());
        flash.addFlashAttribute("msg", "Documento excluído.");
        return voltar(contato, colega, projetoId, "redirect:/projetos/" + projetoId + "/documentos");
    }

    /**
     * Quem mexeu no documento pela página de uma pessoa volta para ela: o perfil (pessoa cadastrada por quem
     * está logado) ou a página da pessoa com login dentro do projeto. Só números entram na rota.
     */
    private static String voltar(Long contato, Long colega, Long projetoId, String padrao) {
        if (contato != null) {
            return "redirect:/pessoas/perfil/" + contato + "#projetos";
        }
        if (colega != null) {
            return "redirect:/projetos/" + projetoId + "/pessoas/" + colega + "#documentos";
        }
        return padrao;
    }
}
