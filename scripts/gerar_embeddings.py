import json, os
from google import genai
from google.genai import types

ARQ = "app/src/main/assets/base_tecnica.json"
# gemini-embedding-2 não aceita task_type: a tarefa vai no próprio texto.
# Documentos (busca assimétrica): "title: {titulo} | text: {conteudo}".
# A consulta do app deve usar o MESMO modelo e o formato
# "task: search result | query: {sintoma}"; os espaços do -001 e do -2 são incompatíveis.
MODELO = "gemini-embedding-2"
client = genai.Client(api_key=os.environ["GEMINI_API_KEY"])

base = json.load(open(ARQ, encoding="utf-8"))
for r in base:
    conteudo = f"{r['sintoma']}. Causas: {', '.join(r['causas'])}"
    texto = f"title: {r['sistema']} | text: {conteudo}"
    res = client.models.embed_content(
        model=MODELO, contents=texto,
        # Com o -2, dimensões < 3072 já vêm normalizadas.
        config=types.EmbedContentConfig(output_dimensionality=768))
    r["embedding"] = res.embeddings[0].values

json.dump(base, open(ARQ, "w", encoding="utf-8"), ensure_ascii=False)
print(f"{len(base)} registros vetorizados")
