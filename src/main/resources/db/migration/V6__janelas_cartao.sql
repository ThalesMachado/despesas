-- Permite combinar igualdade de BIGINT e sobreposição de datas no mesmo índice GiST.
CREATE EXTENSION IF NOT EXISTS btree_gist WITH SCHEMA public;

CREATE TABLE janela_cartao (
    ciclo_id BIGINT NOT NULL,
    cartao_id BIGINT NOT NULL,
    usuario_id BIGINT NOT NULL,
    cenario_id BIGINT NOT NULL,
    inicio DATE NOT NULL,
    fim_exclusivo DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0,

    PRIMARY KEY (ciclo_id, cartao_id),
    FOREIGN KEY (usuario_id, cenario_id, ciclo_id) REFERENCES ciclo (usuario_id, cenario_id, id),
    FOREIGN KEY (usuario_id, cartao_id) REFERENCES cartao (usuario_id, id),
    CHECK (isfinite(inicio) AND isfinite(fim_exclusivo) AND inicio < fim_exclusivo),
    CONSTRAINT janela_cartao_sem_sobreposicao EXCLUDE USING gist (
        cenario_id WITH =,
        cartao_id WITH =,
        daterange(inicio, fim_exclusivo, '[)') WITH &&
    )
);
