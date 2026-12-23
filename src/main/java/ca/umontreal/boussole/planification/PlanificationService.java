package ca.umontreal.boussole.planification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.umontreal.boussole.catalogue.Bloc;
import ca.umontreal.boussole.catalogue.CatalogueService;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.catalogue.TypeBloc;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.CodeSession;
import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.planifium.PlanifiumAdapter;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;
import ca.umontreal.boussole.profil.CoursReussi;
import ca.umontreal.boussole.profil.ProfilEtudiant;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.regles.ContexteVerification;
import ca.umontreal.boussole.regles.MoteurRegles;
import ca.umontreal.boussole.regles.Operation;
import ca.umontreal.boussole.regles.RegleEcheance;
import ca.umontreal.boussole.regles.RegleTempsPlein;
import ca.umontreal.boussole.regles.StatutVerdict;
import ca.umontreal.boussole.regles.Verdict;

/** Modifie un plan seulement si aucune règle ne bloque. */
@Service
@Transactional
public class PlanificationService {

    private final PlanRepository plans;
    private final ProfilService profils;
    private final CatalogueService catalogue;
    private final MoteurRegles moteur;
    private final Clock horloge;

    public PlanificationService(PlanRepository plans, ProfilService profils, CatalogueService catalogue,
                                MoteurRegles moteur, Clock horloge) {
        this.plans = plans;
        this.profils = profils;
        this.catalogue = catalogue;
        this.moteur = moteur;
        this.horloge = horloge;
    }

    public PlanDeSession planPour(Appelant appelant, String session) {
        CodeSession.lire(session);
        profils.lireProfil(appelant);
        return plans.findByEtudiantIdAndSession(appelant.id(), session)
                .orElseGet(() -> plans.save(new PlanDeSession(appelant.id(), session)));
    }

    public ResultatPlanification ajouterCours(Appelant appelant, UUID planId, String sigle, String sectionId) {
        PlanDeSession plan = charger(appelant, planId);
        Cours cours = coursAAjouter(sigle, plan.getSession());
        if (plan.contientCours(cours.sigle())) {
            throw new TransitionInterditeException(cours.sigle() + " est déjà dans votre plan.");
        }
        ElementPlan element = ElementPlan.pourCours(cours, choisirSection(cours, plan.getSession(), sectionId),
                LocalDateTime.now(horloge));
        PlanDeSession candidat = plan.candidatAvec(element);
        List<Verdict> verdicts = moteur.verifier(contexte(Operation.AJOUT_COURS, candidat, appelant)).stream()
                .filter(v -> v.concerne(cours.sigle())).toList();
        if (MoteurRegles.estBloquant(verdicts)) {
            return new ResultatPlanification(plan, false, verdicts);
        }
        element.noter(mention(verdicts));
        plan.ajouter(element);
        return new ResultatPlanification(plans.save(plan), true, verdicts);
    }

    /** Une activité est facultative et vaut 0 crédit : aucune règle ne s'applique. */
    public PlanDeSession ajouterActivite(Appelant appelant, UUID planId, UUID offreId) {
        PlanDeSession plan = charger(appelant, planId);
        OffreEncadree offre = catalogue.offre(offreId);
        if (offre.getType().exigeDemande()) {
            throw new TransitionInterditeException("Cette offre passe par une demande à la personne qui encadre.");
        }
        if (offre.getEtat() != EtatOffre.PUBLIEE) {
            throw new TransitionInterditeException("Cette activité n'est pas ouverte.");
        }
        if (plan.getElements().stream().anyMatch(e -> offreId.equals(e.getOffreId()))) {
            throw new TransitionInterditeException("Cette activité est déjà dans votre plan.");
        }
        plan.ajouter(ElementPlan.pourOffre(offre, LocalDateTime.now(horloge)));
        return plans.save(plan);
    }

