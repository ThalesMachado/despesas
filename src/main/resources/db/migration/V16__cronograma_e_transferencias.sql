CREATE FUNCTION validar_destino_transferencia() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF EXISTS (SELECT FROM ciclo a JOIN ciclo b ON b.id = NEW.destino_id
               WHERE a.id = NEW.origem_id AND b.competencia <= a.competencia) THEN
        RAISE EXCEPTION 'Destino precisa ser posterior à origem' USING ERRCODE = '23514';
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER transferencia_ordem AFTER INSERT OR UPDATE ON transferencia
FOR EACH ROW EXECUTE FUNCTION validar_destino_transferencia();

-- Validar o conjunto no commit, depois de gerar todas as parcelas.
CREATE FUNCTION conferir_cronograma(chave BIGINT) RETURNS void
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    p parcelamento%ROWTYPE;
    primeira INTEGER;
    ultima INTEGER;
    centavos BIGINT;
    base INTEGER;
    contexto RECORD;
BEGIN
    SELECT * INTO p FROM parcelamento WHERE id = chave FOR UPDATE;
    IF NOT FOUND THEN RETURN; END IF;
    SELECT s.*, c.competencia INTO contexto
    FROM cenario s JOIN ciclo c ON c.id = p.primeiro_ciclo_id WHERE s.id = p.cenario_id;
    base := EXTRACT(YEAR FROM p.primeira_competencia)::int * 12 + EXTRACT(MONTH FROM p.primeira_competencia)::int;
    primeira := 1;
    ultima := p.quantidade;
    IF contexto.tipo = 'SIMULACAO' THEN
        primeira := greatest(1, EXTRACT(YEAR FROM contexto.competencia_inicial)::int * 12
            + EXTRACT(MONTH FROM contexto.competencia_inicial)::int - base + 1);
        ultima := least(ultima, EXTRACT(YEAR FROM contexto.competencia_final)::int * 12
            + EXTRACT(MONTH FROM contexto.competencia_final)::int - base + 1);
    END IF;
    centavos := (p.valor_total * 100)::bigint;
    IF primeira > ultima OR primeira <> p.primeira_parcela_incluida
       OR (SELECT count(*) FROM despesa WHERE parcelamento_id = chave) <> ultima - primeira + 1
       OR EXISTS (
           SELECT FROM despesa d JOIN ciclo c ON c.id = d.ciclo_id
           WHERE d.parcelamento_id = chave AND (
               d.numero_parcela NOT BETWEEN primeira AND ultima
               OR (d.numero_parcela = primeira AND d.ciclo_id <> p.primeiro_ciclo_id)
               OR EXTRACT(YEAR FROM c.competencia) * 12 + EXTRACT(MONTH FROM c.competencia)
                   <> base + d.numero_parcela::bigint - 1
               OR coalesce(d.valor_previsto, d.valor_realizado) * 100 <>
                   centavos / p.quantidade + CASE WHEN d.numero_parcela <= centavos % p.quantidade THEN 1 ELSE 0 END
               OR (p.estado = 'CANCELADO') <> (d.estado = 'CANCELADO')
           )
       ) THEN
        RAISE EXCEPTION 'Cronograma de parcelas inconsistente' USING ERRCODE = '23514';
    END IF;
END;
$$;

CREATE FUNCTION validar_cronograma() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF TG_TABLE_NAME = 'parcelamento' THEN
        PERFORM conferir_cronograma(NEW.id);
    ELSE
        IF OLD.parcelamento_id IS NOT NULL THEN
            PERFORM conferir_cronograma(OLD.parcelamento_id);
        END IF;
        IF NEW.parcelamento_id IS NOT NULL AND NEW.parcelamento_id IS DISTINCT FROM OLD.parcelamento_id THEN
            PERFORM conferir_cronograma(NEW.parcelamento_id);
        END IF;
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER cronograma_compra AFTER INSERT OR UPDATE ON parcelamento
DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION validar_cronograma();

CREATE CONSTRAINT TRIGGER cronograma_despesa AFTER INSERT OR UPDATE OR DELETE ON despesa
DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
EXECUTE FUNCTION validar_cronograma();

DO $$
BEGIN
    IF EXISTS (
        SELECT FROM transferencia t
        JOIN ciclo a ON a.id = t.origem_id JOIN ciclo b ON b.id = t.destino_id
        WHERE b.competencia <= a.competencia
    ) THEN
        RAISE EXCEPTION 'Reconciliar transferências em ordem inversa antes da V16';
    END IF;
    PERFORM conferir_cronograma(id) FROM parcelamento;
END;
$$;

-- A previsão de parcelas realizadas é histórica, mesmo se o ciclo for reaberto.
CREATE TRIGGER parcela_realizada_preservar BEFORE UPDATE ON despesa
FOR EACH ROW WHEN (OLD.parcelamento_id IS NOT NULL AND OLD.estado = 'REALIZADO' AND
    (OLD.parcelamento_id, OLD.numero_parcela, OLD.ciclo_id, OLD.valor_previsto, OLD.valor_realizado, OLD.estado)
    IS DISTINCT FROM
    (NEW.parcelamento_id, NEW.numero_parcela, NEW.ciclo_id, NEW.valor_previsto, NEW.valor_realizado, NEW.estado))
EXECUTE FUNCTION impedir_alteracao_historica();

CREATE TRIGGER parcela_realizada_nao_excluir BEFORE DELETE ON despesa
FOR EACH ROW WHEN (OLD.parcelamento_id IS NOT NULL AND OLD.estado = 'REALIZADO')
EXECUTE FUNCTION impedir_alteracao_historica();
