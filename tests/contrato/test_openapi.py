"""Verifica o contrato publicado sem depender da futura API HTTP."""
import re
import unittest
from pathlib import Path

import yaml
from openapi_schema_validator import OAS31Validator
from openapi_spec_validator import validate

DOCS = Path(__file__).resolve().parents[2] / "docs"
SPEC = yaml.safe_load((DOCS / "openapi.yaml").read_text(encoding="utf-8"))
SCHEMAS = SPEC["components"]["schemas"]
UUID = SCHEMAS["Identificador"]["example"]
ROOT = OAS31Validator(SPEC)


def aceita(nome, dados):
    return ROOT.evolve(schema=SCHEMAS[nome]).is_valid(dados)


class Contrato(unittest.TestCase):
    def test_especificacao_e_exemplos(self):
        validate(SPEC)
        for nome, schema in SCHEMAS.items():
            if "example" in schema:
                with self.subTest(nome=nome):
                    self.assertTrue(aceita(nome, schema["example"]))

    def test_matriz_autenticacao_e_idempotencia(self):
        texto = (DOCS / "autenticacao.md").read_text(encoding="utf-8")
        esperadas = set()
        for metodos, rota in re.findall(r"^\| ([A-Z, ]+) \| `([^`]+)`", texto, re.M):
            grupo = re.search(r"{([^}]*,[^}]*)}", rota)
            for opcao in grupo[1].split(",") if grupo else [""]:
                caminho = rota.replace(grupo[0], opcao) if grupo else rota
                for metodo in metodos.split(", "):
                    esperadas.add((metodo, caminho))
                    if caminho.startswith("/ciclos") or caminho == "/recorrencias":
                        esperadas.add((metodo, "/cenarios/{cenarioPublicId}" + caminho))

        encontradas = set()
        self.assertTrue(esperadas)
        for caminho, item in SPEC["paths"].items():
            for metodo, op in item.items():
                if metodo == "parameters":
                    continue
                encontradas.add((metodo.upper(), caminho))
                login = caminho == "/auth/login" and metodo == "post"
                self.assertEqual(op.get("security", SPEC["security"]), [] if login else [{"bearerAuth": []}])
                chave = any(p.get("$ref", "").endswith("/Idempotencia") for p in op.get("parameters", []))
                self.assertEqual(chave, metodo == "post" and not login)
        self.assertEqual(encontradas, esperadas)

    def test_valores_nulos_e_realizacao(self):
        for nome in ["CriarEntrada", "CriarDespesa"]:
            dados = {"descricao": "Teste"}
            if nome == "CriarDespesa":
                dados.update(meio="PIX", origem="BASE", categoriaPublicId=UUID)
            with self.subTest(nome=nome):
                self.assertFalse(aceita(nome, dict(dados, valorPrevisto=None)))
                self.assertFalse(aceita(nome, dict(dados, valorRealizado=None, dataRealizacao=None)))
                self.assertTrue(aceita(nome, dict(dados, valorPrevisto="1.00")))
                self.assertTrue(aceita(nome, dict(dados, valorRealizado="1.00", dataRealizacao="2027-01-12")))

    def test_recorrencia_por_natureza(self):
        regra = dict(natureza="ENTRADA", descricao="Teste", valorPrevisto="1.00", diaVencimento=1, inicio="2027-01")
        self.assertTrue(aceita("CriarRecorrencia", regra))
        self.assertFalse(aceita("CriarRecorrencia", dict(regra, meio="PIX")))
        regra.update(natureza="DESPESA")
        self.assertFalse(aceita("CriarRecorrencia", regra))
        regra.update(categoriaPublicId=UUID, meio="CREDITO")
        self.assertFalse(aceita("CriarRecorrencia", regra))
        regra.update(cartaoPublicId=UUID)
        self.assertTrue(aceita("CriarRecorrencia", regra))
        self.assertFalse(aceita("CriarRecorrencia", dict(regra, meio="PIX")))

    def test_limites_e_totais(self):
        self.assertFalse(aceita("CriarCategoria", {"nome": "  "}))
        self.assertFalse(aceita("EditarPreferencias", {"version": 0, "idioma": "x" * 11}))
        self.assertFalse(aceita("EditarPreferencias", {"version": 0, "fusoHorario": "x" * 101}))
        self.assertFalse(aceita("Competencia", "2027-13"))
        self.assertFalse(aceita("Positivo", "1000000000000.00"))
        self.assertTrue(aceita("TotalNaoNegativo", "1000000000000.00"))

    def test_confirmacao_nao_edita_valor(self):
        dados = {"version": 1, "confirmadoEm": "2027-01-12"}
        self.assertTrue(aceita("ConfirmarAporte", dados))
        self.assertFalse(aceita("ConfirmarAporte", dict(dados, valor="10.00")))
        self.assertTrue(aceita("EditarAporte", {"version": 1, "valor": "10.00"}))
        self.assertFalse(aceita("EditarAporte", {"version": 1, "objetivoPublicId": UUID}))
