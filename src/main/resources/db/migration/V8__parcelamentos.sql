CREATE TABLE parcelamento (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    cartao_id BIGINT NOT NULL,
    primeiro_ciclo_id BIGINT NOT NULL,
    descricao TEXT NOT NULL CHECK (descricao ~ '[^[:space:]]'),
    quantidade INTEGER NOT NULL CHECK (quantidade > 0),
    valor_total NUMERIC(14,2) NOT NULL CHECK (valor_total > 0 AND valor_total <> 'NaN'::numeric),
    primeira_competencia DATE NOT NULL CHECK (isfinite(primeira_competencia) AND EXTRACT(DAY FROM primeira_competencia) = 1),
    primeira_parcela_incluida INTEGER NOT NULL DEFAULT 1,
    estado TEXT NOT NULL DEFAULT 'ATIVO' CHECK (estado IN ('ATIVO', 'CANCELADO')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, cenario_id, primeiro_ciclo_id) REFERENCES ciclo (usuario_id, cenario_id, id),
    FOREIGN KEY (usuario_id, cartao_id) REFERENCES cartao (usuario_id, id),
    UNIQUE (usuario_id, cenario_id, cartao_id, id),
    CHECK (primeira_parcela_incluida BETWEEN 1 AND quantidade),
    CHECK (valor_total * 100 >= quantidade)
);
