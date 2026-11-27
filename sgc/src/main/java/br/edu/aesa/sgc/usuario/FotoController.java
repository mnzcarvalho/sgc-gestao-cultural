package br.edu.aesa.sgc.usuario;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.concurrent.TimeUnit;

/** Foto de perfil: trocar e tirar em Minha conta; ver nos menus e na equipe. */
@Controller
public class FotoController {

    private final FotoService service;

    public FotoController(FotoService service) {
        this.service = service;
    }

    @PostMapping("/conta/foto")
    public String trocar(@RequestParam(required = false) MultipartFile foto, Authentication auth, RedirectAttributes flash) {
        try {
            service.trocar(auth.getName(), foto);
            flash.addFlashAttribute("msg", "Foto atualizada.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/conta";
    }

    @PostMapping("/conta/foto/remover")
    public String remover(Authentication auth, RedirectAttributes flash) {
        service.remover(auth.getName());
        flash.addFlashAttribute("msg", "Foto removida.");
        return "redirect:/conta";
    }

    /** O endereço muda a cada foto nova (?v=...), então o navegador pode guardar a imagem por um bom tempo. */
    @GetMapping("/usuarios/{id}/foto")
    @ResponseBody
    public ResponseEntity<Resource> ver(@PathVariable Long id, Authentication auth) {
        FotoService.Foto foto = service.abrir(id, auth.getName());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.tipo()))
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePrivate())
                .body(foto.arquivo());
    }
}
