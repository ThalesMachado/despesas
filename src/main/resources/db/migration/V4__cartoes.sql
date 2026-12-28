CREATE TABLE cartao (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    nome TEXT NOT NULL CHECK (nome ~ '[^[:space:]]'),
    grupo_relatorio TEXT NOT NULL CHECK (grupo_relatorio ~ '[^[:space:]]'),
    dia_virada_padrao SMALLINT NOT NULL CHECK (dia_virada_padrao BETWEEN 1 AND 31),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,
    UNIQUE (usuario_id, id),
    UNIQUE (usuario_id, nome)
);
