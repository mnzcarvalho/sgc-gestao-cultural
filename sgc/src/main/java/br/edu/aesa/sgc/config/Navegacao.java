package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.lang.reflect.Method;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Navegação comum a todas as páginas:
 * <ul>
 *   <li>descobre em que projeto (e em que aba dele) a página está, para a moldura mostrar o caminho no topo
 *       ("Projetos / Festival / Tarefas") e a barra de abas do projeto;</li>
 *   <li>"volta de onde veio": um formulário com o campo {@code retorno} volta para essa página depois de salvar,
 *       e as páginas de edição recebem {@code retornoPara} (de onde a pessoa chegou) para o Salvar e o Cancelar.</li>
 * </ul>
 */
@Configuration
public class Navegacao implements WebMvcConfigurer, HandlerInterceptor {

    public static final String RETORNO = "retorno";

    private static final Pattern DO_PROJETO = Pattern.compile("^/projetos/(\\d+)(/.*)?$");
    /** Páginas de um item do projeto cujo endereço não traz o id do projeto: ele vem do que a página mostra. */
    private static final Pattern DE_ITEM = Pattern.compile("^/(tarefas|documentos|orcamento|editais)/.*$");
    private static final String[] CAMINHOS_ATE_O_PROJETO = {"getProjeto", "projeto", "getEdital", "edital"};

    private final ProjetoService projetos;

    public Navegacao(ProjetoService projetos) {
        this.projetos = projetos;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns("/css/**", "/js/**", "/img/**", "/fontes/**", "/favicon.ico");
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView mav) {
        if (mav == null || mav.getViewName() == null) {
            return;
        }
        String caminho = req.getRequestURI().substring(req.getContextPath().length());
        if (mav.getViewName().startsWith("redirect:")) {
            String retorno = seguro(req.getParameter(RETORNO));
            if (retorno != null && "POST".equals(req.getMethod())) {
                mav.setViewName("redirect:" + retorno);
            }
            return;
        }
        mav.addObject("retornoPara", retornoPara(req, caminho));
        if (req.getUserPrincipal() == null) {
            return;
        }
        Long projetoId = projetoDaPagina(caminho, mav);
        if (projetoId != null) {
            try {
                projetos.naTela(projetoId, req.getUserPrincipal().getName()).ifPresent(p -> {
                    mav.addObject("projetoNaTela", p);
                    mav.addObject("abaDoProjeto", aba(caminho));
                });
            } catch (RuntimeException e) {
                // sem o caminho e as abas a página continua funcionando
            }
        }
    }

    /** Em que aba do projeto a página fica. */
    static String aba(String caminho) {
        Matcher m = DO_PROJETO.matcher(caminho);
        String resto = m.matches() ? (m.group(2) == null ? "" : m.group(2)) : caminho;
        if (resto.startsWith("/equipe") || resto.startsWith("/ficha-tecnica") || resto.startsWith("/pessoas/")
                || resto.startsWith("/perfis/") || resto.startsWith("/integrantes/")) return "equipe";
        if (resto.startsWith("/tarefas")) return "tarefas";
        if (resto.startsWith("/documentos")) return "documentos";
        if (resto.startsWith("/orcamento")) return "orcamento";
        if (resto.startsWith("/editais")) return "editais";
        if (resto.startsWith("/historico")) return "historico";
        return "geral";
    }

    private static Long projetoDaPagina(String caminho, ModelAndView mav) {
        Matcher m = DO_PROJETO.matcher(caminho);
        if (m.matches()) {
            return Long.valueOf(m.group(1));
        }
        if (!DE_ITEM.matcher(caminho).matches()) {
            return null;
        }
        for (Object valor : mav.getModel().values()) {
            Long id = idDoProjeto(valor, 0);
            if (id != null) return id;
        }
        return null;
    }

    private static Long idDoProjeto(Object valor, int nivel) {
        if (valor == null || nivel > 2) return null;
        if (valor instanceof Projeto p) return p.getId();
        if (valor.getClass().getName().startsWith("java.")) return null;
        for (String nome : CAMINHOS_ATE_O_PROJETO) {
            try {
                Method metodo = valor.getClass().getMethod(nome);
                Long id = idDoProjeto(metodo.invoke(valor), nivel + 1);
                if (id != null) return id;
            } catch (ReflectiveOperationException | RuntimeException e) {
                // este objeto não leva ao projeto por aqui
            }
        }
        return null;
    }

    /** De onde a pessoa chegou: o retorno já pedido, ou a página anterior (se for deste site e não for esta mesma). */
    private static String retornoPara(HttpServletRequest req, String caminho) {
        String pedido = seguro(req.getParameter(RETORNO));
        if (pedido != null) return pedido;
        String anterior = req.getHeader("Referer");
        if (anterior == null) return null;
        try {
            URI uri = URI.create(anterior);
            if (uri.getHost() != null && !uri.getHost().equalsIgnoreCase(req.getServerName())) return null;
            String path = uri.getRawPath();
            if (path == null || path.isEmpty()) return null;
            path = path.substring(Math.min(path.length(), req.getContextPath().length()));
            if (path.equals(caminho)) return null;
            return seguro(uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Só caminhos deste site ("/algo"), nunca outro endereço ("//site", "https://..."). */
    static String seguro(String caminho) {
        if (caminho == null || caminho.isBlank() || caminho.length() > 300) return null;
        if (!caminho.startsWith("/") || caminho.startsWith("//") || caminho.startsWith("/\\")) return null;
        if (caminho.chars().anyMatch(c -> c < 0x20 || c == '\\')) return null;
        if (caminho.startsWith("/login") || caminho.startsWith("/logout")) return null;
        return caminho;
    }
}