    /** Après la date sans frais, le retrait n'est fait que si la personne accepte la conséquence affichée. */
    public ResultatPlanification retirerElement(Appelant appelant, UUID planId, UUID elementId,
                                                boolean consequenceAcceptee) {
        PlanDeSession plan = charger(appelant, planId);
        ElementPlan element = plan.element(elementId)
                .orElseThrow(() -> new IntrouvableException("Cet élément n'est pas dans votre plan."));
        if (!element.estCours() && element.estCredite()) {
            throw new TransitionInterditeException(
                    "Ce projet vient d'une entente approuvée : adressez-vous au conseil de programme.");
        }
        if (!element.estCours() || element.getEtat() == EtatElement.INTENTION) {
            plan.retirer(elementId);
            return new ResultatPlanification(plans.save(plan), true, List.of());
        }
        PlanDeSession candidat = plan.candidatSans(elementId);
        List<Verdict> verdicts = moteur.verifier(contexte(Operation.RETRAIT, candidat, appelant));
        boolean avecFrais = verdicts.stream().anyMatch(
                v -> v.codeRegle().equals(RegleEcheance.CODE) && v.statut() == StatutVerdict.AVERTISSEMENT);
        if (MoteurRegles.estBloquant(verdicts) || (avecFrais && !consequenceAcceptee)) {
            return new ResultatPlanification(plan, false, verdicts);
        }
        plan.retirer(elementId);
        return new ResultatPlanification(plans.save(plan), true, verdicts);
    }

    /** Sous le temps plein, la confirmation exige que la conséquence soit acceptée (EX-08). */
    public ResultatPlanification confirmerPlan(Appelant appelant, UUID planId, boolean consequenceAcceptee) {
        PlanDeSession plan = charger(appelant, planId);
        if (plan.totalCredits() == 0) {
            throw new TransitionInterditeException("Ajoutez au moins un cours avant de confirmer le plan.");
        }
        List<Verdict> verdicts = moteur.verifier(contexte(Operation.CONFIRMATION, plan, appelant));
        boolean tempsPartiel = verdicts.stream().anyMatch(
                v -> v.codeRegle().equals(RegleTempsPlein.CODE) && v.statut() == StatutVerdict.AVERTISSEMENT);
        if (MoteurRegles.estBloquant(verdicts) || (tempsPartiel && !consequenceAcceptee)) {
            return new ResultatPlanification(plan, false, verdicts);
        }
        plan.confirmer(tempsPartiel);
        return new ResultatPlanification(plans.save(plan), true, verdicts);
    }

    /** EX-13 : une intention réserve une idée, pas une place. Les cours prévus avant comptent comme préalables. */
    public ResultatPlanification projeterIntention(Appelant appelant, String session, String sigle) {
        PlanDeSession plan = planPour(appelant, session);
        Cours cours = coursAAjouter(sigle, session);
        if (plan.contientCours(cours.sigle())) {
            throw new TransitionInterditeException(cours.sigle() + " est déjà dans votre plan.");
        }
        ElementPlan element = ElementPlan.pourIntention(cours, LocalDateTime.now(horloge));
        List<Verdict> verdicts = moteur.verifier(contexte(Operation.INTENTION, plan.candidatAvec(element), appelant))
                .stream().filter(v -> v.concerne(cours.sigle())).toList();
        if (MoteurRegles.estBloquant(verdicts)) {
            return new ResultatPlanification(plan, false, verdicts);
        }
        element.noter(cours.sectionsPour(session).isEmpty() ? "offre estimée" : mention(verdicts));
        plan.ajouter(element);
        return new ResultatPlanification(plans.save(plan), true, verdicts);
    }

