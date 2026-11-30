# Relatório da atividade

Gerenciador de tarefas full stack (Java 21, Spring Boot, H2, HTML/CSS/JS) desenvolvido com um agente de IA guiado por `AGENTS.md` e pelas Skills de `.github/skills`.

> **Agente utilizado:** Claude Code (Anthropic), no lugar do GitHub Copilot previsto no roteiro. O fluxo foi o mesmo: o agente leu o `AGENTS.md` e as Skills, propôs planos, implementou incrementalmente, rodou os testes e revisou o diff.

## Integrantes

| Nome | RA | Papel |
|---|---|---|
| Andre Magalhaes | 22606828 | Escreveu os prompts, definiu o escopo, autorizou as correções e revisou os resultados |

- Repositório: https://github.com/magalhaesandre756/uso-de-agentes
- Branch: `claude/practical-davinci-g2slpx`

## Prompts utilizados

| # | Prompt | Objetivo | Resultado |
|---|---|---|---|
| 1 | "vamos continuar a fazer esse projeto" | Retomar o trabalho | O agente leu o repositório, rodou `mvn test` (4 testes, verde) e perguntou o modo de trabalho e o escopo antes de editar |
| 2 | Respostas: "Faça você" e "Passo 7: prioridade" | Definir quem implementa e o quê | Plano em 5 etapas e o commit `76fe7a0` |
| 3 | "pronto tente novamente, me dê o que podemos melhorar nesse projeto, e faça um documento com os tópicos para escrever no relatório" | Push após liberar o GitHub, lista de melhorias, roteiro do relatório | Push feito; 14 melhorias listadas, 3 delas confirmadas com a aplicação rodando |
| 4 | Prompt do Passo 7 do README ("Não implemente ainda. Analise impactos...") | Registrar a análise de impacto | Análise por camada e plano incremental, sem editar arquivos (a prioridade já estava implementada) |
| 5 | "faça o passo 9" e depois "Autorizo a correção" | Depuração controlada | Diagnóstico com evidências, pedido de autorização, correção de uma linha |
| 6 | "faça o passo 10 agora" | Code review do diff | 8 achados classificados, nenhum CRITICAL ou HIGH, sem editar arquivos |
| 7 | "sim corrija todos os achados e melhore cada ponto que puder melhorar" | Corrigir o review | 6 commits; testes de 13 para 35; CI criado |
| 8 | "ok agora termine o projeto" | Desafio final e relatório | Filtros por título e status (2 commits) e este relatório |

**Observação sobre a ordem:** o prompt do Passo 7 (nº 4) foi enviado depois que a prioridade já estava implementada. O agente avisou e não reimplementou. O ideal seria enviá-lo antes, para revisar o plano e só então autorizar a implementação. Os prompts 1 e 2 já tinham produzido um plano antes da implementação, mas sem uma etapa de revisão explícita.

## Plano proposto pelo agente

**Passo 7, prioridade.** O plano foi seguido como proposto, compilando ao fim de cada etapa:

1. Domínio: enum `TaskPriority` e campo obrigatório em `Task`.
2. API: `@NotNull priority` em `TaskRequest`, campo em `TaskResponse`, repasse no `TaskService`. O Controller não muda.
3. Erros: tratar JSON inválido e valor de enum inexistente no formato `ApiError`.
4. Testes: atualizar o `TaskServiceTest` e criar o `TaskControllerTest`, sem dependências novas.
5. Frontend: select, badge, edição.

**Correções do code review.** Seis commits, cada um compilado e testado: formatação (sem mudar comportamento), backend, frontend, documentação, build e CI.

**Desafio final.** Três etapas:

1. Backend:
    - `?title=` e `?status=` opcionais.
    - O Controller só repassa os filtros; o Service escolhe a consulta.
    - Consultas derivadas do Spring Data no Repository.
    - Testes nas três camadas.
2. Frontend: busca com espera curta enquanto se digita, seletor de status, botão "Limpar filtros" e aviso de lista vazia.
3. Documentação: contrato da API e este relatório.

## Alterações aceitas e rejeitadas

