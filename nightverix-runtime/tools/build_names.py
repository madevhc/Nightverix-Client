"""Genera src/main/resources/nightverix/names/<versión>.tsv a partir de tablas públicas.

Uso: python build_names.py <carpeta> <versión>...

La carpeta debe tener, por cada versión:
- <versión>.tiny  de https://github.com/FabricMC/intermediary (mappings/)
- <versión>.tsrg  de https://github.com/MinecraftForge/MCPConfig (joined.tsrg), solo hasta 1.20.4
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT.parent / "src/main/resources/nightverix/names"


def number(version):
    return tuple(int(part) for part in version.split("."))


def read_tiny(path):
    classes, members = {}, {}
    for line in path.read_text(encoding="utf-8").splitlines()[1:]:
        kind, *parts = line.split("\t")
        if kind == "CLASS":
            classes[parts[1].replace("/", ".")] = parts[0].replace("/", ".")
        elif kind in ("FIELD", "METHOD"):
            owner, descriptor, obf, name = parts
            members.setdefault(name, []).append((owner.replace("/", "."), obf, descriptor))
    return classes, members


def read_tsrg(path):
    names, owner = {}, None
    if not path.is_file():
        return names
    for line in path.read_text(encoding="utf-8").splitlines()[1:]:
        if line.startswith("\t\t"):
            continue
        parts = line.split()
        if not line.startswith("\t"):
            owner = parts[0].replace("/", ".")
        elif parts[1].startswith("("):
            names[owner, parts[0], parts[1]] = parts[2]
        else:
            names[owner, parts[0], None] = parts[1]
    return names


def mojang_name(options, version):
    chosen = None
    for option in options.split("|"):
        name, _, since = option.partition("@")
        if not since or number(version) >= number(since):
            chosen = name
    return chosen


def build(folder, version):
    classes, members = read_tiny(folder / f"{version}.tiny")
    srg = read_tsrg(folder / f"{version}.tsrg")
    rows, missing = ["# clave\tmojang\tobf\tintermediary\tsrg\tdescriptor obf"], []
    owners = {}
    for line in (ROOT / "names.tsv").read_text(encoding="utf-8").splitlines():
        if line.startswith("#"):
            continue
        key, mojang, candidates = line.split("\t")
        mojang = mojang_name(mojang, version)
        if "." not in key:
            inter = next((c for c in candidates.split("|") if c in classes), None)
            if inter is None and not mojang.startswith("com.mojang."):
                missing.append(key)
                continue
            obf = classes.get(inter, mojang)
            owners[key] = obf
            rows.append("\t".join((key, mojang, obf, inter or mojang, mojang)))
            continue
        inter = next((c for c in candidates.split("|") if c in members), None)
        if inter is None:
            if candidates != mojang:
                missing.append(key)
                continue
            owner = owners.get(key.split(".")[0])
            srg_name = next((name for (holder, member, _), name in srg.items()
                             if holder == owner and member == mojang), mojang)
            rows.append("\t".join((key, mojang, mojang, mojang, srg_name)))
            continue
        is_method = not inter.startswith("field_")
        found = [m for m in members[inter] if m[2].startswith("(") == is_method]
        owner, obf, descriptor = next((m for m in found if m[0] == owners.get(key.split(".")[0])), found[0])
        srg_name = srg.get((owner, obf, descriptor if is_method else None), mojang if not srg else None)
        if srg_name is None:
            raise SystemExit(f"{version}: {key} no está en la tabla SRG")
        rows.append("\t".join((key, mojang, obf, inter, srg_name, descriptor if is_method else "")))
    OUTPUT.mkdir(parents=True, exist_ok=True)
    (OUTPUT / f"{version}.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    print(f"{version}: {len(rows) - 1} nombres; no existen: {' '.join(missing) or 'ninguno'}")


if __name__ == "__main__":
    for requested in sys.argv[2:]:
        build(Path(sys.argv[1]), requested)
