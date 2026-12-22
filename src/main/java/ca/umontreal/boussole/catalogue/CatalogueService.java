package ca.umontreal.boussole.catalogue;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.CodeSession;
import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.Role;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.depots.OffreRepository;
import ca.umontreal.boussole.depots.RepereRepository;
import ca.umontreal.boussole.planifium.PlanifiumAdapter;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;
import ca.umontreal.boussole.profil.ProfilEtudiant;

/** Offre unifiée : cours de Planifium, offres encadrées et activités de Boussole, repères partagés. */
@Service
@Transactional(noRollbackFor = SourceIndisponibleException.class)
public class CatalogueService {

    private final SourceCatalogue source;
    private final OffreRepository offres;
    private final RepereRepository reperes;
    private final DemandeService demandes;
    private final Clock horloge;

    public CatalogueService(SourceCatalogue source, OffreRepository offres, RepereRepository reperes,
                            DemandeService demandes, Clock horloge) {
        this.source = source;
        this.offres = offres;
        this.reperes = reperes;
        this.demandes = demandes;
        this.horloge = horloge;
    }

    /** Une panne de Planifium ne cache pas les offres de Boussole : elle devient un avertissement. */
    public ResultatRecherche rechercher(FiltreOffre filtre, ProfilEtudiant profil) {
        CodeSession.lire(filtre.session());
        List<OffreEncadree> trouvees = offres.findByEtatOrderByTitre(EtatOffre.PUBLIEE).stream()
                .filter(o -> filtre.types().isEmpty() || filtre.types().contains(o.getType()))
                .filter(o -> o.getSession().equals(filtre.session()))
                .filter(o -> contient(o.getDomaine(), filtre.domaine()))
                .filter(o -> contient(o.getTitre() + " " + o.getDomaine() + " " + o.getResponsableNom(), filtre.texte()))
                .filter(o -> !filtre.admissiblesSeulement() || (profil != null && o.estAdmissible(profil)))
                .toList();
        if (!filtre.avecCours() || estVide(filtre.texte())) {
            return new ResultatRecherche(List.of(), trouvees, null,
                    trouvees.isEmpty() && !filtre.avecCours() ? "Aucune offre ne correspond à ces filtres." : null);
        }
        if (filtre.texte().trim().length() < 2) {
            throw new RequeteInvalideException("Écrivez au moins deux caractères.");
        }
        try {
            List<Cours> cours = source.rechercherCours(filtre.texte(), filtre.session());
            LocalDateTime date = cours.stream().map(Cours::recupereLe).min(LocalDateTime::compareTo).orElse(null);
            String avertissement = null;
            if (cours.isEmpty()) {
                avertissement = "Aucun cours ne correspond à « " + filtre.texte().trim() + " ». Vérifiez le sigle ou le titre.";
            } else if (cours.stream().anyMatch(Cours::copieDeSecours)) {
                avertissement = "Planifium ne répond pas : données du " + date.toLocalDate() + ".";
            }
            return new ResultatRecherche(cours, trouvees, date, avertissement);
        } catch (SourceIndisponibleException panne) {
            return new ResultatRecherche(List.of(), trouvees, null,
                    "Planifium ne répond pas et aucune copie de cette recherche n'existe. Réessayez plus tard.");
        }
    }

    public Cours cours(String texte, String session) {
        CodeSession.lire(session);
        String sigle = PlanifiumAdapter.normaliserSigle(texte);
        if (!PlanifiumAdapter.estSigleComplet(sigle)) {
            throw new RequeteInvalideException("« " + texte + " » n'est pas un sigle de cours. Exemple attendu : IFT2255.");
        }
        return source.chercherCours(List.of(sigle), session).stream()
                .filter(c -> c.sigle().equals(sigle)).findFirst()
                .orElseThrow(() -> new IntrouvableException("Cours introuvable : " + sigle + ". Vérifiez le sigle."));
    }

