@capitulo 8 APÊNDICE

Este apêndice reúne trechos do código-fonte produzido pelo autor que ilustram as decisões descritas no capítulo 5. O código completo, com todas as classes, páginas, folhas de estilo e os 406 testes automatizados, está disponível no repositório público https://github.com/mnzcarvalho/sgc-gestao-cultural. As linhas de import foram omitidas para economizar espaço.

## APÊNDICE A – CONFIGURAÇÃO DE SEGURANÇA

A classe SecurityConfig define o BCrypt para as senhas, a busca do usuário pelo e-mail no login e quais páginas são públicas (seções 5.2.6 e [Segurança.NF-02]).

!codigo sgc/src/main/java/br/edu/aesa/sgc/config/SecurityConfig.java

## APÊNDICE B – REGRAS DE PAPÉIS NA ENTIDADE PROJETO

Trecho da entidade Projeto com as regras de papel ([Gestão da equipe.RN-03] e [Papéis distintos.RN-04]).

!codigo sgc/src/main/java/br/edu/aesa/sgc/projeto/Projeto.java | 108-147

## APÊNDICE C – SERVIÇO DE PROJETOS

O ProjetoService centraliza a criação, a busca com verificação de acesso e a regra de edição usada pelos demais módulos.

!codigo sgc/src/main/java/br/edu/aesa/sgc/projeto/ProjetoService.java | 14-93

## APÊNDICE D – SITUAÇÃO DOS PRAZOS

Regra única de vencimento usada por documentos, editais, tarefas e projetos ([Situação dos prazos.RN-07]).

!codigo sgc/src/main/java/br/edu/aesa/sgc/comum/SituacaoPrazo.java

## APÊNDICE E – CONFERÊNCIA DE DOCUMENTOS DO EDITAL

Compara os documentos exigidos pelo edital com os documentos da equipe ([Conferência de documentos.RF-11]).

!codigo sgc/src/main/java/br/edu/aesa/sgc/edital/Conferencia.java

## APÊNDICE F – TRATAMENTO GLOBAL DE ERROS

!codigo sgc/src/main/java/br/edu/aesa/sgc/config/TratamentoDeErros.java

## APÊNDICE G – INVERSÃO DE DEPENDÊNCIA NA INTEGRAÇÃO COM OS MAPAS CULTURAIS

A interface FonteEditais permite trocar a fonte real por uma fonte falsa nos testes (seção 5.2.6, princípio DIP).

!codigo sgc/src/main/java/br/edu/aesa/sgc/editalpe/FonteEditais.java

Trecho de LeitorMapaCultural, que converte o JSON da API em objetos:

!codigo sgc/src/main/java/br/edu/aesa/sgc/editalpe/LeitorMapaCultural.java | 25-56

## APÊNDICE H – ENVIO E VALIDAÇÃO DE MENSAGENS DO CHAT

!codigo sgc/src/main/java/br/edu/aesa/sgc/chat/ChatService.java | 149-160, 180-188, 212-221

## APÊNDICE I – EXEMPLO DE TESTE AUTOMATIZADO DE ACESSO CRUZADO

Os testes de acesso cruzado criam dois projetos de pessoas diferentes e tentam alterar dados de um pelo endereço do outro ([Privacidade e controle de acesso.NF-03]).

!codigo sgc/src/test/java/br/edu/aesa/sgc/acesso/AcessoCruzadoWebTest.java | 102-124

## APÊNDICE J – RESULTADO DA EXECUÇÃO DOS TESTES

!resultado-testes
