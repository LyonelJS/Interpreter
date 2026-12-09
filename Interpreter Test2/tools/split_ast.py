from pathlib import Path
import re

SRC = Path(__file__).resolve().parents[1] / "src"
path = SRC / "ASTNode.java"
text = path.read_text(encoding="utf-8")

# keep imports and abstract base
header = "import java.util.List;\n\n"
base_m = re.search(r"abstract class ASTNode\s*\{[^}]+\}", text, re.S)
if not base_m:
    raise SystemExit("no base")
base = base_m.group(0)
path.write_text(header + base + "\n", encoding="utf-8")

pattern = re.compile(
    r"(^class \w+ extends ASTNode \{.*?^\})",
    re.M | re.S
)
for m in pattern.finditer(text):
    block = m.group(1).rstrip() + "\n"
    name = re.match(r"class (\w+)", block).group(1)
    if block.startswith("abstract"):
        continue
    needs_list = "List<" in block and "import java.util.List" not in block
    content = ("import java.util.List;\n\n" if needs_list else "") + block
    out = SRC / f"{name}.java"
    out.write_text(content, encoding="utf-8")
    print("wrote", name)