    /** Cours déjà dans un plan. Un cours sans copie disponible reste présent, marqué non vérifiable. */
    public Map<String, Cours> coursDuPlan(List<String> sigles, String session) {
        Map<String, Cours> resultat = new LinkedHashMap<>();
        if (!sigles.isEmpty()) {
            try {
                source.chercherCours(sigles, session).forEach(c -> resultat.put(c.sigle(), c));
            } catch (SourceIndisponibleException panne) {
                // Aucune copie : les cours manquants sont complétés ci-dessous.
            }
        }
        sigles.forEach(s -> resultat.computeIfAbsent(s, Cours::nonVerifiable));
        return resultat;
    }

    /** null si la structure du programme est indisponible : le rattachement devient non vérifiable. */
    public Programme programme(String id) {
        try {
            return source.lireProgramme(id);
        } catch (SourceIndisponibleException | IntrouvableException e) {
            return null;
        }
    }

    public List<OffreEncadree> offresDe(Appelant appelant) {
        appelant.exiger(Role.ENCADRANT);
        return offres.findByResponsableId(appelant.id());
    }

    /** Une offre de l'UdeM est publiée tout de suite ; celle d'une organisation externe attend le conseil. */
    public OffreEncadree publierOffre(Appelant auteur, OffreEncadree offre) {
        OffreEncadree cible = chargerModifiable(auteur, offre);
        cible.changerEtat(cible.isOrganisationExterne() ? EtatOffre.EN_VALIDATION : EtatOffre.PUBLIEE);
        return offres.save(cible);
    }

    public OffreEncadree modifierOffre(Appelant auteur, UUID offreId, String titre, String domaine, double credits,
                                       int capacite) {
        OffreEncadree offre = chargerModifiable(auteur, offre(offreId));
        offre.modifier(titre, domaine, credits, capacite);
        return offres.save(offre);
    }

    public OffreEncadree validerOffre(Appelant appelant, UUID offreId, boolean approuvee) {
        appelant.exiger(Role.CONSEIL);
        OffreEncadree offre = offre(offreId);
        offre.changerEtat(approuvee ? EtatOffre.PUBLIEE : EtatOffre.BROUILLON);
        return offres.save(offre);
    }

    /** Retirer une offre ferme ses demandes en attente. */
    public void retirerOffre(Appelant auteur, UUID offreId) {
        OffreEncadree offre = chargerModifiable(auteur, offre(offreId));
        offre.changerEtat(EtatOffre.RETIREE);
        offres.save(offre);
        demandes.fermerDemandesDe(offreId);
    }

    public OffreEncadree offre(UUID offreId) {
        return offres.findById(offreId).orElseThrow(() -> new IntrouvableException("Offre introuvable."));
    }

    public Repere soumettreRepere(Appelant auteur, String cible, String texte) {
        auteur.exiger(Role.ETUDIANT);
        if (estVide(texte) || texte.length() > 250) {
            throw new RequeteInvalideException("Un repère contient de 1 à 250 caractères.");
        }
        return reperes.save(new Repere(PlanifiumAdapter.normaliserSigle(cible), texte, auteur.id(), LocalDate.now(horloge)));
    }

    public Repere modererRepere(Appelant appelant, UUID repereId, boolean accepte) {
        appelant.exiger(Role.CONSEIL);
        Repere repere = reperes.findById(repereId).orElseThrow(() -> new IntrouvableException("Repère introuvable."));
        repere.moderer(accepte);
        return reperes.save(repere);
    }

    public List<Repere> reperesVisibles(String cible) {
        LocalDate aujourdhui = LocalDate.now(horloge);
        return reperes.findByCible(PlanifiumAdapter.normaliserSigle(cible)).stream()
                .filter(r -> r.estVisible(aujourdhui)).toList();
    }

    private OffreEncadree chargerModifiable(Appelant auteur, OffreEncadree offre) {
        if (!offre.peutEtreModifieePar(auteur.id())) {
            throw new AccesRefuseException("Seule la personne responsable de l'offre peut la modifier.");
        }
        return offre;
    }

    private static boolean estVide(String t) {
        return t == null || t.isBlank();
    }

    private static boolean contient(String valeur, String recherche) {
        return estVide(recherche) || valeur.toLowerCase(Locale.ROOT).contains(recherche.trim().toLowerCase(Locale.ROOT));
    }
}
