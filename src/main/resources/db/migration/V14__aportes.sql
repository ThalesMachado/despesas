CREATE TABLE aporte (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    usuario_id BIGINT NOT NULL,
    ciclo_id BIGINT NOT NULL,
    objetivo_id BIGINT NOT NULL,
    valor NUMERIC(14,2) NOT NULL CHECK (valor > 0 AND valor <> 'NaN'::numeric),
    estado TEXT NOT NULL DEFAULT 'PLANEJADO' CHECK (estado IN ('PLANEJADO', 'CONFIRMADO', 'CANCELADO')),
    previsto_para DATE CHECK (isfinite(previsto_para)),
    confirmado_em DATE CHECK (isfinite(confirmado_em)),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    FOREIGN KEY (usuario_id, ciclo_id) REFERENCES ciclo (usuario_id, id),
    FOREIGN KEY (usuario_id, objetivo_id) REFERENCES objetivo (usuario_id, id),
    CONSTRAINT aporte_data_confirmacao CHECK ((estado = 'CONFIRMADO') = (confirmado_em IS NOT NULL))
);

CREATE INDEX aporte_por_ciclo_estado ON aporte (ciclo_id, estado);
CREATE INDEX aporte_por_objetivo_estado ON aporte (objetivo_id, estado);

-- O fechamento e a gravação do aporte disputam o mesmo bloqueio de ciclo.
CREATE FUNCTION validar_aporte() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    estado_ciclo TEXT;
    tipo_cenario TEXT;
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF OLD.estado <> 'PLANEJADO' OR
           (OLD.usuario_id, OLD.ciclo_id, OLD.objetivo_id, OLD.public_id)
           IS DISTINCT FROM (NEW.usuario_id, NEW.ciclo_id, NEW.objetivo_id, NEW.public_id) THEN
            RAISE EXCEPTION 'Aporte encerrado ou vínculo alterado' USING ERRCODE = '23514';
        END IF;
    END IF;

    SELECT c.estado, s.tipo INTO estado_ciclo, tipo_cenario
    FROM ciclo c JOIN cenario s ON s.id = c.cenario_id
    WHERE c.id = NEW.ciclo_id AND c.usuario_id = NEW.usuario_id
    FOR UPDATE OF c;

    -- As FKs rejeitam ciclos inexistentes ou pertencentes a outra conta.
    IF estado_ciclo = 'FECHADO' OR
       (NEW.estado = 'CONFIRMADO' AND (estado_ciclo <> 'ABERTO' OR tipo_cenario <> 'PRINCIPAL')) THEN
        RAISE EXCEPTION 'Ciclo ou cenário incompatível com o aporte' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER aporte_validacao BEFORE INSERT OR UPDATE ON aporte
FOR EACH ROW EXECUTE FUNCTION validar_aporte();

CREATE TRIGGER aporte_preservar_historico BEFORE DELETE ON aporte
FOR EACH ROW EXECUTE FUNCTION impedir_alteracao_historica();
