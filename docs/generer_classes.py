"""Génère les diagrammes de classes B2 à partir du code Java livré.

En phase 2, les classes étaient décrites à la main dans ce fichier. En phase 3, elles sont lues dans
src/main/java : le diagramme ne peut donc plus s'écarter du code. Seules les relations sont écrites ici.
Usage : python3 docs/generer_classes.py, puis plantuml -tpng docs/B2-*.puml
"""
import pathlib
import re

DOCS = pathlib.Path(__file__).parent
CODE = DOCS.parent / "src/main/java/ca/umontreal/boussole"

COMPOSANTS = {
    "web": "Contrôleurs REST", "planification": "Service de planification", "demandes": "Service des demandes",
    "catalogue": "Catalogue de l'offre", "profil": "Service de profil", "regles": "Moteur de règles",
    "echeances": "Gestionnaire des échéances", "planifium": "Adaptateur Planifium", "cache": "Cache des sources",
    "synchro": "Adaptateur Synchro (relevé)", "calendrier": "Adaptateur Calendrier", "notification": "Notificateur",
    "depots": "Dépôts", "commun": "Types communs", "config": "Configuration", "demo": "Démonstration",
}
HORS_DIAGRAMME = {"GestionErreurs", "ConfigurationWeb", "Texte", "TexteLibre"}


def separer(params):
    """Découpe des paramètres sans couper Map<String, Cours>."""
    morceaux, courant, niveau = [], "", 0
    for c in params:
        niveau += (c in "<(") - (c in ">)")
        if c == "," and niveau == 0:
            morceaux.append(courant)
            courant = ""
        else:
            courant += c
    return [m.strip() for m in morceaux + [courant] if m.strip()]


def param(p):
    p = re.sub(r"@\w+(\([^)]*\))?\s*", "", p)
    type_, nom = p.rsplit(" ", 1)
    return f"{nom} : {type_}"


def lire(fichier):
    texte = fichier.read_text(encoding="utf-8")
    code = re.sub(r"/\*.*?\*/|//[^\n]*", "", texte, flags=re.S)
    nom = fichier.stem
    m = re.search(r"public (?:final |sealed )?(class|record|interface|enum) " + nom + r"|^(class) " + nom, code, re.M)
    genre = m.group(1) or m.group(2)
    corps, methodes = [], []
    if genre == "record":
        entete = re.search(r"record " + nom + r"\s*\((.*?)\)\s*(?:implements [\w<>, ]+)?\{", code, re.S).group(1)
        corps = ["- " + param(" ".join(p.split())) for p in separer(entete)]
    elif genre == "enum":
        corps = re.findall(r"\b[A-Z][A-Z_]+\b", code[code.index("{"):].split(";")[0].split("}")[0])
    else:
        corps = [f"- {n} : {t}" for t, n in re.findall(
            r"^    private (?:final |volatile )*(?!static)([\w<>, .]+?) (\w+)(?: =[^;]*)?;", code, re.M) if n != "version"]
    motif = r"^    (?! )(?:(?:public|default) )?(static )?(?!return|new|throw|private|protected|record|sealed|final)([\w<>,. ?\[\]]+?) (\w+)\(([^{;]*?)\)(?: throws \w+)?\s*[{;]"
    for statique, retour, n, params in re.findall(motif, code, re.M | re.S):
        if n == nom or any(" " not in p for p in separer(params)) or (re.match(r"get[A-Z]|is[A-Z]", n) and not params and n != "getCreditsAcquis"):
            continue
        arguments = ", ".join(param(" ".join(p.split())) for p in separer(params))
        ligne = f"+ {'{static} ' if statique else ''}{n}({arguments}) : {retour.strip()}"
        if ligne not in methodes:
            methodes.append(ligne)
    stereotype = ("persistant BD" if "@Entity" in code and nom != "ReponseEnCache" else
                  "copie datée BD" if nom == "ReponseEnCache" else
                  "service" if re.search(r"^@(Service|Component)", code, re.M) and "Adapter" not in nom else
                  "adaptateur" if "Adapter" in nom else None)
    return fichier.parent.name, genre, stereotype, corps, methodes


CLASSES = {f.stem: lire(f) for f in sorted(CODE.rglob("*.java"))
           if f.stem not in HORS_DIAGRAMME and f.parent != CODE and not f.stem.endswith("Exception")}

