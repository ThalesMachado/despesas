CREATE TABLE despesa (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    ciclo_id BIGINT NOT NULL,
    recorrencia_id BIGINT,
    -- A natureza constante impede usar uma regra do tipo oposto na FK.
    natureza_recorrencia TEXT GENERATED ALWAYS AS ('DESPESA'::text) STORED,
    descricao TEXT NOT NULL CHECK (descricao ~ '[^[:space:]]'),
    valor_previsto NUMERIC(14,2) CHECK (valor_previsto > 0 AND valor_previsto <> 'NaN'::numeric),
    valor_realizado NUMERIC(14,2) CHECK (valor_realizado > 0 AND valor_realizado <> 'NaN'::numeric),
    data_vencimento DATE,
    data_realizacao DATE,
    estado TEXT NOT NULL DEFAULT 'PREVISTO' CHECK (estado IN ('PREVISTO', 'REALIZADO', 'CANCELADO')),
    categoria_id BIGINT NOT NULL,
    cartao_id BIGINT,
    parcelamento_id BIGINT,
    numero_parcela INTEGER CHECK (numero_parcela > 0),
    provisao_id BIGINT,
    data_compra DATE,
    motivo_ajuste TEXT CHECK (motivo_ajuste ~ '[^[:space:]]'),
    meio TEXT NOT NULL CHECK (meio IN ('CREDITO', 'PIX', 'DEBITO', 'OUTRO')),
    origem TEXT NOT NULL CHECK (origem IN ('BASE', 'NOVA', 'PARCELA')),
    semanal BOOLEAN NOT NULL DEFAULT false,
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
    ),
    FOREIGN KEY (usuario_id, categoria_id) REFERENCES categoria (usuario_id, id),
    FOREIGN KEY (ciclo_id, cartao_id) REFERENCES janela_cartao (ciclo_id, cartao_id),
    FOREIGN KEY (ciclo_id, provisao_id) REFERENCES provisao (ciclo_id, id),
    FOREIGN KEY (usuario_id, cenario_id, cartao_id, parcelamento_id)
        REFERENCES parcelamento (usuario_id, cenario_id, cartao_id, id),
    UNIQUE (parcelamento_id, numero_parcela),
    UNIQUE (parcelamento_id, ciclo_id),
    CHECK ((meio = 'CREDITO') = (cartao_id IS NOT NULL)),
    CHECK (recorrencia_id IS NULL OR origem = 'BASE'),
    CHECK (NOT semanal OR provisao_id IS NULL),
    CHECK (data_compra IS NOT NULL OR (NOT semanal AND origem <> 'NOVA')),
    CHECK (
        (origem = 'PARCELA' AND meio = 'CREDITO' AND parcelamento_id IS NOT NULL AND numero_parcela IS NOT NULL)
        OR (origem <> 'PARCELA' AND parcelamento_id IS NULL AND numero_parcela IS NULL)
    )
);

CREATE INDEX despesa_por_data ON despesa (ciclo_id, data_compra);
CREATE INDEX despesa_por_cartao ON despesa (ciclo_id, cartao_id);
CREATE INDEX despesa_por_categoria ON despesa (ciclo_id, categoria_id);
CREATE INDEX despesa_por_provisao ON despesa (ciclo_id, provisao_id) WHERE provisao_id IS NOT NULL;