    /**
     * Minimum sûr : cours réussis nommés par un bloc. Maximum possible : on ajoute les cours prévus
     * et les cours réussis qui pourraient compter au choix. Liste vide si le programme est indisponible.
     */
    public List<ProgressionBloc> calculerProgression(Appelant appelant, String session) {
        ProfilEtudiant profil = profils.lireProfil(appelant);
        Programme programme = catalogue.programme(profil.getProgrammeId());
        if (programme == null) {
            return List.of();
        }
        PlanDeSession plan = planPour(appelant, session);
        List<ProgressionBloc> progression = new ArrayList<>();
        for (TypeBloc type : TypeBloc.values()) {
            List<Bloc> blocs = programme.blocs(profil.getParcours()).stream().filter(b -> b.type() == type).toList();
            double requis = blocs.stream().mapToDouble(Bloc::creditsMin).sum();
            double sur = 0;
            double possible = 0;
            for (CoursReussi c : profil.getCoursReussis()) {
                if (blocs.stream().anyMatch(b -> b.accepte(c.sigle()))) {
                    sur += c.credits();
                } else if (type == TypeBloc.CHOIX && !programme.compteDansProgramme(c.sigle(), profil.getParcours())
                        && programme.pourraitCompterAuChoix(c.sigle(), profil.getParcours())) {
                    possible += c.credits();
                }
            }
            for (ElementPlan e : plan.getElements()) {
                if (e.estCours() && e.estCredite() && compteDans(e.getSigle(), blocs, programme, profil)) {
                    possible += e.getCredits();
                }
            }
            progression.add(new ProgressionBloc(type, requis, Math.min(sur, requis), Math.min(sur + possible, requis)));
        }
        return progression;
    }

    private static boolean compteDans(String sigle, List<Bloc> blocs, Programme programme, ProfilEtudiant profil) {
        return blocs.stream().anyMatch(b -> b.accepte(sigle))
                || (!programme.compteDansProgramme(sigle, profil.getParcours())
                    && blocs.stream().anyMatch(b -> b.pourraitAccepter(sigle)));
    }

    private PlanDeSession charger(Appelant appelant, UUID planId) {
        PlanDeSession plan = plans.findById(planId).orElseThrow(() -> new IntrouvableException("Plan introuvable."));
        if (!plan.getEtudiantId().equals(appelant.id())) {
            throw new AccesRefuseException("Ce plan appartient à une autre personne.");
        }
        return plan;
    }

    /** Planifium muet et aucune copie : l'ajout reste possible, marqué non vérifiable (EX-17). */
    private Cours coursAAjouter(String sigle, String session) {
        try {
            return catalogue.cours(sigle, session);
        } catch (SourceIndisponibleException panne) {
            return Cours.nonVerifiable(PlanifiumAdapter.normaliserSigle(sigle));
        }
    }

    private static String choisirSection(Cours cours, String session, String sectionId) {
        List<Section> sections = cours.sectionsPour(session);
        if (sectionId == null || sectionId.isBlank()) {
            return sections.size() == 1 ? sections.getFirst().id() : null;
        }
        if (cours.estConnu() && sections.stream().noneMatch(s -> s.id().equals(sectionId))) {
            throw new RequeteInvalideException("La section " + sectionId + " n'existe pas pour " + cours.sigle() + ".");
        }
        return sectionId;
    }

    private ContexteVerification contexte(Operation operation, PlanDeSession plan, Appelant appelant) {
        ProfilEtudiant profil = profils.lireProfil(appelant);
        Map<String, Cours> cours = catalogue.coursDuPlan(plan.siglesPrevus(), plan.getSession());
        return new ContexteVerification(operation, plan, profil, catalogue.programme(profil.getProgrammeId()), cours,
                planifiesAvant(appelant.id(), plan.getSession()), null);
    }

    private Set<String> planifiesAvant(String etudiantId, String session) {
        CodeSession visee = CodeSession.lire(session);
        Collection<PlanDeSession> tous = plans.findByEtudiantId(etudiantId);
        Set<String> avant = new TreeSet<>();
        for (PlanDeSession p : tous) {
            if (CodeSession.lire(p.getSession()).compareTo(visee) < 0) {
                avant.addAll(p.siglesPrevus());
            }
        }
        return avant;
    }

    private static String mention(List<Verdict> verdicts) {
        if (verdicts.stream().anyMatch(v -> v.statut() == StatutVerdict.NON_VERIFIABLE)) {
            return "non vérifiable";
        }
        return verdicts.stream().anyMatch(v -> v.statut() == StatutVerdict.A_VERIFIER) ? "à vérifier" : null;
    }
}
