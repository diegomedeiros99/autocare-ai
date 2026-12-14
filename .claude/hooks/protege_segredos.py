import json, sys

dados = json.loads(sys.stdin.buffer.read().decode("utf-8"))
entrada = dados.get("tool_input", {})
alvo = json.dumps(entrada)
if "local.prop" in alvo or ".env" in alvo:
    print("Bloqueado pelo hook: arquivo com chave de API.", file=sys.stderr)
    sys.exit(2)
sys.exit(0)