| Decisão | Escolha | Motivo |
|---|---|---|
| Prioridade obrigatória na API | Aceita | O requisito diz "toda tarefa deve possuir prioridade"; segue o padrão do `status` |
| Valor padrão `MEDIUM` na API | Rejeitada | Esconderia um erro do cliente; o padrão fica só no formulário |
| Tratar JSON inválido no `GlobalExceptionHandler` | Aceita | Sem isso, `"priority":"URGENT"` voltava no formato de erro do Spring |
| Reformatar o código em um commit separado | Aceita | Nos primeiros commits foi rejeitada (diff grande); depois virou um commit só de formatação, para que as correções ficassem legíveis |
| Validar o título depois de tirar os espaços, no Service | Aceita | A regra de negócio fica no Service (`AGENTS.md`); `@Size` sozinho contava os espaços |
| Ordenar a lista por prioridade | Aceita | Melhoria de uso; registrada como regra de domínio no `AGENTS.md` |
| Trocar o teste de listagem que esperava ordem de inserção | Aceita | O comportamento mudou de propósito; foi substituído por um teste explícito da nova ordem, sem enfraquecer asserções |
| `novalidate` no formulário | Aceita | O backend é a autoridade das regras; as mensagens da tela são sempre as da API |
| Alterar o `pom.xml` (Mockito como agente) | Aceita, com motivo | Remove os avisos do JDK 21 sobre autoanexação; nenhuma dependência nova |
| Console H2 só em perfil dev | Rejeitada | O Passo 5 do README usa o console |
| Filtros com uma única consulta JPQL com parâmetros opcionais | Rejeitada | As consultas derivadas (`ContainingIgnoreCase`) são mais simples e tratam `%` e `_` digitados como texto comum |
| Filtros como `@RequestParam` (e não um DTO de filtro) | Aceita | Um DTO com `@ModelAttribute` devolveria mensagens de conversão com nomes de classes internas |

## Evidências de testes

`mvn test` termina com **49 testes, 0 falhas, `BUILD SUCCESS`** (eram 4 no início) e sem avisos.

| Classe | Testes | O que cobre |
|---|---|---|
| `TaskServiceTest` (Mockito) | 19 | Criar, `trim()` do título e da descrição, título inválido sem alterar a tarefa, ordenação, cada combinação de filtros, filtro de título em branco, 404 na busca, na atualização e na exclusão |
| `TaskControllerTest` (MockMvc) | 23 | Todos os verbos; 201/200/204/400/404/405/415/500 no formato `ApiError`; filtros repassados ao Service; status de filtro inválido; 500 sem detalhes internos |
| `TaskRepositoryTest` (H2 real) | 7 | Prioridade gravada como texto, coluna obrigatória, busca sem diferenciar maiúsculas, filtros combinados, `%` tratado como texto |

Critérios de aceite do desafio, verificados com a aplicação rodando:

| Requisição | Resultado |
|---|---|
| `GET /api/tasks?title=copilot&status=PENDING` | `["Estudar Copilot"]`, 200 |
| `GET /api/tasks?title=COPILOT` | `["Revisar COPILOT chat", "Estudar Copilot"]`, 200 |
| `GET /api/tasks?status=PENDING` | `["Ler sobre Java", "Estudar Copilot"]`, 200 |
| `GET /api/tasks?status=FEITO` | 400, `errors.status = "valor inválido; use um de: PENDING, IN_PROGRESS, DONE"` |

Teste da interface no navegador (Playwright): 23 verificações, todas OK. Entre elas: erro ao lado do campo, clique duplo sem duplicar, ordenação, edição, exclusão, filtros sozinhos e combinados, uma única requisição ao digitar, "Limpar filtros", celular sem rolagem horizontal e nenhum erro de JavaScript.

CI: o GitHub Actions roda `mvn -B verify` em todo push e pull request.

![Tela principal](docs/img/tela-principal.png)

![Filtros combinados e erro de validação ao lado do campo](docs/img/filtros-e-validacao.png)

## Erro investigado e causa raiz

