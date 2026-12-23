"""Genera las tablas de nombres de las versiones antiguas (1.12.2 y anteriores).

Uso: python build_legacy_names.py <carpeta> <versión>...

La carpeta debe tener <versión>.srg o <versión>.tsrg, según el formato en que se publicó cada una:
- 1.7.10 y 1.8.9: joined.srg de https://github.com/ModCoderPack/MCPMappingsArchive (mcp/<versión>)
- 1.12.2: joined.tsrg de https://github.com/MinecraftForge/MCPConfig
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT.parent / "src/main/resources/nightverix/names"


def read_srg(path):
    classes, members = {}, {}
    for line in path.read_text(encoding="utf-8").splitlines():
        kind, *parts = line.split()
        if kind == "CL:":
            classes[parts[1]] = parts[0]
        elif kind == "FD:":
            owner, name = parts[1].rsplit("/", 1)
            members[owner, name] = (parts[0].rsplit("/", 1)[1], "")
        elif kind == "MD:":
            owner, name = parts[2].rsplit("/", 1)
            members[owner, name] = (parts[0].rsplit("/", 1)[1], parts[1])
    return classes, members


def read_tsrg(path):
    classes, members, owner = {}, {}, None
    for line in path.read_text(encoding="utf-8").splitlines():
        parts = line.split()
        if not line.startswith("\t"):
            classes[parts[1]], owner = parts[0], parts[1]
        elif len(parts) == 3:
            members[owner, parts[2]] = (parts[0], parts[1])
        else:
            members[owner, parts[1]] = (parts[0], "")
    return classes, members


def build(folder, version):
    srg = folder / f"{version}.srg"
    classes, members = read_srg(srg) if srg.is_file() else read_tsrg(folder / f"{version}.tsrg")
    rows, missing, owners = ["# clave\tmcp\tobf\t-\tsrg\tdescriptor obf"], [], {}
    for line in (ROOT / "names_legacy.tsv").read_text(encoding="utf-8").splitlines():
        if line.startswith("#"):
            continue
        key, options = line.split("\t")
        if "." not in key:
            name = next((option for option in options.split("|") if option in classes), None)
            if name is None:
                missing.append(key)
                continue
            owners[key] = name
            readable = name.replace("/", ".")
            rows.append("\t".join((key, readable, classes[name].replace("/", "."), "", readable)))
            continue
        owner, readable = key.split(".")
        name = next((option for option in options.split("|") if (owners.get(owner), option) in members), None)
        if name is None:
            missing.append(key)
            continue
        obf, descriptor = members[owners[owner], name]
        rows.append("\t".join((key, readable, obf, "", name, descriptor)))
    OUTPUT.mkdir(parents=True, exist_ok=True)
    (OUTPUT / f"{version}.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    print(f"{version}: {len(rows) - 1} nombres; no existen: {' '.join(missing) or 'ninguno'}")


if __name__ == "__main__":
    for requested in sys.argv[2:]:
        build(Path(sys.argv[1]), requested)
