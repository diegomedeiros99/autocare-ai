import json, os, sys
from datetime import datetime

dados = json.loads(sys.stdin.buffer.read().decode("utf-8"))
sessao = dados.get("session_id", "unknown")[:8]
prompt = dados.get("prompt", "").replace("\n", " ")
pasta = os.path.join(os.environ.get("CLAUDE_PROJECT_DIR", "."), "docs")
os.makedirs(pasta, exist_ok=True)
with open(os.path.join(pasta, "prompt_history.txt"), "a", encoding="utf-8") as f:
    f.write(f"{datetime.now().isoformat(timespec='seconds')} | {sessao} | {prompt}\n")
