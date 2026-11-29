-- Atualiza a restrição de bancos criados antes das devoluções.
-- Um único ALTER TABLE substitui a restrição de forma atômica e preserva as linhas.
ALTER TABLE movimentacoes
    DROP CONSTRAINT IF EXISTS movimentacoes_tipo_check,
    ADD CONSTRAINT movimentacoes_tipo_check CHECK (tipo IN ('ENTRADA', 'SAIDA', 'DEVOLUCAO'));
