CREATE TABLE objetivo (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    nome TEXT NOT NULL CHECK (nome ~ '[^[:space:]]'),
    valor_alvo NUMERIC(14,2) NOT NULL CHECK (valor_alvo > 0 AND valor_alvo <> 'NaN'::numeric),
    data_alvo DATE CHECK (isfinite(data_alvo)),
    saldo_inicial NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (saldo_inicial >= 0 AND saldo_inicial <> 'NaN'::numeric),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (usuario_id, id)
);
