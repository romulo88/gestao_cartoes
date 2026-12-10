-- Administração de usuários e prazo de acesso (plano anual por Pix, liberado à mão).
--
-- admin:        vê o menu Administração e usa /api/admin/** (ligado à mão no banco, só na
--               conta do dono - o e-mail não fica no código).
-- bloqueado_em: preenchido = não entra (login 403, token 401); nada é apagado.
-- acesso_ate:   último dia com acesso (inclusive). NULL = sem prazo - é como ficam todas as
--               contas que já existem. Conta nova ganha 15 dias grátis (AuthService.cadastrar).
ALTER TABLE usuarios
    ADD COLUMN admin        BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN bloqueado_em TIMESTAMP,
    ADD COLUMN acesso_ate   DATE;