| Etapa | O que aconteceu |
|---|---|
| Erro introduzido | `app.js`, linha 1: `const api='/api/tasks'` trocado por `'/api/task'` |
| Sintoma | Lista vazia e "Falha na operação", mesmo com uma tarefa cadastrada |
| Evidência | Aba Network: `GET /api/task` → 404. `GET /api/tasks` direto → 200 com a tarefa, então backend e banco estavam funcionando |
| Investigação | `TaskController` atende em `@RequestMapping("/api/tasks")`; o `app.js` usava `/api/task` em todas as chamadas; no último commit a linha era `/api/tasks` |
| Causa raiz | O frontend chamava uma rota que nenhum Controller atende |
| Correção | Voltar a linha 1 para `'/api/tasks'`, só depois da autorização |
| Confirmação | Depois de reiniciar a aplicação, a lista voltou; `git status` limpo, nada do erro foi para commit |

Dois achados da depuração:

1. **A correção não apareceu de primeira.** O `mvn spring-boot:run` serve os arquivos estáticos de `target/classes`, uma cópia feita no build; foi preciso reiniciar.
2. **A mensagem "Falha na operação" escondia o 404.** Isso virou o achado #5 do code review e foi corrigido: hoje a tela mostra "Recurso não encontrado (HTTP 404)".

## Resultado do code review

Diff revisado: `8a502c8..76fe7a0` (prioridade). Nenhum achado CRITICAL ou HIGH. Os 8 achados foram corrigidos após autorização explícita.

| # | Severidade | Achado | Correção |
|---|---|---|---|
| 1 | MEDIUM (já existia) | `"   a"` aceito como título | `3ab4cba`: `trim()` e validação no Service |
| 2 | MEDIUM | Testes HTTP só cobriam POST | `3ab4cba`: todos os verbos e erros |
| 3 | LOW | Erros fora do formato `ApiError` (tipo errado, `/abc`, 415) | `3ab4cba`: um único formato para todo erro |
| 4 | LOW | Mensagens de validação em dois idiomas | `3ab4cba`: todas em português |
| 5 | LOW (já existia) | Tela não dizia qual campo falhou | `7c6b1d5`: erro ao lado do campo, com status HTTP |
| 6 | SUGGESTION | `task.priority.toLowerCase()` quebrava sem prioridade | `7c6b1d5`: render seguro |
| 7 | SUGGESTION | Mudança de contrato não documentada | `d400cfa`: seção "Contrato da API" no README |
| 8 | SUGGESTION | Nenhum teste usava o H2 | `3ab4cba`: `TaskRepositoryTest` |

Aderência ao `AGENTS.md`, revisada em cada diff: o Controller não acessa o Repository, há injeção por construtor e DTOs na entrada e na saída, nenhum segredo, nenhum stack trace nas respostas, e o `pom.xml` só foi alterado com o motivo explicado.

## Aprendizados

Este exercício foi ótimo para me ajudar a desenvolver melhor com IA e entender como montar agentes para determinadas tarefas. Acredito que tenha agregado muito para minha formação e como profissional, pois hoje o uso de agentes está muito imerso na programação.

Pontos práticos que observei durante a atividade:

- **O `AGENTS.md` muda o comportamento do agente.** A regra "analisar, propor plano e implementar incrementalmente" fez o agente perguntar o escopo antes de editar, apresentar planos e compilar a cada etapa. A regra sobre dependências o fez explicar a mudança no `pom.xml`.
- **Prompt vago gera perguntas; prompt específico gera ação previsível.** "Vamos continuar" exigiu esclarecimento. O prompt do README ("Não implemente ainda. Analise impactos...") produziu exatamente uma análise, sem edições.
- **Testes com mock não bastam.** O título `"   a"` passava em todos os testes e só apareceu testando a aplicação de verdade com `curl`. Por isso foram criados testes de camada HTTP (MockMvc) e de banco (`@DataJpaTest`).
- **Evidência antes de conclusão.** No Passo 9, a causa raiz só foi afirmada depois de comparar `GET /api/task` (404) com `GET /api/tasks` (200) e conferir o `@RequestMapping`. E "corrigido" só valeu depois de ver a correção funcionando na aplicação reiniciada.
- **Quem decide sou eu.** O agente pediu autorização antes de corrigir (Passos 9 e 10). Coube a mim aceitar ou rejeitar propostas como o valor padrão de prioridade e o perfil dev do H2.