ENTETE = """@startuml {nom}
skinparam defaultFontName DejaVu Sans
skinparam classAttributeIconSize 0
skinparam shadowing false
skinparam packageStyle rectangle
skinparam linetype polyline
skinparam nodesep 35
skinparam ranksep 45
skinparam class {{
  BackgroundColor #FFFFFF
  BorderColor #2F4F6F
  BackgroundColor<<persistant BD>> #DDEFD9
  BackgroundColor<<copie datée BD>> #FFF1C9
  BackgroundColor<<service>> #E3ECF7
  BackgroundColor<<adaptateur>> #F3E1F2
}}
hide empty members
title {titre}
"""
LEGENDE = """legend right
  <back:#DDEFD9> «persistant BD» </back> conservé (PostgreSQL)
  <back:#FFF1C9> «copie datée BD» </back> copie brute d'une réponse de Planifium (PostgreSQL)
  <back:#E3ECF7> «service» </back> / <back:#F3E1F2> «adaptateur» </back> logique, non conservée
  Sans couleur : objets de calcul ou de présentation, non conservés
  Généré depuis src/main/java. Chaque cadre nomme le composant B1.
endlegend
@enduml
"""


def dessiner(nom, titre, noms, relations, notes="", horizontal=False):
    lignes = [ENTETE.format(nom=nom, titre=titre) + ("left to right direction\n" if horizontal else "")]
    for paquet in dict.fromkeys(CLASSES[n][0] for n in noms):
        lignes.append(f'package "{COMPOSANTS[paquet]}" {{')
        for n in noms:
            p, genre, stereotype, corps, meths = CLASSES[n]
            if p != paquet:
                continue
            mot = {"record": "class", "interface": "interface", "enum": "enum", "class": "class"}[genre]
            lignes.append(f"  {mot} {n}{f' <<{stereotype}>>' if stereotype else ''} {{")
            lignes += ["    " + c for c in corps] + (["    --"] if corps and meths else [])
            lignes += ["    " + m for m in meths]
            lignes.append("  }")
        lignes.append("}")
    for a, b in re.findall(r"^(\w+) .*? (\w+)(?: :.*)?$", relations, re.M):
        assert a in noms and b in noms, f"{nom} : relation vers une classe absente ({a}, {b})"
    (DOCS / f"{nom}.puml").write_text("\n".join(lignes) + relations + notes + LEGENDE, encoding="utf-8")


PRINCIPALE = ["ProfilEtudiant", "Programme", "Bloc", "Cours", "Section", "OffreEncadree", "PlanDeSession",
              "ElementPlan", "PlanificationService", "DemandeService", "Demande", "MoteurRegles",
              "ContexteVerification", "Regle", "Verdict", "SourceCatalogue", "PlanifiumAdapter"]
dessiner("B2-classes-vue-principale", "B2 · Diagramme de classes : vue principale (phase 3)", PRINCIPALE, """
ProfilEtudiant "1" -- "0..*" PlanDeSession : planifie >
ProfilEtudiant "0..*" ..> "1" Programme : programmeId >
ProfilEtudiant "1" -- "0..*" Demande : envoie >
Programme "1" *-- "1..*" Bloc : par segments
Cours "1" *-- "0..*" Section
PlanDeSession "1" *-- "0..*" ElementPlan
ElementPlan "0..*" ..> "0..1" Cours : sigle, crédits copiés >
ElementPlan "0..*" ..> "0..1" OffreEncadree : offreId >
Demande "0..*" ..> "1" OffreEncadree : offreId >
PlanificationService --> MoteurRegles : fait vérifier >
PlanificationService ..> PlanDeSession : modifie >
DemandeService --> MoteurRegles : fait vérifier >
DemandeService ..> Demande : modifie >
MoteurRegles "1" o-- "1..*" Regle : applique >
Regle ..> ContexteVerification : lit >
Regle ..> Verdict : produit >
Regle ..> SourceCatalogue : 2 règles délèguent >
SourceCatalogue <|.. PlanifiumAdapter
PlanifiumAdapter ..> Cours : traduit >
PlanifiumAdapter ..> Programme : traduit >
""")

MODELE = [n for n, (p, g, s, _, _) in CLASSES.items()
          if p in ("catalogue", "planification", "demandes", "profil", "echeances", "cache", "notification")
          and not n.endswith("Service") and n not in ("CacheSources", "Notificateur", "GestionnaireEcheances", "FiltreOffre",
                                                      "ResultatRecherche", "ResultatPlanification", "ResultatDemande",
                                                      "ProgressionBloc", "IndicateurDisponibilite")]
