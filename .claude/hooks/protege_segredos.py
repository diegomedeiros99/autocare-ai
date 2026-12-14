import json, sys

dados = json.load(sys.stdin)
entrada = dados.get("tool_input", {})
alvo = json.dumps(entrada)
if "local.properties" in alvo or ".env" in alvo:
    print("Bloqueado pelo hook: arquivo com chave de API.", file=sys.stderr)
    sys.exit(2)
sys.exit(0)
