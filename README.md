# API de pagamentos

Scaffolding do desafio técnico de Desenvolvedor Back-end Júnior.
O objetivo é oferecer uma API simples de pagamentos, isolada por cliente e preparada para integrar um gateway.
A integração com a Pagsmile usa checkout hospedado no sandbox. Revise e valide localmente antes de publicar.

## Tecnologias e arquitetura

- Java 21, Spring Boot 3.5.8 e Maven.
- Spring Web, Bean Validation, Spring Data JPA, Spring Security e PostgreSQL.
- Flyway com suporte a PostgreSQL, Springdoc OpenAPI e Actuator apenas para health.
- JUnit 5 e Mockito; Checkstyle em `validate` e SpotBugs em `verify`.
- Log estruturado nativo do Spring Boot no formato ECS.

Os pacotes são organizados por domínio:

| Pacote | Responsabilidade |
| --- | --- |
| `pagamento` | Criação, idempotência, estados, endpoints e DTOs de pagamentos |
| `transacao` | Linha do tempo e consulta filtrada do histórico |
| `cliente` | Identidade persistida e principal autenticado |
| `gateway` | Contrato neutro e adaptadores dos provedores |
| `config` | Segurança, erros HTTP, correlação e documentação |

O `PagamentoService` conhece apenas a interface `PaymentGateway`.
Os adaptadores traduzirão cada contrato externo para `ResultadoCobranca`, permitindo trocar o provedor por configuração.
Entidades não são serializadas diretamente nas respostas HTTP. Não há Lombok nem injeção por atributo.

