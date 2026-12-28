CREATE TABLE transferencia (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    origem_id BIGINT NOT NULL,
    destino_id BIGINT NOT NULL,
    valor NUMERIC(14,2) NOT NULL CHECK (valor > 0 AND valor <> 'NaN'::numeric),
    estado TEXT NOT NULL DEFAULT 'ATIVO' CHECK (estado IN ('ATIVO', 'CANCELADO')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, cenario_id, origem_id) REFERENCES ciclo (usuario_id, cenario_id, id),
    FOREIGN KEY (usuario_id, cenario_id, destino_id) REFERENCES ciclo (usuario_id, cenario_id, id),
    CHECK (origem_id <> destino_id)
);

CREATE INDEX transferencia_por_origem ON transferencia (origem_id);
CREATE INDEX transferencia_por_destino ON transferencia (destino_id);
