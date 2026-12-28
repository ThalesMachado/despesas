-- IDs negativos reservados para a massa de teste, revertida a cada caso.
INSERT INTO usuario (id, nome) OVERRIDING SYSTEM VALUE VALUES (-1, 'A'), (-2, 'B');
INSERT INTO cenario (id, usuario_id, nome, tipo) OVERRIDING SYSTEM VALUE VALUES
    (-1, -1, 'Principal', 'PRINCIPAL'), (-2, -2, 'Principal', 'PRINCIPAL');
INSERT INTO cenario (id, usuario_id, nome, tipo, origem_id, competencia_inicial, competencia_final, copiado_em, base_inicial)
    OVERRIDING SYSTEM VALUE VALUES (-3, -1, 'Sim', 'SIMULACAO', -1, '2027-01-01', '2027-02-01', now(), '{"versao":1}');
INSERT INTO categoria (id, usuario_id, nome) OVERRIDING SYSTEM VALUE VALUES (-1, -1, 'Casa'), (-2, -2, 'Casa');
INSERT INTO cartao (id, usuario_id, nome, grupo_relatorio, dia_virada_padrao) OVERRIDING SYSTEM VALUE VALUES
    (-1, -1, 'A', 'Grupo', 28), (-2, -1, 'B', 'Grupo', 28);
INSERT INTO ciclo (id, usuario_id, cenario_id, competencia, inicio, virada) OVERRIDING SYSTEM VALUE VALUES
    (-1, -1, -1, '2027-01-01', '2026-12-28', '2027-01-28'),
    (-2, -1, -1, '2027-02-01', '2027-01-28', '2027-02-28'),
    (-3, -1, -1, '2027-03-01', '2027-02-28', '2027-03-28'),
    (-4, -1, -3, '2027-02-01', '2027-01-28', '2027-02-28'),
    (-5, -2, -2, '2027-02-01', '2027-01-28', '2027-02-28');
INSERT INTO janela_cartao (ciclo_id, cartao_id, usuario_id, cenario_id, inicio, fim_exclusivo)
    SELECT c.id, t.id, c.usuario_id, c.cenario_id, c.inicio, c.virada
    FROM ciclo c JOIN cartao t ON t.usuario_id = c.usuario_id WHERE c.id IN (-1, -2, -3);
INSERT INTO recorrencia (id, usuario_id, cenario_id, descricao, natureza, meio, categoria_id, valor_previsto, dia_vencimento, inicio)
    OVERRIDING SYSTEM VALUE VALUES
    (-1, -1, -1, 'Salário', 'ENTRADA', NULL, NULL, 1000, 5, '2027-01-01'),
    (-2, -1, -1, 'Conta', 'DESPESA', 'PIX', -1, 250, 10, '2027-01-01');
INSERT INTO provisao (id, usuario_id, ciclo_id, descricao, valor) OVERRIDING SYSTEM VALUE
    VALUES (-1, -1, -1, 'Viagem', 300);
INSERT INTO parcelamento (id, usuario_id, cenario_id, cartao_id, primeiro_ciclo_id, descricao, quantidade, valor_total, primeira_competencia)
    OVERRIDING SYSTEM VALUE VALUES (-1, -1, -1, -1, -1, 'Compra', 3, 100, '2027-01-01');
