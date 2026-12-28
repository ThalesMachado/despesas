CREATE TABLE recorrencia (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    categoria_id BIGINT,
    cartao_id BIGINT,
    descricao TEXT NOT NULL CHECK (descricao ~ '[^[:space:]]'),
    natureza TEXT NOT NULL CHECK (natureza IN ('ENTRADA', 'DESPESA')),
    meio TEXT CHECK (meio IN ('CREDITO', 'PIX', 'DEBITO', 'OUTRO')),
    valor_previsto NUMERIC(14,2) NOT NULL CHECK (valor_previsto > 0 AND valor_previsto <> 'NaN'::numeric),
    frequencia TEXT NOT NULL DEFAULT 'MENSAL' CHECK (frequencia = 'MENSAL'),
    dia_vencimento SMALLINT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    inicio DATE NOT NULL CHECK (isfinite(inicio) AND EXTRACT(DAY FROM inicio) = 1),
    fim DATE CHECK (isfinite(fim) AND EXTRACT(DAY FROM fim) = 1 AND fim >= inicio),
    ativa BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, cenario_id) REFERENCES cenario (usuario_id, id),
    FOREIGN KEY (usuario_id, categoria_id) REFERENCES categoria (usuario_id, id),
    FOREIGN KEY (usuario_id, cartao_id) REFERENCES cartao (usuario_id, id),
    UNIQUE (usuario_id, cenario_id, natureza, id),
    CHECK (
        (natureza = 'ENTRADA' AND meio IS NULL AND categoria_id IS NULL AND cartao_id IS NULL)
        OR (natureza = 'DESPESA' AND meio IS NOT NULL AND categoria_id IS NOT NULL
            AND (meio = 'CREDITO') = (cartao_id IS NOT NULL))
    )
);

CREATE TRIGGER recorrencia_natureza_imutavel
BEFORE UPDATE OF natureza ON recorrencia
FOR EACH ROW WHEN (OLD.natureza IS DISTINCT FROM NEW.natureza)
EXECUTE FUNCTION impedir_alteracao_historica();
