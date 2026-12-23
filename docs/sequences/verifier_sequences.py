"""Vérifie que les diagrammes de séquence décrivent le code livré.

Chaque ligne de vie doit être une classe du code et chaque appel (flèche pleine)
une méthode qui existe dans la classe appelée. Usage : python3 docs/sequences/verifier_sequences.py
"""
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ICI = pathlib.Path(__file__).parent
CODE = ICI.parents[1] / "src/main/java"
sources = {f.stem: f.read_text(encoding="utf-8") for f in CODE.rglob("*.java")}
# Méthodes héritées de JpaRepository, absentes du texte des dépôts
HERITEES = {"save", "findById"}

erreurs, appels = [], 0
for fichier in sorted(ICI.glob("*.drawio")):
    cellules = {c.get("id"): c for c in ET.parse(fichier).iter("mxCell")}
    for c in cellules.values():
        style, texte = c.get("style") or "", c.get("value") or ""
        if "umlLifeline" in style and "umlActor" not in style and texte.lstrip(":") not in sources:
            erreurs.append(f"{fichier.name} : la classe {texte} n'existe pas")
        if "endArrow=block" not in style:
            continue
        appels += 1
        classe = cellules[c.get("target")].get("value").lstrip(":")
        methode = texte.split("(")[0].strip()
        for m in re.split(r"\(\) ou ", methode):
            m = m.split("(")[0]
            existe = re.search(rf"\b{re.escape(m)}\(", sources.get(classe, ""))
            if not existe and not (classe.endswith("Repository") and m in HERITEES):
                erreurs.append(f"{fichier.name} : {classe}.{m}() n'existe pas")

print("\n".join(erreurs) or f"OK : {appels} appels vérifiés dans le code")
sys.exit(bool(erreurs))
