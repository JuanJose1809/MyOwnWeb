import json, sys

ruta = json.load(sys.stdin).get("tool_input", {}).get("file_path", "").replace("\\", "/")
if "/src/test/" in "/" + ruta:
    print("Bloqueado: los tests los escribe JuanJo. Propón el cambio en el chat.", file=sys.stderr)
    sys.exit(2)
