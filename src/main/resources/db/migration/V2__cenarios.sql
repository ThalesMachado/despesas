CREATE TABLE cenario (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    nome TEXT NOT NULL CHECK (nome ~ '[^[:space:]]'),
    tipo TEXT NOT NULL CHECK (tipo IN ('PRINCIPAL', 'SIMULACAO')),
    origem_id BIGINT,
    competencia_inicial DATE,
    competencia_final DATE,
    copiado_em TIMESTAMPTZ,
    base_inicial JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    UNIQUE (usuario_id, id),
    UNIQUE (usuario_id, nome),
    CONSTRAINT cenario_origem_mesmo_titular FOREIGN KEY (usuario_id, origem_id)
        REFERENCES cenario (usuario_id, id),
    CONSTRAINT cenario_origem_distinta CHECK (origem_id <> id),
    CONSTRAINT cenario_campos_copia CHECK (
        (tipo = 'PRINCIPAL' AND origem_id IS NULL AND competencia_inicial IS NULL
            AND competencia_final IS NULL AND copiado_em IS NULL AND base_inicial IS NULL)
        OR
        (tipo = 'SIMULACAO' AND origem_id IS NOT NULL AND competencia_inicial IS NOT NULL
            AND competencia_final IS NOT NULL AND copiado_em IS NOT NULL AND base_inicial IS NOT NULL)
    ),
    CONSTRAINT cenario_intervalo CHECK (
        competencia_inicial <= competencia_final
        AND EXTRACT(DAY FROM competencia_inicial) = 1
        AND EXTRACT(DAY FROM competencia_final) = 1
    ),
    CONSTRAINT cenario_base_versionada CHECK (
        base_inicial IS NULL OR (
            jsonb_typeof(base_inicial) = 'object'
            AND base_inicial ? 'versao'
            AND jsonb_typeof(base_inicial -> 'versao') = 'number'
            AND base_inicial ->> 'versao' ~ '^[1-9][0-9]*$'
        )
    )
);

CREATE UNIQUE INDEX cenario_principal_por_usuario ON cenario (usuario_id) WHERE tipo = 'PRINCIPAL';
