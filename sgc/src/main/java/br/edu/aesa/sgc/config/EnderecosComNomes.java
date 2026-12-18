package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.tarefa.TarefaRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Endereços com o nome no lugar do número: "/projetos/festival-frevo-na-rua-2026/editais/funcultura-2026"
 * em vez de "/projetos/2/editais/3". Vale para o projeto e, dentro dele, para editais, pessoas com conta
 * ("/pessoas/marina-albuquerque") e perfis da agenda ("/perfis/seu-biu-do-pife"); e para o perfil na agenda de quem
 * está logado ("/pessoas/perfil/seu-biu-do-pife": os nomes valem entre os perfis dessa pessoa); e para documentos
 * dos projetos ("/documentos/rg-carla-menezes/editar": categoria + pessoa; entre nomes iguais, o mais novo fica
 * com o nome limpo e os outros levam o número); e para tarefas ("/tarefas/montar-o-palco/editar", pelo título).
 * <ul>
 *   <li>na saída, todo link e redirecionamento que o sistema gera troca o número pelo nome;</li>
 *   <li>na entrada, o nome volta a ser número antes de chegar aos controllers (que continuam usando ids);</li>
 *   <li>os endereços com número continuam funcionando (links antigos, favoritos).</li>
 * </ul>
 * Nomes iguais em dois projetos (ou dois editais do mesmo projeto) ganham o número no fim: "festival-7".
 */
@Component
public class EnderecosComNomes extends OncePerRequestFilter implements Ordered {

    private static final Pattern ENTRADA = Pattern.compile("^/projetos/([^/]+)(?:/(editais|pessoas|perfis)/([^/]+))?(/.*)?$");
    private static final Pattern SAIDA = Pattern.compile("/projetos/(\\d+)(?:/(editais|pessoas|perfis)/(\\d+))?(?=[/?#]|$)");
    private static final Pattern ENTRADA_PERFIL = Pattern.compile("^/pessoas/perfil/([^/]+)(/.*)?$");
    private static final Pattern SAIDA_PERFIL = Pattern.compile("/pessoas/perfil/(\\d+)(?=[/?#]|$)");
    private static final Set<String> RESERVADOS_PERFIL = Set.of("documentos", "novo");
    /** Documentos e tarefas: ids do sistema todo (o endereço não passa pelo projeto). */
    private static final Pattern ENTRADA_DOC = Pattern.compile("^/(documentos|tarefas)/([^/]+)(/.*)?$");
    private static final Pattern SAIDA_DOC = Pattern.compile("(?<!/perfil)/(documentos|tarefas)/(\\d+)(?=[/?#]|$)");
    /** Id que não existe: um nome desconhecido dá "não encontrado", como um endereço proibido (não revela o que existe). */
    private static final long NENHUM = 0L;
    private static final Pattern SUFIXO_ID = Pattern.compile("^.+-(\\d+)$");
    private static final Set<String> RESERVADOS = Set.of("novo");

    private final ProjetoRepository projetos;
    private final EditalRepository editais;
    private final ContatoRepository contatos;
    private final DocumentoRepository documentos;
    private final TarefaRepository tarefas;
    private final boolean ligado;