As versões dos plugins declarados estão fixadas no POM:
Checkstyle 3.6.0 e SpotBugs 4.10.5.0.
Os demais plugins do ciclo Maven herdam versões fixadas no parent do Spring Boot.
Referências: [Checkstyle](https://maven.apache.org/plugins/maven-checkstyle-plugin/usage.html),
[SpotBugs](https://github.com/spotbugs/spotbugs-maven-plugin/releases/tag/spotbugs-maven-plugin-4.10.5.0),
[Spring Boot](https://spring.io/blog/2025/11/20/spring-boot-3-5-8-available-now/) e
[compatibilidade Springdoc](https://springdoc.org/v2/).

## Como rodar localmente

Pré-requisitos: JDK 21, Maven 3.9.14 ou superior e um banco PostgreSQL de desenvolvimento acessível.
Os comandos abaixo são instruções para execução manual após a revisão.

1. Prepare um banco vazio de desenvolvimento e configure as variáveis descritas abaixo.
2. Execute `mvn verify` para compilar e validar o projeto.
3. Execute `mvn spring-boot:run`. O Flyway aplicará as migrações V1 a V4 no banco configurado.
4. Cadastre o hash da sua chave no cliente de exemplo, conforme as instruções de segurança.
5. Acesse `http://localhost:8080/swagger-ui.html` e autentique em **Authorize**.
6. Consulte `http://localhost:8080/actuator/health`.

O projeto não inclui Maven Wrapper, Docker, Compose ou automações de deploy nesta etapa.

## Testar localmente sem credenciais

O gateway simulado permite testar a API sem credenciais da Pagsmile e sem chamadas HTTP externas.
O onboarding comercial com CNPJ é o impedimento de acesso ao sandbox neste projeto.
A [documentação de acesso](https://docs.pagsmile.com/reference/e-com-platform) orienta obter o dashboard
pelo time comercial e criar um App para receber as credenciais.

Configure o banco e a chave de API do cliente conforme as instruções abaixo. Depois, no PowerShell:

```powershell
$env:GATEWAY_ATIVO = 'simulado'
mvn spring-boot:run
```

As variáveis `PAGSMILE_*` não são necessárias neste modo.
`.env.example` sugere `GATEWAY_ATIVO=simulado`, mas não é carregado automaticamente;
sem definir a variável no processo, o padrão do application.yml continua sendo `pagsmile`.

Use o POST de criação e, em seguida, `POST /api/v1/pagamentos/{id}/sincronizar`,
sempre com a chave de API do cliente. A criação também exige `Idempotency-Key`.

| Centavos | Exemplo | Criação | Sincronização |
| --- | --- | --- | --- |
| 00 | 10.00 | PENDENTE | APROVADO |
| 01 | 10.01 | PENDENTE | RECUSADO |
| 02 | 10.02 | HTTP 502 e ERRO_INTEGRACAO | A API preserva o erro sem consultar |
| Outros | 10.03 ou 10.99 | PENDENTE | PENDENTE |

Reenviar um pagamento de centavos 02 com a mesma chave e corpo provoca a mesma falha simulada.
A consulta do adaptador usa o UUID local e lê o valor salvo no banco, inclusive após reiniciar a aplicação.
Os identificadores `SIM-...`, o prepay e a URL `https://checkout.simulado.local/...` são fictícios;
essa URL não abre um checkout real nem faz cobranças.
O modo continua exigindo PostgreSQL e autenticação por `X-API-Key`.

A V4 permite `simulado` na restrição de gateway do banco, preservando V1, V2 e V3.
Para voltar ao sandbox real, configure as credenciais e selecione `GATEWAY_ATIVO=pagsmile`.
Ao trocar de modo, use pagamentos novos para não misturar registros de provedores diferentes.

Teste unitário específico, sem Docker:

```powershell
mvn test -Dtest=SimuladoPagsmileGatewayTest
```

## Banco e variáveis de ambiente

Use `.env.example` como referência. Um arquivo `.env` não é carregado automaticamente pelo Spring Boot ou Maven.
Configure as variáveis no ambiente do processo ou na configuração de execução da IDE, sem versionar os valores.

| Variável | Uso |
| --- | --- |
| `DB_URL` | URL JDBC do PostgreSQL |
| `DB_USER` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `GATEWAY_ATIVO` | `simulado` (exemplo local), `pagsmile` (padrão sem variável) ou `juntossefaz` (stub) |
| `PAGSMILE_BASE_URL` | Padrão: `https://gateway-test.pagsmile.com` |
| `PAGSMILE_APP_ID` | App ID obtido no Merchant Dashboard; obrigatório somente no modo pagsmile |
| `PAGSMILE_SECURITY_KEY` | Security Key do sandbox; obrigatória somente no modo pagsmile |
| `PAGSMILE_NOTIFY_URL` | URL de notificação; exemplo inválido precisa ser substituído |
| `PAGSMILE_TIMEOUT_CONEXAO_MS` | Limite de conexão; padrão 3000 ms |
| `PAGSMILE_TIMEOUT_LEITURA_MS` | Limite de leitura; padrão 10000 ms |
| `GATEWAY_BASE_URL` | Opcional, somente para o stub Juntos Se Faz |
| `GATEWAY_API_KEY` | Opcional, somente para o stub Juntos Se Faz |
| `SERVER_PORT` | Porta HTTP; padrão `8080` |

Exemplo de configuração de desenvolvimento no PowerShell, substituindo os valores:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/pagamentos?sslmode=disable'
$env:DB_USER = 'pagamentos_local'
$env:DB_PASSWORD = 'substitua_por_uma_senha_local'
$env:GATEWAY_ATIVO = 'pagsmile'
$env:PAGSMILE_APP_ID = 'substitua_pelo_app_id_do_sandbox'
$env:PAGSMILE_SECURITY_KEY = 'substitua_pela_security_key_do_sandbox'
$env:PAGSMILE_NOTIFY_URL = 'https://example.invalid/webhooks/pagsmile'
$env:SERVER_PORT = '8080'
```

Para o Supabase, copie os dados de conexão do seu projeto e adapte a URL para JDBC.
Use o banco de desenvolvimento e configure TLS com `sslmode=require`.
O exemplo com TLS desativado destina-se exclusivamente ao PostgreSQL na própria máquina.
Não coloque usuário ou senha dentro da URL, para reduzir exposição acidental em mensagens de conexão.

O Hibernate valida o esquema; apenas o Flyway cria ou altera tabelas.
As datas usam `Instant`, UTC e `TIMESTAMPTZ`.

- V1 cria `cliente`, `pagamento` e `transacao_pagamento`, com restrições e índices.
- V2 insere um cliente de demonstração **desativado**, com um marcador de hash de 64 zeros.
- V3 adiciona `prepay_id_gateway` e `url_checkout` sem alterar as migrações anteriores.
- V4 permite `simulado` na restrição `ck_pagamento_gateway`.
- Não existe uma chave de demonstração pronta para autenticar.
- Não altere migrações já aplicadas; faça mudanças posteriores por novas migrações.

### Gerar a chave do cliente local

A chave do cliente é diferente da credencial do gateway.
Use uma chave aleatória com pelo menos 32 bytes de entropia; a autenticação armazena somente seu SHA-256 hexadecimal.
O filtro aceita chaves entre 32 e 512 caracteres, sem alterar ou remover espaços do valor recebido.
SHA-256 é adequado aqui para tokens aleatórios; não use senhas humanas como chaves.

O exemplo abaixo gera a chave em memória e mostra somente o hash para cadastro:

```powershell
$bytesChave = New-Object byte[] 32
$geradorChave = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$geradorChave.GetBytes($bytesChave)
$geradorChave.Dispose()
$env:CLIENTE_API_KEY = [Convert]::ToBase64String($bytesChave)
$calculadorHash = [System.Security.Cryptography.SHA256]::Create()
$hashBytes = $calculadorHash.ComputeHash([Text.Encoding]::UTF8.GetBytes($env:CLIENTE_API_KEY))
$calculadorHash.Dispose()
$hashChaveApi = -join ($hashBytes | ForEach-Object { $_.ToString('x2') })
$hashChaveApi
```

No editor SQL do banco **de desenvolvimento**, substitua o marcador pelo hash gerado:

```sql
UPDATE cliente
SET hash_chave_api = '<HASH_SHA256_GERADO_LOCALMENTE>', ativo = TRUE
WHERE id = 'f617b675-8a13-4778-a267-f669910c2ac6';
```

Guarde a chave original em um gerenciador de segredos para reutilizá-la após fechar o terminal.
Não a envie em URL nem a coloque em arquivos versionados.
O cliente demonstrativo deve continuar desativado em qualquer ambiente publicado.

## Integração escolhida e fluxo de pagamento

A integração padrão é a Pagsmile, via
[checkout hospedado](https://docs.pagsmile.com/reference/payin/checkout-page/general).
A autenticação externa usa Basic com Base64 de `app_id:security_key`; a API local continua usando `X-API-Key`.
A aplicação interrompe a inicialização se as credenciais estiverem vazias quando `GATEWAY_ATIVO=pagsmile`.
O Juntos Se Faz continua disponível somente como stub ao selecionar `GATEWAY_ATIVO=juntossefaz`.

Para obter credenciais, siga as instruções da
[documentação do Merchant Dashboard](https://docs.pagsmile.com/reference/e-com-platform):
o acesso ao dashboard passa pelo time comercial da Pagsmile; depois, crie um App e abra **Config**.
Não utilize credenciais públicas da documentação no projeto.

Fluxo:

1. `POST /api/v1/pagamentos` autentica o cliente e verifica a idempotência.
2. A Pagsmile recebe `POST /trade/create`, com o UUID do pagamento em `out_trade_no`.
3. A API salva `trade_no`, `prepay_id` e `web_url`, retornando `PENDENTE`.
4. O cliente abre `urlCheckout` para pagar no checkout hospedado.
5. `POST /api/v1/pagamentos/{id}/sincronizar` consulta
   [`/trade/query`](https://docs.pagsmile.com/reference/payin/payin-detail) usando o UUID local.
6. Uma mudança de status permitida gera uma entrada na linha do tempo.

O campo `idGateway` da resposta armazena `trade_no`.
Na interface Java, `consultarStatus` recebe o UUID local para consultar `out_trade_no`, conforme o contrato do adaptador.
A criação não recebe `trade_status` e nunca significa que o pagamento foi aprovado.

O valor aceito pela Pagsmile é de 0.01 a 999999999, enviado como string com duas casas.
Limites adicionais por método e moeda dependem do App e da documentação do provedor.
A descrição gera `content` e é truncada em até 128 caracteres para `subject`.

### Estados e sincronização

Mapeamento adotado, com base nos
[estados do provedor](https://docs.pagsmile.com/reference/payin/data/payin-status):

| Pagsmile | Estado local |
| --- | --- |
| INITIAL, PROCESSING, AUTHORIZED | PENDENTE |
| SUCCESS | APROVADO |
| REFUSED | RECUSADO |
| CANCEL, EXPIRED | CANCELADO |
| Nulo, desconhecido, REFUSE_FAILED, reembolso, disputa ou chargeback | Preserva o estado atual |

Um status desconhecido gera WARN com o nome sanitizado, sem corpo da resposta.
Internamente, `ResultadoCobranca.status` nulo significa preservar o estado existente.

```text
PENDENTE        -> APROVADO | RECUSADO | CANCELADO | ERRO_INTEGRACAO
ERRO_INTEGRACAO -> PENDENTE | APROVADO | RECUSADO | CANCELADO
APROVADO, RECUSADO, CANCELADO -> finais
```

A sincronização chama o gateway somente para pagamentos pendentes.
Estados finais e `ERRO_INTEGRACAO` são devolvidos sem consulta externa.
Erro de consulta retorna 502 e preserva o estado e o histórico.
Consultas simultâneas do mesmo pagamento usam bloqueio no banco para evitar transições duplicadas.
Um resultado sem mudança não gera transação extra; campos nulos não apagam dados de checkout já salvos.

### Idempotência e reenvio

O banco mantém a restrição única `(cliente_id, idempotency_key)`.
O bloqueio por cliente serializa criações concorrentes.
A mesma chave com corpo diferente retorna 409; valores como 49.9 e 49.90 são equivalentes.

Para pagamento sem erro, repetir o POST com a mesma chave e corpo retorna 201 com o mesmo ID e Location,
sem chamar novamente o gateway.
Após `ERRO_INTEGRACAO`, o mesmo POST registra `ERRO_INTEGRACAO -> PENDENTE` e tenta enviar novamente,
preservando o UUID e o `out_trade_no`.
Uma nova falha volta para `ERRO_INTEGRACAO`, registra a transação e retorna 502.

Se a Pagsmile retornar `duplicate-out_trade_no`, o adaptador consulta a ordem existente.
A consulta não recupera a URL do checkout; ela permanece nula se nunca tiver sido salva.
Não inventamos uma nova URL nem um identificador externo para esse caso.

São tratados erros HTTP, códigos de erro em HTTP 200, timeout, falha de conexão e respostas inválidas.
O detalhe público não inclui mensagens, corpos ou credenciais retornadas pelo provedor.
Não há repetição automática em segundo plano.

A chamada HTTP ainda acontece dentro da transação. O `noRollbackFor` da criação preserva o erro e sua transação.
Retirar o HTTP da transação e implementar reconciliação é um próximo passo.
Ao trocar o gateway ativo, use um banco de desenvolvimento isolado:
o serviço usa um único adaptador ativo e não roteia pagamentos antigos entre provedores.

`PAGSMILE_NOTIFY_URL` é enviada ao provedor, mas esta entrega não implementa o receptor de webhooks.
O endereço `example.invalid` é somente um marcador e não recebe notificações.

## Endpoints e Swagger UI

Swagger UI: `/swagger-ui.html`. Documento OpenAPI: `/v3/api-docs`.

Em **Authorize**, informe o valor original da chave do cliente.
O Swagger enviará o header `X-API-Key`.
No POST, preencha também o parâmetro `Idempotency-Key`, por exemplo `pedido-123`.
Essa chave aceita até 128 caracteres entre letras ASCII, números, ponto, sublinhado, dois-pontos e hífen.

| Método | Rota | Respostas previstas |
| --- | --- | --- |
| POST | `/api/v1/pagamentos` | 201 com Location, 400, 401, 409, 502 |
| GET | `/api/v1/pagamentos/{id}` | 200, 400, 401, 404 |
| GET | `/api/v1/pagamentos` | 200, 400, 401 |
| GET | `/api/v1/pagamentos/{id}/transacoes` | 200, 400, 401, 404 |
| POST | `/api/v1/pagamentos/{id}/sincronizar` | 200, 400, 401, 404, 502 |

Corpo de criação:

```json
{
  "valor": 49.90,
  "moeda": "BRL",
  "descricao": "Pedido 123"
}
```

A consulta de histórico aceita `status`, `dataInicio`, `dataFim`, `page` e `size`.
Datas são instantes ISO-8601, como `2026-12-04T00:00:00Z`, com limites inclusivos.
`page` começa em zero; `size` vai de 1 a 100 e tem padrão 20.
A resposta contém `conteudo`, `pagina`, `tamanho`, `totalElementos` e `totalPaginas`.
A ordenação é por criação e UUID decrescentes; a linha do tempo usa data e UUID crescentes.

Erros usam `application/problem+json` com `ProblemDetail` (formato RFC 7807).
A especificação atual desse formato é a RFC 9457.
Exemplo de erro de validação:

```json
{
  "type": "about:blank",
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Confira o corpo, os parâmetros e os headers conforme a documentação da API.",
  "instance": "/api/v1/pagamentos"
}
```

## Como rodar os testes e as verificações

Os testes de serviço usam Mockito. Os testes do adaptador usam `MockRestServiceServer` e credenciais fictícias.
A suíte `PagamentoApiMockMvcTest` inicializa o Spring, executa as migrações em PostgreSQL via Testcontainers
e simula o HTTP externo. Ela precisa de Docker disponível e é pulada automaticamente quando ele não está acessível.
Nenhum teste chama o sandbox real. O Docker é necessário somente para essa suíte de integração.

`mvn test -Dtest=PagsmileGatewayTest,SimuladoPagsmileGatewayTest,PagamentoServiceTest,HistoricoTransacoesServiceTest`
executa as suítes sem Docker.
Confira o relatório de testes pulados; um build verde sem Docker não valida a suíte MockMvc.

```powershell
mvn validate
mvn test
mvn verify
```

`mvn verify` já inclui Checkstyle, compilação, testes de serviço e SpotBugs.
Os resultados ficam em `target/`, incluindo `target/surefire-reports/`.
O filtro de exclusões do SpotBugs está vazio; o limiar inicial reporta achados de prioridade alta.
Esses comandos ainda precisam ser executados pelo responsável pelo projeto.

Cobertura escrita: checkout, autenticação externa, respostas inválidas, timeout, duplicidade, mapeamento de status,
reenvio após erro, sincronização, transações persistidas, replay idempotente e isolamento por cliente.
Os testes adicionados nesta alteração não foram executados pelo agente.

## Segurança adotada

- Autenticação por `X-API-Key`, SHA-256 da chave aleatória, comparação dos hashes e cliente ativo.
- O principal contém somente o UUID do cliente; a credencial não fica no `SecurityContext`.
- O cliente do pagamento sempre vem da autenticação, nunca do corpo enviado.
- Consultas restringem o cliente no repositório; pagamento de outro cliente retorna 404.
- API stateless, sem login por formulário, HTTP Basic ou sessão.
- CSRF desligado porque a autenticação usa header explícito, sem cookies de sessão.
- Swagger e health são públicos; health não expõe detalhes.
- Variáveis de ambiente para banco e gateway; `.env` ignorado pelo Git.
- Logs usam apenas identificadores e estados, sem chave, descrição, corpo ou credenciais.
- Mensagens externas do gateway não são copiadas para logs, histórico ou erros públicos.
- `X-Correlation-Id` é aceito se contiver até 64 letras ASCII, números, sublinhados ou hífens.
  Outros valores são substituídos por um UUID; o identificador fica no MDC e no header de resposta.

Não habilite logs de corpo, headers ou rastreamento HTTP com credenciais em ambientes compartilhados.

## Decisões e próximos passos

- TODO(gateway): conferir na documentação oficial do sandbox. Permanece nos dois métodos do Juntos Se Faz.
- TODO(local): cadastrar o hash da própria chave e ativar o cliente somente no banco de desenvolvimento.
- TODO(testes): executar todas as suítes, incluindo MockMvc com Docker, e validar a idempotência concorrente.
- TODO(revisao): executar `mvn validate`, `mvn test` e `mvn verify`; nenhum desses comandos foi executado nesta alteração.
- Implementar webhook com validação de `Pagsmile-Signature` (HMAC-SHA256) e idempotência,
  confirmando antes a origem da chave de assinatura e o contrato oficial.
- Retirar o HTTP da transação; adicionar Docker/Compose, rotação de chaves, reconciliação e deploy com HTTPS.
- O cliente do V2 permanece desativado por padrão e não existe endpoint de cadastro nesta etapa.

### Pontos não confirmados na documentação

- TODO(doc): confirmar o fuso de `timestamp`; o código usa UTC provisoriamente.
- TODO(doc): confirmar como simular aprovação e recusa no checkout hospedado do sandbox.
- TODO(doc): confirmar se a SecretKey do webhook é a mesma `security_key`.
- TODO(doc): confirmar se o App de sandbox é Global App e requer `regions`; o campo não foi inventado.
- A [documentação de códigos](https://docs.pagsmile.com/reference/payin/api-code) informa HTTP 200,
  enquanto exemplos mostram 400. A implementação aceita códigos de erro em ambos;
  a recuperação de duplicidade considera HTTP 2xx e 400.

## Uso de inteligência artificial

- Ferramentas usadas: Codex
- Em que etapas: Estrutura da arquitetura e organização do código
- O que foi gerado com apoio de IA: Estrutura da arquitetura e organização do código
- Como revisei e testei: testei pelos comandos de mvn verify, para compilar, rodar os testes unitarios e de integração. 
