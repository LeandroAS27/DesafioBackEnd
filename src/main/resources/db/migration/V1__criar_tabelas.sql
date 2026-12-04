CREATE TABLE cliente (
    id UUID PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    hash_chave_api VARCHAR(64) NOT NULL UNIQUE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_cliente_hash CHECK (hash_chave_api ~ '^[0-9a-f]{64}$')
);

CREATE TABLE pagamento (
    id UUID PRIMARY KEY,
    cliente_id UUID NOT NULL REFERENCES cliente(id),
    valor NUMERIC(19, 2) NOT NULL CHECK (valor > 0),
    moeda VARCHAR(3) NOT NULL CHECK (moeda ~ '^[A-Z]{3}$'),
    descricao VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL,
    id_gateway VARCHAR(255),
    gateway_utilizado VARCHAR(30) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_pagamento_cliente_idempotencia UNIQUE (cliente_id, idempotency_key),
    CONSTRAINT ck_pagamento_status CHECK (
        status IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'CANCELADO', 'ERRO_INTEGRACAO')
    ),
    CONSTRAINT ck_pagamento_gateway CHECK (gateway_utilizado IN ('juntossefaz', 'pagsmile'))
);

CREATE INDEX idx_pagamento_cliente_status_criado ON pagamento (cliente_id, status, criado_em);
CREATE INDEX idx_pagamento_cliente_criado ON pagamento (cliente_id, criado_em);

CREATE TABLE transacao_pagamento (
    id UUID PRIMARY KEY,
    pagamento_id UUID NOT NULL REFERENCES pagamento(id),
    status_anterior VARCHAR(30),
    novo_status VARCHAR(30) NOT NULL,
    data TIMESTAMPTZ NOT NULL,
    mensagem VARCHAR(255) NOT NULL,
    CONSTRAINT ck_transacao_status_anterior CHECK (
        status_anterior IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'CANCELADO', 'ERRO_INTEGRACAO')
    ),
    CONSTRAINT ck_transacao_novo_status CHECK (
        novo_status IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'CANCELADO', 'ERRO_INTEGRACAO')
    )
);

CREATE INDEX idx_transacao_pagamento_data ON transacao_pagamento (pagamento_id, data, id);