dessiner("B2-classes-annexe-a-modele", "B2 · Modèle complet (phase 3)", MODELE, """
ProfilEtudiant "1" *-- "0..*" CoursReussi
ProfilEtudiant --> Provenance
ProfilEtudiant "1" -- "0..*" PlanDeSession
ProfilEtudiant "1" -- "0..*" Demande
ProfilEtudiant "1" -- "0..*" Repere
Programme "1" *-- "1..*" Segment
Programme "1" *-- "0..*" Parcours
Segment "1" *-- "1..*" Bloc
Bloc --> TypeBloc
Cours "1" *-- "0..*" Section
Cours "1" *-- "0..1" Exigence
Cours --> StatutAnalyse
Cours --> Saison
Section "1" *-- "0..*" Rencontre
OffreEncadree --> TypeOffre
OffreEncadree --> EtatOffre
Repere --> StatutRepere
PlanDeSession "1" *-- "0..*" ElementPlan
PlanDeSession --> StatutPlan
ElementPlan --> EtatElement
ElementPlan "0..*" ..> "0..1" OffreEncadree
ElementPlan "0..*" ..> "0..1" Cours
Demande "0..*" ..> "1" OffreEncadree
Demande "1" *-- "1..*" EvenementDemande
EvenementDemande --> EtatDemande
Entente "0..1" ..> "1" Demande
Entente --> EtatEntente
Echeance --> TypeEcheance
""", """note bottom of Exigence
  Interface scellée (Composite). Types imbriqués :
  ExigenceCours, ExigenceCredits, ExigenceManuelle,
  ExigenceToutes, ExigenceUneParmi, ExigenceAuMoins
end note
""")

REGLES = [n for n in CLASSES if n.startswith("Regle") and n != "Regle"]
SERVICES = ["ControleurOffre", "ControleurPlan", "ControleurProfil", "ControleurDemandes", "ControleurContexte",
            "PlanificationService", "DemandeService", "CatalogueService", "ProfilService", "GestionnaireEcheances",
            "MoteurRegles", "ContexteVerification", "Operation", "Regle", *REGLES, "Verdict", "StatutVerdict",
            "SourceCatalogue", "PlanifiumAdapter", "LecteurPlanifium", "ClientPlanifium", "ClientPlanifiumHttp",
            "CacheSources", "SourceDossier", "ReleveFichierAdapter", "CalendrierAdapter", "Notificateur",
            "PlanRepository", "DemandeRepository", "EntenteRepository", "OffreRepository", "RepereRepository",
            "ProfilRepository", "EcheanceRepository", "ReponseEnCacheRepository", "NotificationRepository"]
dessiner("B2-classes-annexe-b-services", "B2 · Services, règles, adaptateurs et dépôts (phase 3)", SERVICES, """
ControleurPlan --> PlanificationService
ControleurDemandes --> DemandeService
ControleurOffre --> CatalogueService
ControleurProfil --> ProfilService
ControleurContexte --> GestionnaireEcheances
PlanificationService --> MoteurRegles
PlanificationService --> CatalogueService
PlanificationService --> ProfilService
PlanificationService --> PlanRepository
DemandeService --> MoteurRegles
DemandeService --> ProfilService
DemandeService --> DemandeRepository
DemandeService --> EntenteRepository
DemandeService --> OffreRepository
DemandeService --> PlanRepository
DemandeService --> Notificateur
CatalogueService --> SourceCatalogue
CatalogueService --> DemandeService
CatalogueService --> OffreRepository
CatalogueService --> RepereRepository
ProfilService --> SourceDossier
ProfilService --> SourceCatalogue
ProfilService --> ProfilRepository
GestionnaireEcheances --> DemandeService
GestionnaireEcheances --> CalendrierAdapter
GestionnaireEcheances --> SourceCatalogue
GestionnaireEcheances --> Notificateur
GestionnaireEcheances --> EcheanceRepository
MoteurRegles "1" o-- "1..*" Regle
Regle ..> ContexteVerification
Regle ..> Verdict
Regle ..> Operation
Verdict --> StatutVerdict
""" + "".join(f"Regle <|.. {r}\n" for r in REGLES) + """RegleEligibilite --> SourceCatalogue
RegleConflitHoraire --> SourceCatalogue
RegleEcheance --> EcheanceRepository
SourceCatalogue <|.. PlanifiumAdapter
PlanifiumAdapter --> CacheSources
PlanifiumAdapter --> ClientPlanifium
PlanifiumAdapter --> LecteurPlanifium
ClientPlanifium <|.. ClientPlanifiumHttp
CacheSources --> ReponseEnCacheRepository
SourceDossier <|.. ReleveFichierAdapter
Notificateur --> NotificationRepository
""", horizontal=True)

montrees = set(PRINCIPALE) | set(MODELE) | set(SERVICES)
print(f"OK : {len(montrees)} classes dessinées sur {len(CLASSES)} lues dans le code")
print("Non dessinées :", ", ".join(sorted(set(CLASSES) - montrees)))
