package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.PessoaService;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Perfil de uma pessoa cadastrada por quem está logado (sem login próprio):
 * documentos gerais e a escolha de quais entram em cada projeto.
 */
@Controller
public class PerfilController {

    /** Tipos que o navegador mostra com segurança na própria aba; o resto é baixado. */
    private static final Set<String> VISUALIZAVEIS = Set.of("application/pdf", "image/png", "image/jpeg", "text/plain");

    private final PessoaService pessoas;
    private final PerfilDocumentoService documentos;

    public PerfilController(PessoaService pessoas, PerfilDocumentoService documentos) {
        this.pessoas = pessoas;
        this.documentos = documentos;
    }

    @GetMapping("/pessoas/perfil/{id}")
    public String perfil(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("ficha", pessoas.fichaDaAgenda(id, auth.getName()));
        var noProjetos = documentos.noProjetos(id, auth.getName());
        model.addAttribute("gerais", documentos.gerais(id, auth.getName()));
        model.addAttribute("noProjetos", noProjetos);
        // para cada documento geral, os projetos em que ele está incluído
        Map<Long, List<br.edu.aesa.sgc.projeto.Projeto>> uso = new HashMap<>();
        noProjetos.forEach(n -> n.incluidos().forEach(docId ->
                uso.computeIfAbsent(docId, k -> new ArrayList<>()).add(n.projeto())));
        model.addAttribute("uso", uso);
        model.addAttribute("naLixeira", documentos.lixeira(id, auth.getName()).size());
        model.addAttribute("categorias", documentos.categorias(auth.getName()));
        return "perfil";
    }

    @PostMapping("/pessoas/perfil/{id}/documentos")
    public String enviar(@PathVariable Long id, @RequestParam(required = false) Long categoriaId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         @RequestParam MultipartFile arquivo, Authentication auth, RedirectAttributes flash) {
        try {
            documentos.enviar(id, categoriaId, validade, arquivo, auth.getName());
            flash.addFlashAttribute("msg", "Documento adicionado ao perfil.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas/perfil/" + id + "#documentos";
    }

    @PostMapping("/pessoas/perfil/{id}/documentos/{docId}")
    public String editar(@PathVariable Long id, @PathVariable Long docId, @RequestParam(required = false) Long categoriaId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validade,
                         @RequestParam(required = false) MultipartFile arquivo,
                         Authentication auth, RedirectAttributes flash) {
        try {
            if (arquivo != null && !arquivo.isEmpty()) {
                documentos.substituir(docId, categoriaId, validade, arquivo, auth.getName());
                flash.addFlashAttribute("msg", "Arquivo substituído. O anterior foi para a lixeira por 10 dias.");
            } else {
                documentos.editar(docId, categoriaId, validade, auth.getName());
                flash.addFlashAttribute("msg", "Documento atualizado (e nos projetos em que está incluído).");
            }
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas/perfil/" + id + "#documentos";
    }

    /** Manda para a lixeira; a página mostra "Desfazer" por alguns segundos. */
    @PostMapping("/pessoas/perfil/{id}/documentos/{docId}/excluir")
    public String excluir(@PathVariable Long id, @PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        documentos.excluir(docId, auth.getName());
        flash.addFlashAttribute("desfazer", docId);
        return "redirect:/pessoas/perfil/" + id + "#documentos";
    }

    @PostMapping("/pessoas/perfil/{id}/documentos/{docId}/restaurar")
    public String restaurar(@PathVariable Long id, @PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        int projetos = documentos.restaurar(docId, auth.getName());
        flash.addFlashAttribute("msg", projetos == 0 ? "Documento restaurado."
                : "Documento restaurado e incluído de novo em " + (projetos == 1 ? "1 projeto." : projetos + " projetos."));
        return "redirect:/pessoas/perfil/" + id + "#documentos";
    }

    /** Abre o documento geral: PDF e imagens na própria aba; outros tipos são baixados. */
    @GetMapping("/pessoas/perfil/documentos/{docId}/arquivo")
    public ResponseEntity<Resource> ver(@PathVariable Long docId, Authentication auth) {
        DocumentoPessoal doc = documentos.buscar(docId, auth.getName());
        boolean naAba = doc.getContentType() != null && VISUALIZAVEIS.contains(doc.getContentType());
        ContentDisposition disposicao = (naAba ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(doc.getNomeOriginal(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(naAba ? MediaType.parseMediaType(doc.getContentType()) : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .body(documentos.arquivo(doc));
    }

    /** Salva as caixas marcadas de um projeto: quais documentos gerais entram nele. */
    @PostMapping("/pessoas/perfil/{id}/projetos/{projetoId}")
    public String incluir(@PathVariable Long id, @PathVariable Long projetoId,
                          @RequestParam(name = "documentos", required = false) List<Long> marcados,
                          Authentication auth, RedirectAttributes flash) {
        try {
            documentos.definirInclusoes(id, projetoId, marcados, auth.getName());
            flash.addFlashAttribute("msg", "Documentos do projeto salvos.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas/perfil/" + id + "#projeto-" + projetoId;
    }

    /** Documento enviado direto no projeto passa para a lista geral do perfil. */
    @PostMapping("/pessoas/perfil/{id}/tornar-geral/{docId}")
    public String tornarGeral(@PathVariable Long id, @PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        documentos.tornarGeral(docId, id, auth.getName());
        flash.addFlashAttribute("msg", "Documento levado para a lista geral do perfil.");
        return "redirect:/pessoas/perfil/" + id + "#documentos";
    }
}
