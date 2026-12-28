CREATE TABLE usuario (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    nome VARCHAR(100) NOT NULL CHECK (nome ~ '[^[:space:]]'),
    sobrenome VARCHAR(150),
    nome_exibicao VARCHAR(100),
    slug VARCHAR(50) UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    avatar_url TEXT CHECK (avatar_url ~* '^https://[^[:space:]]+$'),
    status VARCHAR(30) NOT NULL DEFAULT 'ATIVO' CHECK (status IN ('ATIVO', 'BLOQUEADA', 'INATIVA')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE credencial (
    usuario_id BIGINT PRIMARY KEY REFERENCES usuario (id),
    email VARCHAR(254) NOT NULL CHECK (btrim(email) <> ''),
    email_normalizado VARCHAR(254) GENERATED ALWAYS AS (lower(btrim(email) COLLATE "C")) STORED UNIQUE,
    senha_hash TEXT NOT NULL CHECK (btrim(senha_hash) <> ''),
    email_verificado_em TIMESTAMPTZ,
    ultimo_login_em TIMESTAMPTZ,
    senha_alterada_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE preferencia_usuario (
    usuario_id BIGINT PRIMARY KEY REFERENCES usuario (id),
    fuso_horario VARCHAR(100) NOT NULL DEFAULT 'America/Sao_Paulo' CHECK (btrim(fuso_horario) <> ''),
    idioma VARCHAR(10) NOT NULL DEFAULT 'pt-BR',
    moeda CHAR(3) NOT NULL DEFAULT 'BRL' CHECK (moeda = 'BRL'),
    tema VARCHAR(20) NOT NULL DEFAULT 'SYSTEM' CHECK (tema IN ('SYSTEM', 'LIGHT', 'DARK')),
    dia_inicio_semana SMALLINT NOT NULL DEFAULT 1 CHECK (dia_inicio_semana BETWEEN 1 AND 7),
    ocultar_valores BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE historico_login (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    dispositivo VARCHAR(160) NOT NULL,
    ip INET NOT NULL CHECK (masklen(ip) = CASE family(ip) WHEN 4 THEN 32 ELSE 128 END),
    login_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    fuso_horario VARCHAR(100) NOT NULL CHECK (btrim(fuso_horario) <> ''),
    origem_fuso VARCHAR(16) NOT NULL CHECK (origem_fuso IN ('DISPOSITIVO', 'CONTA'))
);

CREATE INDEX historico_login_por_usuario ON historico_login (usuario_id, login_em DESC, id DESC);

CREATE TABLE idempotencia (
    usuario_id BIGINT NOT NULL REFERENCES usuario (id),
    operacao TEXT NOT NULL CHECK (btrim(operacao) <> ''),
    chave TEXT NOT NULL CHECK (btrim(chave) <> ''),
    resumo_pedido TEXT NOT NULL,
    resultado JSONB NOT NULL,
    criado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (usuario_id, operacao, chave)
);