    public EnderecosComNomes(ProjetoRepository projetos, EditalRepository editais, ContatoRepository contatos,
                             DocumentoRepository documentos, TarefaRepository tarefas,
                             @Value("${sgc.enderecos.com-nomes:true}") boolean ligado) {
        this.documentos = documentos;
        this.tarefas = tarefas;
        this.projetos = projetos;
        this.editais = editais;
        this.contatos = contatos;
        this.ligado = ligado;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 10;   // depois da segurança, antes do Spring MVC
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String p = req.getRequestURI().substring(req.getContextPath().length());
        return !ligado || p.startsWith("/css/") || p.startsWith("/js/") || p.startsWith("/img/") || p.startsWith("/fontes/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Mapa mapa = new Mapa();
        String ctx = req.getContextPath();
        String caminho = req.getRequestURI().substring(ctx.length());
        String comNumeros = paraNumeros(caminho, mapa);
        HttpServletRequest pedido = comNumeros.equals(caminho) ? req : new HttpServletRequestWrapper(req) {
            @Override public String getRequestURI() { return ctx + comNumeros; }
            @Override public String getServletPath() { return comNumeros; }
            @Override public String getPathInfo() { return null; }
            @Override public StringBuffer getRequestURL() {
                StringBuffer url = new StringBuffer(req.getScheme()).append("://").append(req.getServerName());
                int porta = req.getServerPort();
                if (porta != 80 && porta != 443) url.append(':').append(porta);
                return url.append(ctx).append(comNumeros);
            }
        };
        HttpServletResponse resposta = new HttpServletResponseWrapper(res) {
            @Override public String encodeURL(String url) { return paraNomes(super.encodeURL(url), mapa); }
            @Override public String encodeRedirectURL(String url) { return paraNomes(super.encodeRedirectURL(url), mapa); }
            @Override public void sendRedirect(String local) throws IOException { super.sendRedirect(paraNomes(local, mapa)); }
        };
        chain.doFilter(pedido, resposta);
    }

    /** "/projetos/festival/editais/funcultura/editar" → "/projetos/2/editais/3/editar". */
    String paraNumeros(String caminho, Mapa mapa) {
        Matcher dc = ENTRADA_DOC.matcher(caminho);
        if (dc.matches()) {
            String tipo = dc.group(1), n = dc.group(2);
            if (numero(n)) return caminho;
            Long id = mapa.globalPorNome(tipo, n);   // nome desconhecido vira 0: "não encontrado", igual a um proibido
            return "/" + tipo + "/" + (id == null ? NENHUM : id) + (dc.group(3) == null ? "" : dc.group(3));
        }
        Matcher pf = ENTRADA_PERFIL.matcher(caminho);
        if (pf.matches()) {
            String n = pf.group(1);
            if (numero(n) || RESERVADOS_PERFIL.contains(n)) return caminho;
            Long id = mapa.perfilPorNome(n);
            return "/pessoas/perfil/" + (id == null ? NENHUM : id) + (pf.group(2) == null ? "" : pf.group(2));
        }
        Matcher m = ENTRADA.matcher(caminho);
        if (!m.matches()) return caminho;
        String p = m.group(1), tipo = m.group(2), e = m.group(3), resto = m.group(4) == null ? "" : m.group(4);
        if (RESERVADOS.contains(p)) return caminho;
        Long pid = numero(p) ? Long.valueOf(p) : mapa.projetoPorNome(p);
        if (pid == null) pid = NENHUM;
        String saida = "/projetos/" + pid;
        if (e != null) {
            Long eid = numero(e) || RESERVADOS.contains(e) ? null : mapa.porNome(tipo, pid, e);
            saida += "/" + tipo + "/" + (numero(e) || RESERVADOS.contains(e) ? e : eid == null ? NENHUM : eid);
        }
        return saida + resto;
    }

    /** Em qualquer link: "/projetos/2/editais/3" → "/projetos/festival/editais/funcultura". */
    String paraNomes(String url, Mapa mapa) {
        if (url != null && (url.contains("/documentos/") || url.contains("/tarefas/"))) {
            Matcher dc = SAIDA_DOC.matcher(url);
            StringBuilder sb = new StringBuilder();
            while (dc.find()) {
                Long id = Long.valueOf(dc.group(2));
                String nome = mapa.nomeGlobal(dc.group(1), id);
                dc.appendReplacement(sb, Matcher.quoteReplacement("/" + dc.group(1) + "/" + (nome == null ? id : nome)));
            }
            dc.appendTail(sb);
            url = sb.toString();
        }
        if (url != null && url.contains("/pessoas/perfil/")) {
            Matcher pf = SAIDA_PERFIL.matcher(url);
            StringBuilder sb = new StringBuilder();
            while (pf.find()) {
                Long id = Long.valueOf(pf.group(1));
                String nome = mapa.nomeDoPerfil(id);
                pf.appendReplacement(sb, Matcher.quoteReplacement("/pessoas/perfil/" + (nome == null ? id : nome)));
            }
            pf.appendTail(sb);
            url = sb.toString();
        }
        if (url == null || !url.contains("/projetos/")) return url;
        Matcher m = SAIDA.matcher(url);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            Long pid = Long.valueOf(m.group(1));
            String nomeP = mapa.nomeDoProjeto(pid);
            String troca = "/projetos/" + (nomeP == null ? pid : nomeP);
            if (m.group(2) != null) {
                Long eid = Long.valueOf(m.group(3));
                String nomeE = mapa.nome(m.group(2), pid, eid);
                troca += "/" + m.group(2) + "/" + (nomeE == null ? eid : nomeE);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(troca));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static boolean numero(String s) {
        return !s.isEmpty() && s.chars().allMatch(Character::isDigit);
    }

    /** "Festival Frevo na Rua 2026" → "festival-frevo-na-rua-2026". */
    static String nomeParaEndereco(String nome) {
        String s = Normalizer.normalize(nome == null ? "" : nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        if (s.length() > 60) s = s.substring(0, 60).replaceAll("-+$", "");
        return s;
    }

    /** Os nomes da requisição, lidos do banco só se forem precisos (e uma vez só). */
    final class Mapa {
        private Map<Long, String> nomeDoProjeto;
        private Map<String, Long> projetoDoNome;
        /** Por tipo ("editais", "pessoas", "perfis"): projeto → (id → nome no endereço) e o inverso. */
        private final Map<String, Map<Long, Map<Long, String>>> nomes = new HashMap<>();
        private final Map<String, Map<Long, Map<String, Long>>> ids = new HashMap<>();

        private Map<Long, String> nomeDoPerfil;
        private Map<String, Long> perfilDoNome;

        String nomeDoProjeto(Long id) { projetos(); return nomeDoProjeto.get(id); }

        /** "documentos" / "tarefas": id → nome no endereço, e o inverso. */
        private final Map<String, Map<Long, String>> nomeGlobal = new HashMap<>();
        private final Map<String, Map<String, Long>> globalDoNome = new HashMap<>();

        String nomeDoPerfil(Long id) { perfis(); return nomeDoPerfil.get(id); }

        String nomeGlobal(String tipo, Long id) { globais(tipo); return nomeGlobal.get(tipo).get(id); }

        Long globalPorNome(String tipo, String nome) {
            globais(tipo);
            Long id = globalDoNome.get(tipo).get(nome);
            return id != null ? id : porSufixo(nome, nomeGlobal.get(tipo).keySet());
        }

        /**
         * Documento: "RG" de "Carla Menezes" → "rg-carla-menezes"; tarefa: "Montar o palco" → "montar-o-palco".
         * Entre nomes iguais, o mais novo (maior id) fica com o nome limpo e os outros levam o número.
         */
        private void globais(String tipo) {
            if (nomeGlobal.containsKey(tipo)) return;
            Map<Long, String> base = new HashMap<>();
            if (tipo.equals("documentos")) {
                for (Object[] r : documentos.idsENomes()) base.put((Long) r[0], nomeParaEndereco(r[1] + " " + r[2]));
            } else {
                for (Object[] r : tarefas.idsETitulos()) base.put((Long) r[0], nomeParaEndereco((String) r[1]));
            }
            Map<String, Long> maisNovo = new HashMap<>();
            base.forEach((id, n) -> maisNovo.merge(n, id, Math::max));
            Map<Long, String> nomes = new HashMap<>();
            base.forEach((id, n) -> {
                boolean limpo = !n.isEmpty() && !numero(n) && maisNovo.get(n).equals(id);
                nomes.put(id, limpo ? n : (n.isEmpty() ? "" : n + "-") + id);
            });
            nomeGlobal.put(tipo, nomes);
            globalDoNome.put(tipo, inverter(nomes));
        }

        Long perfilPorNome(String nome) {
            perfis();
            Long id = perfilDoNome.get(nome);
            return id != null ? id : porSufixo(nome, nomeDoPerfil.keySet());
        }

        /** Os perfis da agenda de quem está logado (os de outra pessoa ficam com número). */
        private void perfis() {
            if (nomeDoPerfil != null) return;
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) {
                nomeDoPerfil = Map.of();
                perfilDoNome = Map.of();
                return;
            }
            nomeDoPerfil = unicos(contatos.idsENomesDe(a.getName()).stream().collect(
                    Collectors.toMap(r -> (Long) r[0], r -> (String) r[1])));
            perfilDoNome = inverter(nomeDoPerfil);
        }

        Long projetoPorNome(String nome) {
            projetos();
            Long id = projetoDoNome.get(nome);
            return id != null ? id : porSufixo(nome, nomeDoProjeto.keySet());
        }

        String nome(String tipo, Long pid, Long id) { carregar(tipo); return nomes.get(tipo).getOrDefault(pid, Map.of()).get(id); }

        Long porNome(String tipo, Long pid, String nome) {
            carregar(tipo);
            Long id = ids.get(tipo).getOrDefault(pid, Map.of()).get(nome);
            return id != null ? id : porSufixo(nome, nomes.get(tipo).getOrDefault(pid, Map.of()).keySet());
        }

        private void projetos() {
            if (nomeDoProjeto != null) return;
            nomeDoProjeto = unicos(projetos.idsENomes().stream().collect(
                    Collectors.toMap(r -> (Long) r[0], r -> (String) r[1])));
            projetoDoNome = inverter(nomeDoProjeto);
        }

        /** Lê do banco [projeto, id, nome] do tipo pedido, uma vez por requisição. */
        private void carregar(String tipo) {
            if (nomes.containsKey(tipo)) return;
            List<Object[]> linhas = switch (tipo) {
                case "editais" -> editais.idsProjetosENomes().stream()
                        .map(r -> new Object[]{r[1], r[0], r[2]}).toList();   // vem como [edital, projeto, nome]
                case "pessoas" -> projetos.pessoasDosProjetos();
                default -> projetos.perfisDosProjetos();
            };
            Map<Long, Map<Long, String>> porProjeto = new HashMap<>();
            for (Object[] r : linhas) {
                porProjeto.computeIfAbsent((Long) r[0], k -> new HashMap<>()).put((Long) r[1], (String) r[2]);
            }
            Map<Long, Map<Long, String>> n = new HashMap<>();
            Map<Long, Map<String, Long>> inv = new HashMap<>();
            porProjeto.forEach((pid, nomesDoProjeto) -> {
                Map<Long, String> u = unicos(nomesDoProjeto);
                n.put(pid, u);
                inv.put(pid, inverter(u));
            });
            nomes.put(tipo, n);
            ids.put(tipo, inv);
        }

        /** Nome no endereço; nome repetido (ou vazio, ou só número) leva o id no fim. */
        private Map<Long, String> unicos(Map<Long, String> nomes) {
            Map<String, Long> quantos = new HashMap<>();
            nomes.values().forEach(n -> quantos.merge(nomeParaEndereco(n), 1L, Long::sum));
            Map<Long, String> saida = new HashMap<>();
            nomes.forEach((id, n) -> {
                String base = nomeParaEndereco(n);
                boolean ambiguo = base.isEmpty() || quantos.get(base) > 1 || numero(base) || RESERVADOS.contains(base) || RESERVADOS_PERFIL.contains(base);
                saida.put(id, ambiguo ? (base.isEmpty() ? "" : base + "-") + id : base);
            });
            return saida;
        }

        private Map<String, Long> inverter(Map<Long, String> m) {
            Map<String, Long> inv = new HashMap<>();
            m.forEach((id, nome) -> inv.put(nome, id));
            return inv;
        }

        private Long porSufixo(String nome, Set<Long> ids) {
            Matcher s = SUFIXO_ID.matcher(nome);
            if (!s.matches()) return null;
            Long id = Long.valueOf(s.group(1));
            return ids.contains(id) ? id : null;
        }
    }
}
