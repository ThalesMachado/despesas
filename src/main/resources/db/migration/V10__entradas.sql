CREATE TABLE entrada (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    ciclo_id BIGINT NOT NULL,
    recorrencia_id BIGINT,
    -- A natureza constante impede usar uma regra do tipo oposto na FK.
    natureza_recorrencia TEXT GENERATED ALWAYS AS ('ENTRADA'::text) STORED,
    descricao TEXT NOT NULL CHECK (descricao ~ '[^[:space:]]'),
    valor_previsto NUMERIC(14,2) CHECK (valor_previsto > 0 AND valor_previsto <> 'NaN'::numeric),
    valor_realizado NUMERIC(14,2) CHECK (valor_realizado > 0 AND valor_realizado <> 'NaN'::numeric),
    data_vencimento DATE,
    data_realizacao DATE,
    estado TEXT NOT NULL DEFAULT 'PREVISTO' CHECK (estado IN ('PREVISTO', 'REALIZADO', 'CANCELADO')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, cenario_id, ciclo_id) REFERENCES ciclo (usuario_id, cenario_id, id),
    FOREIGN KEY (usuario_id, cenario_id, natureza_recorrencia, recorrencia_id)
        REFERENCES recorrencia (usuario_id, cenario_id, natureza, id),
    UNIQUE (ciclo_id, recorrencia_id),
    CHECK (
        (estado = 'REALIZADO' AND valor_realizado IS NOT NULL AND data_realizacao IS NOT NULL)
        OR (estado IN ('PREVISTO', 'CANCELADO') AND valor_previsto IS NOT NULL
            AND valor_realizado IS NULL AND data_realizacao IS NULL)
    )
);
