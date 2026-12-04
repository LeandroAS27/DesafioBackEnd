-- Cliente de exemplo desativado: nenhum segredo de demonstração autentica por padrão.
-- O hash de zeros é um marcador sem chave correspondente conhecida, não uma credencial utilizável.
-- Gere uma chave aleatória com 32 bytes e calcule SHA-256 dos bytes UTF-8, sem quebra de linha.
-- Há um exemplo em PowerShell no README. Somente no banco local, atualize hash_chave_api e ativo.
-- Não edite esta migração depois de aplicada e não versione a chave original nem seu arquivo .env.
-- TODO(local): cadastrar o hash da própria chave e ativar o cliente somente no banco de desenvolvimento.

INSERT INTO cliente (id, nome, email, hash_chave_api, ativo)
VALUES (
    'f617b675-8a13-4778-a267-f669910c2ac6',
    'Cliente de exemplo local',
    'cliente@example.invalid',
    '0000000000000000000000000000000000000000000000000000000000000000',
    FALSE
);
