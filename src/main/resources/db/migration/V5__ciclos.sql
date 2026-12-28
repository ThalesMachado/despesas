CREATE TABLE ciclo (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    competencia DATE NOT NULL,
    inicio DATE NOT NULL,
    virada DATE NOT NULL,
    cota_total NUMERIC(14,2) NOT NULL DEFAULT 0,
    estado TEXT NOT NULL DEFAULT 'PLANEJADO' CHECK (estado IN ('PLANEJADO', 'ABERTO', 'FECHADO')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, cenario_id) REFERENCES cenario (usuario_id, id),
    UNIQUE (usuario_id, id),
    UNIQUE (usuario_id, cenario_id, id),
    UNIQUE (cenario_id, competencia),
    CHECK (competencia BETWEEN DATE '0001-01-01' AND DATE '9999-12-01' AND EXTRACT(DAY FROM competencia) = 1),
    CHECK (isfinite(inicio) AND isfinite(virada) AND inicio < virada),
    CHECK (cota_total >= 0 AND cota_total <> 'NaN'::numeric)
);

CREATE TABLE evento_ciclo (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    ciclo_id BIGINT NOT NULL,
    estado_anterior TEXT NOT NULL,
    estado_novo TEXT NOT NULL,
    motivo TEXT NOT NULL CHECK (motivo ~ '[^[:space:]]'),
    ocorrido_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (usuario_id, ciclo_id) REFERENCES ciclo (usuario_id, id),
    CONSTRAINT evento_ciclo_transicao CHECK (
        (estado_anterior, estado_novo) IN (
            ('PLANEJADO', 'ABERTO'),
            ('ABERTO', 'FECHADO'),
            ('FECHADO', 'ABERTO')
        )
    )
);

CREATE INDEX evento_ciclo_historico ON evento_ciclo (ciclo_id, ocorrido_em DESC, id DESC);

CREATE FUNCTION impedir_alteracao_historica() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Alteração histórica inválida em %', TG_TABLE_NAME
        USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER ciclo_identidade_imutavel
BEFORE UPDATE ON ciclo
FOR EACH ROW WHEN (
    (OLD.usuario_id, OLD.cenario_id, OLD.competencia)
    IS DISTINCT FROM (NEW.usuario_id, NEW.cenario_id, NEW.competencia)
)
EXECUTE FUNCTION impedir_alteracao_historica();

CREATE TRIGGER evento_ciclo_imutavel
BEFORE UPDATE OR DELETE ON evento_ciclo
FOR EACH ROW EXECUTE FUNCTION impedir_alteracao_historica();
