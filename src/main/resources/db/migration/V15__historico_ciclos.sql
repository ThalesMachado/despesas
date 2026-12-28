-- A única operação de transição é inserir um evento. As duas escritas são atômicas.
CREATE FUNCTION aplicar_evento_ciclo() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    atual TEXT;
    tipo_cenario TEXT;
BEGIN
    SELECT c.estado, s.tipo INTO atual, tipo_cenario
    FROM ciclo c JOIN cenario s ON s.id = c.cenario_id
    WHERE c.id = NEW.ciclo_id AND c.usuario_id = NEW.usuario_id
    FOR UPDATE OF c;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Ciclo inexistente para o titular' USING ERRCODE = '23503';
    END IF;
    IF atual <> NEW.estado_anterior THEN
        RAISE EXCEPTION 'Estado anterior divergente' USING ERRCODE = '23514';
    END IF;
    IF NEW.estado_novo = 'FECHADO' AND tipo_cenario = 'PRINCIPAL'
        AND EXISTS (SELECT FROM aporte WHERE ciclo_id = NEW.ciclo_id AND estado = 'PLANEJADO') THEN
        RAISE EXCEPTION 'Há aportes pendentes' USING ERRCODE = '23514';
    END IF;
    UPDATE ciclo SET estado = NEW.estado_novo, updated_at = clock_timestamp(), version = version + 1
    WHERE id = NEW.ciclo_id;
    RETURN NEW;
END;
$$;

CREATE TRIGGER evento_aplicar AFTER INSERT ON evento_ciclo
FOR EACH ROW EXECUTE FUNCTION aplicar_evento_ciclo();

CREATE FUNCTION proteger_ciclo() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.estado <> 'PLANEJADO' THEN
            RAISE EXCEPTION 'Ciclo deve iniciar planejado' USING ERRCODE = '23514';
        END IF;
    ELSIF OLD.estado <> NEW.estado THEN
        IF pg_trigger_depth() = 1 THEN
            RAISE EXCEPTION 'Transição exige evento' USING ERRCODE = '23514';
        END IF;
    ELSIF OLD.estado = 'FECHADO' THEN
        RAISE EXCEPTION 'Reabra o ciclo antes de alterar' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER ciclo_estado BEFORE INSERT OR UPDATE ON ciclo
FOR EACH ROW EXECUTE FUNCTION proteger_ciclo();

-- Verificar os dois lados de transferências e os vínculos antigos em reatribuições.
CREATE FUNCTION proteger_movimento() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    anterior BIGINT[];
    proximo BIGINT[];
    item RECORD;
BEGIN
    IF TG_TABLE_NAME = 'transferencia' THEN
        anterior := ARRAY[OLD.origem_id, OLD.destino_id];
        proximo := ARRAY[NEW.origem_id, NEW.destino_id];
    ELSIF TG_TABLE_NAME = 'parcelamento' THEN
        anterior := ARRAY[OLD.primeiro_ciclo_id];
        proximo := ARRAY[NEW.primeiro_ciclo_id];
    ELSE
        anterior := ARRAY[OLD.ciclo_id];
        proximo := ARRAY[NEW.ciclo_id];
    END IF;

    FOR item IN SELECT c.id, c.estado, s.tipo FROM ciclo c JOIN cenario s ON s.id = c.cenario_id
        WHERE c.id = ANY(anterior || proximo) ORDER BY c.id FOR UPDATE OF c
    LOOP
        IF item.estado = 'FECHADO' THEN
            RAISE EXCEPTION 'Movimento em ciclo fechado' USING ERRCODE = '23514';
        END IF;
        IF TG_TABLE_NAME IN ('entrada', 'despesa') AND item.id = ANY(proximo) THEN
            IF NEW.estado = 'REALIZADO' AND (item.estado <> 'ABERTO' OR item.tipo <> 'PRINCIPAL') THEN
                RAISE EXCEPTION 'Realização exige principal aberto' USING ERRCODE = '23514';
            END IF;
        END IF;
    END LOOP;
    RETURN NULL;
END;
$$;

DO $$
DECLARE
    tabela TEXT;
BEGIN
    FOREACH tabela IN ARRAY ARRAY['entrada','despesa','transferencia','provisao','parcelamento','janela_cartao']
    LOOP
        EXECUTE format('CREATE TRIGGER movimento_ciclo AFTER INSERT OR UPDATE OR DELETE ON %I
                        FOR EACH ROW EXECUTE FUNCTION proteger_movimento()', tabela);
    END LOOP;
END;
$$;

-- Não reescrever silenciosamente saldos que já foram encerrados.
DO $$
BEGIN
    IF EXISTS (
        SELECT FROM ciclo c JOIN cenario s ON c.cenario_id = s.id
        JOIN aporte a ON a.ciclo_id = c.id
        WHERE c.estado = 'FECHADO' AND s.tipo = 'PRINCIPAL' AND a.estado = 'PLANEJADO'
    ) OR EXISTS (
        SELECT FROM ciclo c JOIN cenario s ON c.cenario_id = s.id
        WHERE (c.estado = 'PLANEJADO' OR s.tipo = 'SIMULACAO') AND (
            EXISTS (SELECT FROM entrada WHERE ciclo_id = c.id AND estado = 'REALIZADO')
            OR EXISTS (SELECT FROM despesa WHERE ciclo_id = c.id AND estado = 'REALIZADO')
        )
    ) THEN
        RAISE EXCEPTION 'Reconciliar aportes ou realizações incompatíveis antes da V15';
    END IF;
END;
$$;
