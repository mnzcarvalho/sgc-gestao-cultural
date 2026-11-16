package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.alerta.AlertaService;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Os limites de dias dos alertas da Home (30 dias à frente, 90 dias para trás) e o teto de 50 alertas. */
@SpringBootTest
@Transactional
class AlertaLimitesTest {

    @Autowired AlertaService alertas;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired EditalRepository editais;
    @Autowired OpcaoRepository opcoes;
    @Autowired Clock relogio;

    Usuario ana;
    Projeto projeto;
    LocalDate hoje;

    @BeforeEach
    void preparar() {
        hoje = LocalDate.now(relogio);
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private void doc(String tipo, LocalDate validade) {
        documentos.saveAndFlush(new Documento(projeto, TestesApoio.integrante(projeto, ana),
                TestesApoio.categoria(opcoes, tipo), tipo + ".pdf", UUID.randomUUID() + ".pdf",
                "application/pdf", 1, validade, LocalDateTime.now(relogio)));
    }

    private List<String> textos() {
        return alertas.alertasDe("ana@teste.com").stream().map(AlertaService.Alerta::texto).toList();
    }

    private boolean temAlertaCom(String trecho) {
        return textos().stream().anyMatch(t -> t.contains(trecho));
    }

    @Test
    void documentoQueVenceEmTrintaDiasAlertaEEmTrintaEUmNao() {
        doc("Doc30", hoje.plusDays(30));
        doc("Doc31", hoje.plusDays(31));

        assertTrue(temAlertaCom("Doc30"));
        assertFalse(temAlertaCom("Doc31"));
    }

    @Test
    void documentoVencidoHa89DiasAlertaEHa91Nao() {
        doc("Venc89", hoje.minusDays(89));
        doc("Venc90", hoje.minusDays(90));
        doc("Venc91", hoje.minusDays(91));

        assertTrue(temAlertaCom("Venc89"));
        assertTrue(temAlertaCom("Venc90"));
        assertFalse(temAlertaCom("Venc91"));
    }

    @Test
    void documentoSemValidadeNuncaAlerta() {
        doc("SemValidade", null);
        assertTrue(textos().isEmpty());
    }

    @Test
    void documentoQueVenceHojeAlertaComTextoDeHoje() {
        doc("DocHoje", hoje);
        assertTrue(temAlertaCom("DocHoje") && temAlertaCom("vence hoje"));
    }

    @Test
    void editalComPrazoHojeAlertaEComPrazoDeOntemNao() {
        editais.saveAndFlush(new Edital(projeto, "EditalHoje", null, hoje, null, List.of()));
        editais.saveAndFlush(new Edital(projeto, "EditalOntem", null, hoje.minusDays(1), null, List.of()));

        assertTrue(temAlertaCom("EditalHoje"));
        assertTrue(temAlertaCom("terminam hoje"));
        assertFalse(temAlertaCom("EditalOntem"));
    }

    @Test
    void editalAte30DiasAlertaEDe31DiasNao() {
        editais.saveAndFlush(new Edital(projeto, "Edital30", null, hoje.plusDays(30), null, List.of()));
        editais.saveAndFlush(new Edital(projeto, "Edital31", null, hoje.plusDays(31), null, List.of()));

        assertTrue(temAlertaCom("Edital30"));
        assertFalse(temAlertaCom("Edital31"));
    }

    @Test
    void projetoComPrazoHa30DiasAlertaEHa31Nao() {
        Projeto velho30 = new Projeto("Velho30", null, hoje.minusDays(30));
        velho30.adicionarPessoa(ana, Papel.CRIADOR);
        projetos.saveAndFlush(velho30);
        Projeto velho31 = new Projeto("Velho31", null, hoje.minusDays(31));
        velho31.adicionarPessoa(ana, Papel.CRIADOR);
        projetos.saveAndFlush(velho31);

        assertTrue(temAlertaCom("projeto Velho30"));
        assertFalse(temAlertaCom("Velho31"));
    }

    @Test
    void projetoComPrazoEm30DiasAlertaEEm31Nao() {
        Projeto perto = new Projeto("Perto", null, hoje.plusDays(30));
        perto.adicionarPessoa(ana, Papel.CRIADOR);
        projetos.saveAndFlush(perto);
        Projeto longe = new Projeto("Longe", null, hoje.plusDays(31));
        longe.adicionarPessoa(ana, Papel.CRIADOR);
        projetos.saveAndFlush(longe);

        assertTrue(temAlertaCom("projeto Perto"));
        assertFalse(temAlertaCom("projeto Longe"));
    }

    @Test
    void sessentaAlertasViramNoMaximoCinquentaEFicamOsMaisUrgentes() {
        for (int i = 0; i < 55; i++) {
            doc("Tarde" + i, hoje.plusDays(20));
        }
        for (int i = 0; i < 5; i++) {
            doc("Urgente" + i, hoje.minusDays(10));
        }

        var lista = alertas.alertasDe("ana@teste.com");

        assertEquals(50, lista.size());
        for (int i = 0; i < 5; i++) {
            final String nome = "Urgente" + i;
            assertTrue(lista.stream().anyMatch(a -> a.texto().contains(nome)), "faltou " + nome);
        }
        assertFalse(lista.get(0).data().isAfter(lista.get(49).data()));
    }

    @Test
    void pessoaSemProjetosNaoTemAlertas() {
        usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        assertTrue(alertas.alertasDe("eva@teste.com").isEmpty());
    }
}
