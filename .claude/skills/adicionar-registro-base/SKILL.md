---
name: adicionar-registro-base
description: Adiciona ou altera um registro da base técnica do AutoCare (app/src/main/assets/base_tecnica.json). Use quando o usuário pedir para incluir um sintoma, um intervalo de manutenção ou uma variante por perfil ou por modelo.
---
# Adicionar registro à base técnica

1. Leia base_tecnica.json e verifique se o `grupo` já existe.
2. Crie o registro com os mesmos campos do registro freios-01.
3. Freios, direção e superaquecimento: `critico: true` e orientação sem reparo caseiro.
4. Não invente números: sem fonte, use orientação geral e "confirme no manual do veículo".
5. Rode `python scripts/gerar_embeddings.py` para recalcular os vetores.
6. Acrescente um caso de teste que recupere o novo registro.
7. Mostre o diff para revisão humana antes de concluir.
