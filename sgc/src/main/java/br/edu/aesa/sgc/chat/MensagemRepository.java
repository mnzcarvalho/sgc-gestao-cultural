package br.edu.aesa.sgc.chat;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface MensagemRepository extends JpaRepository<Mensagem, Long> {

    /** Mensagens do projeto depois de um id, da mais nova para a mais antiga (a página inverte). */
    @Query("""
            select m from Mensagem m join fetch m.remetente
            where m.projeto.id = :projetoId and m.id > :depois
            order by m.id desc
            """)
    List<Mensagem> doProjeto(Long projetoId, Long depois, Pageable limite);

    /** Conversa pessoal entre duas pessoas, nos dois sentidos. */
    @Query("""
            select m from Mensagem m join fetch m.remetente
            where m.id > :depois
              and ((m.remetente.id = :a and m.destinatario.id = :b)
                or (m.remetente.id = :b and m.destinatario.id = :a))
            order by m.id desc
            """)
    List<Mensagem> entre(Long a, Long b, Long depois, Pageable limite);

    /** Última mensagem de cada projeto: [projetoId, idDaMensagem]. */
    @Query("select m.projeto.id, max(m.id) from Mensagem m where m.projeto.id in :projetoIds group by m.projeto.id")
    List<Object[]> ultimasDosProjetos(Collection<Long> projetoIds);

    /** Última mensagem que mandei para cada pessoa: [destinatarioId, idDaMensagem]. */
    @Query("select m.destinatario.id, max(m.id) from Mensagem m where m.remetente.id = :eu and m.destinatario.id is not null group by m.destinatario.id")
    List<Object[]> ultimasEnviadas(Long eu);

    /** Última mensagem que cada pessoa me mandou: [remetenteId, idDaMensagem]. */
    @Query("select m.remetente.id, max(m.id) from Mensagem m where m.destinatario.id = :eu group by m.remetente.id")
    List<Object[]> ultimasRecebidas(Long eu);

    /** Não lidas por projeto: [projetoId, quantidade]. */
    @Query("""
            select m.projeto.id, count(m) from Mensagem m
            where m.projeto.id in :projetoIds and m.remetente.id <> :eu
              and m.id > coalesce((select max(l.ultimaLida) from LeituraChat l
                                   where l.usuarioId = :eu and l.projetoId = m.projeto.id), 0)
            group by m.projeto.id
            """)
    List<Object[]> naoLidasPorProjeto(Collection<Long> projetoIds, Long eu);

    /** Não lidas por pessoa que me escreveu: [remetenteId, quantidade]. */
    @Query("""
            select m.remetente.id, count(m) from Mensagem m
            where m.destinatario.id = :eu
              and m.id > coalesce((select max(l.ultimaLida) from LeituraChat l
                                   where l.usuarioId = :eu and l.parceiroId = m.remetente.id), 0)
            group by m.remetente.id
            """)
    List<Object[]> naoLidasPessoais(Long eu);
}
