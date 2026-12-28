CREATE TABLE provisao (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    ciclo_id BIGINT NOT NULL,
    descricao TEXT NOT NULL CHECK (descricao ~ '[^[:space:]]'),
    valor NUMERIC(14,2) NOT NULL CHECK (valor > 0 AND valor <> 'NaN'::numeric),
    estado TEXT NOT NULL DEFAULT 'ATIVO' CHECK (estado IN ('ATIVO', 'CANCELADO')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, ciclo_id) REFERENCES ciclo (usuario_id, id),
    UNIQUE (ciclo_id, id)
);
