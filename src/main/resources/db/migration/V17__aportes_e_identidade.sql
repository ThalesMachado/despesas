CREATE TRIGGER aporte_transicao_valor BEFORE UPDATE ON aporte
FOR EACH ROW WHEN (OLD.estado <> NEW.estado AND
    (OLD.valor, OLD.previsto_para) IS DISTINCT FROM (NEW.valor, NEW.previsto_para))
EXECUTE FUNCTION impedir_alteracao_historica();

CREATE TRIGGER cenario_preservar_origem BEFORE UPDATE ON cenario
FOR EACH ROW WHEN (
    (OLD.usuario_id, OLD.tipo, OLD.origem_id, OLD.competencia_inicial, OLD.competencia_final, OLD.copiado_em, OLD.base_inicial)
    IS DISTINCT FROM
    (NEW.usuario_id, NEW.tipo, NEW.origem_id, NEW.competencia_inicial, NEW.competencia_final, NEW.copiado_em, NEW.base_inicial)
)
EXECUTE FUNCTION impedir_alteracao_historica();

CREATE TRIGGER cenario_preservar_principal BEFORE DELETE ON cenario
FOR EACH ROW WHEN (OLD.tipo = 'PRINCIPAL') EXECUTE FUNCTION impedir_alteracao_historica();

CREATE FUNCTION validar_origem_simulacao() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
BEGIN
    IF EXISTS (SELECT FROM cenario WHERE id = NEW.origem_id AND tipo <> 'PRINCIPAL') THEN
        RAISE EXCEPTION 'Simulação exige origem principal' USING ERRCODE = '23514';
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER cenario_origem_principal AFTER INSERT ON cenario
FOR EACH ROW WHEN (NEW.tipo = 'SIMULACAO') EXECUTE FUNCTION validar_origem_simulacao();

DO $$
DECLARE
    tabela TEXT;
BEGIN
    FOREACH tabela IN ARRAY ARRAY['usuario','cenario','categoria','cartao','recorrencia','parcelamento',
                                 'provisao','entrada','despesa','transferencia','objetivo','aporte']
    LOOP
        EXECUTE format('CREATE TRIGGER identidade_publica BEFORE UPDATE OF public_id ON %I
            FOR EACH ROW WHEN (OLD.public_id IS DISTINCT FROM NEW.public_id)
            EXECUTE FUNCTION impedir_alteracao_historica()', tabela);
    END LOOP;
END;
$$;

DO $$
BEGIN
    IF EXISTS (SELECT FROM cenario s JOIN cenario origem ON s.origem_id = origem.id
               WHERE origem.tipo <> 'PRINCIPAL') THEN
        RAISE EXCEPTION 'Reconciliar simulações com origem inválida antes da V17';
    END IF;
END;
$$;

CREATE TRIGGER aporte_iniciar_planejado BEFORE INSERT ON aporte
FOR EACH ROW WHEN (NEW.estado <> 'PLANEJADO')
EXECUTE FUNCTION impedir_alteracao_historica();
