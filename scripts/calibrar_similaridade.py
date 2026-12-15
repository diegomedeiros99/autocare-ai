"""Calibra LIMIAR_SIMILARIDADE (FR-017, research.md R4).

Vetoriza sintomas de teste no mesmo formato de consulta do app e mede o cosseno
contra os embeddings de app/src/main/assets/base_tecnica.json. Não altera a base.
Uso: python scripts/calibrar_similaridade.py  (precisa de GEMINI_API_KEY no ambiente)
"""
import json, math, os
from google import genai
from google.genai import types

ARQ = "app/src/main/assets/base_tecnica.json"
MODELO = "gemini-embedding-2"
client = genai.Client(api_key=os.environ["GEMINI_API_KEY"])

# Uma paráfrase por registro da base (id esperado → sintoma de teste).
DENTRO = [
    ("freios-01", "chiado agudo quando piso no freio"),
    ("freios-02", "o pedal do freio está afundando e mole"),
    ("freios-03", "o volante treme quando eu freio"),
    ("arrefecimento-01", "o marcador de temperatura do motor está subindo muito"),
    ("arrefecimento-02", "a água do radiador some e não vejo vazamento"),
    ("lubrificacao-01", "acendeu a luz do óleo no painel"),
    ("lubrificacao-02", "passou do prazo de trocar o óleo"),
    ("lubrificacao-03", "tem mancha de óleo no chão da garagem embaixo do carro"),
    ("lubrificacao-04", "troca de óleo atrasada e eu rodo muito em trânsito pesado"),
    ("lubrificacao-05", "passou do prazo de trocar o óleo do meu Onix"),
    ("motor_ignicao-01", "de manhã cedo o carro custa a pegar"),
    ("motor_ignicao-02", "o motor engasga quando eu acelero"),
    ("motor_ignicao-03", "luz da injeção acendeu no painel"),
    ("direcao_suspensao-01", "barulho de pancada na suspensão ao passar em buraco"),
    ("direcao_suspensao-02", "o carro está puxando para a direita"),
    ("eletrica_bateria-01", "o motor de partida gira bem devagar ao dar a partida"),
    ("eletrica_bateria-02", "a luz da bateria acende com o carro andando"),
]

# Temas sem registro na base: automotivos e 2 não automotivos.
FORA = [
    "o ar-condicionado não está gelando",
    "o vidro elétrico da porta travou",
    "o rádio do carro está sem som",
    "o pneu furou na estrada",
    "a trava elétrica das portas não funciona",
    "o limpador de para-brisa parou de funcionar",
    "o farol do carro está queimado",
    "a buzina não toca",
    "qual a receita de bolo de cenoura",
    "como vai estar a previsão do tempo amanhã",
]


def cosseno(a, b):
    num = sum(x * y for x, y in zip(a, b))
    return num / (math.sqrt(sum(x * x for x in a)) * math.sqrt(sum(y * y for y in b)))


def vetorizar(sintoma):
    res = client.models.embed_content(
        model=MODELO, contents=f"task: search result | query: {sintoma}",
        config=types.EmbedContentConfig(output_dimensionality=768))
    return res.embeddings[0].values


base = json.load(open(ARQ, encoding="utf-8"))


def melhor(sintoma):
    v = vetorizar(sintoma)
    return max(((r["id"], cosseno(v, r["embedding"])) for r in base), key=lambda t: t[1])


sims_dentro, sims_fora = [], []
for esperado, s in DENTRO:
    rid, sim = melhor(s)
    sims_dentro.append(sim)
    marca = "" if rid == esperado else f"  (esperado {esperado})"
    print(f"dentro | {s} | {rid} | {sim:.4f}{marca}")
for s in FORA:
    rid, sim = melhor(s)
    sims_fora.append(sim)
    print(f"fora   | {s} | {rid} | {sim:.4f}")

min_dentro, max_fora = min(sims_dentro), max(sims_fora)
print(f"\nmenor 'dentro': {min_dentro:.4f}")
print(f"maior 'fora':   {max_fora:.4f}")
if min_dentro <= max_fora:
    print("ATENÇÃO: as faixas se sobrepõem; decidir o limiar com o usuário.")
print(f"limiar sugerido (ponto médio): {(min_dentro + max_fora) / 2:.4f}")
