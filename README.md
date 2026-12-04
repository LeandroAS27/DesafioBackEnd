# API de pagamentos

Scaffolding do desafio técnico de Desenvolvedor Back-end Júnior.
O objetivo é oferecer uma API simples de pagamentos, isolada por cliente e preparada para integrar um gateway.
Esta entrega deve ser revisada antes da integração HTTP real ou de qualquer publicação.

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
3. Execute `mvn spring-boot:run`. O Flyway aplicará V1 e V2 no banco configurado.
4. Cadastre o hash da sua chave no cliente de exemplo, conforme as instruções de segurança.
5. Acesse `http://localhost:8080/swagger-ui.html` e autentique em **Authorize**.
6. Consulte `http://localhost:8080/actuator/health`.

O projeto não inclui Maven Wrapper, Docker, Compose ou automações de deploy nesta etapa.

## Banco e variáveis de ambiente

Use `.env.example` como referência. Um arquivo `.env` não é carregado automaticamente pelo Spring Boot ou Maven.
Configure as variáveis no ambiente do processo ou na configuração de execução da IDE, sem versionar os valores.

| Variável | Uso |
| --- | --- |
| `DB_URL` | URL JDBC do PostgreSQL |
| `DB_USER` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `GATEWAY_ATIVO` | `juntossefaz` ou `pagsmile`; padrão `juntossefaz` |
| `GATEWAY_BASE_URL` | URL do sandbox obtida na documentação oficial |
| `GATEWAY_API_KEY` | Credencial do sandbox obtida com o provedor |
| `SERVER_PORT` | Porta HTTP; padrão `8080` |

Exemplo de configuração de desenvolvimento no PowerShell, substituindo os valores:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/pagamentos?sslmode=disable'
$env:DB_USER = 'pagamentos_local'
$env:DB_PASSWORD = 'substitua_por_uma_senha_local'
$env:GATEWAY_ATIVO = 'juntossefaz'
$env:GATEWAY_BASE_URL = 'https://sandbox.example.invalid'
$env:GATEWAY_API_KEY = 'substitua_pela_credencial_do_sandbox'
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

O gateway inicial é o Juntos Se Faz, selecionado por `GATEWAY_ATIVO=juntossefaz`.
A URL e a credencial são injetadas por ambiente e o `RestClient` fica preparado no adaptador.
A autenticação HTTP do provedor ainda não foi definida.

**O stub local não realiza HTTP, não gera identificador externo e não confirma uma cobrança.**
A criação permanece em `PENDENTE`; consultas externas ainda lançam `FalhaIntegracaoGatewayException`.
Com `GATEWAY_ATIVO=pagsmile`, a criação também lança essa exceção: o segundo adaptador é só um esqueleto.
Um valor de gateway desconhecido impede o início da aplicação por ausência de uma implementação.

Fluxo inicial:

1. Autenticar o cliente pelo header `X-API-Key`.
2. Bloquear a linha do cliente durante a criação e verificar `Idempotency-Key`.
3. Persistir o pagamento e a entrada inicial da linha do tempo, de status anterior nulo para `PENDENTE`.
4. Chamar o contrato `PaymentGateway`.
5. Aplicar o novo estado, quando diferente, e registrar a transação.
6. Em falha de integração, persistir `ERRO_INTEGRACAO`, registrar a transação e responder 502.

A política de estados desta base permite somente:

```text
PENDENTE -> APROVADO
PENDENTE -> RECUSADO
PENDENTE -> CANCELADO
PENDENTE -> ERRO_INTEGRACAO
```

Os demais estados são finais nesta etapa. Alterações diretas para o mesmo estado também são inválidas;
o serviço ignora resultados sem mudança antes de chamar o método de domínio.
Uma resposta ainda pendente não cria uma transação extra, pois não houve mudança.

A persistência do erro depende de `@Transactional(noRollbackFor = FalhaIntegracaoGatewayException.class)`.
Os testes unitários verificam a mudança e o registro solicitado ao repositório; não comprovam o commit real.

A restrição única `(cliente_id, idempotency_key)` também existe no banco.
A mesma chave com o mesmo valor, moeda e descrição devolve o mesmo pagamento sem chamar o gateway novamente.
Valores decimais numericamente iguais, como 49.9 e 49.90, são equivalentes.
Outro corpo com a mesma chave retorna 409. O replay retorna 201 e a mesma `Location`.
Após um 502, repita o mesmo POST com a mesma chave e corpo para obter o pagamento em `ERRO_INTEGRACAO`.
Não há reenvio automático da cobrança após falha.

O bloqueio por cliente é uma escolha simples para este scaffolding; ele serializa todas as criações desse cliente.
Quando existir HTTP real, a duração da transação e a reconciliação de resultados incertos precisam ser revistas.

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

Os testes desta etapa usam somente Mockito e não precisam de banco nem credenciais.
Não há testes que inicializam o contexto Spring.

```powershell
mvn validate
mvn test
mvn verify
```

`mvn verify` já inclui Checkstyle, compilação, testes de serviço e SpotBugs.
Os resultados ficam em `target/`, incluindo `target/surefire-reports/`.
O filtro de exclusões do SpotBugs está vazio; o limiar inicial reporta achados de prioridade alta.
Esses comandos ainda precisam ser executados pelo responsável pelo projeto.

Cobertura prevista: aprovação, erro de gateway com transação, replay idempotente, conflito de corpo,
transição inválida, filtros combinados e restrição de consultas ao cliente autenticado.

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

- TODO(gateway): conferir na documentação oficial do sandbox.
  Existem quatro pontos nos adaptadores: criar e consultar no Juntos Se Faz e no Pagsmile.
  Confirmar rotas, autenticação, formatos, estados, limites de tempo e idempotência externa antes de implementar HTTP.
- TODO(local): cadastrar o hash da própria chave e ativar o cliente somente no banco de desenvolvimento.
- TODO(testes): validar com PostgreSQL real o commit do erro, as migrações, a concorrência e o isolamento por cliente.
- TODO(revisao): executar as verificações descritas neste README e revisar a base antes da próxima etapa.
- Depois da revisão: Docker/Compose, webhooks com assinatura validada e idempotência, reconciliação de estados,
  deploy com HTTPS e segredos do ambiente, rotação de chaves e conclusão do segundo gateway.
- O cliente do V2 permanece desativado por padrão e não existe endpoint para cadastrar clientes nesta etapa.

## Uso de inteligência artificial

- Ferramentas usadas: Codex
- Em que etapas: Estrutura da arquitetura e organização do código
- O que foi gerado com apoio de IA: Estrutura da arquitetura e organização do código
- Como revisei e testei: testei pelos comandos de mvn verify, para compilar, rodar os testes unitarios e de integração. 
