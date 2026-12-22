package ca.umontreal.boussole.demandes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.Role;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.depots.DemandeRepository;
import ca.umontreal.boussole.depots.EntenteRepository;
import ca.umontreal.boussole.depots.OffreRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.notification.Notificateur;
import ca.umontreal.boussole.planification.ElementPlan;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.profil.ProfilEtudiant;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.regles.ContexteVerification;
import ca.umontreal.boussole.regles.MoteurRegles;
import ca.umontreal.boussole.regles.Operation;
import ca.umontreal.boussole.regles.Verdict;

/** Cycle de vie d'une demande, de l'envoi à l'entente approuvée. Les droits sont vérifiés avant toute modification. */
@Service
@Transactional
public class DemandeService {

    private static final int REPONSES_MINIMALES = 3;

    private final DemandeRepository demandes;
    private final EntenteRepository ententes;
    private final OffreRepository offres;
    private final PlanRepository plans;
    private final ProfilService profils;
    private final MoteurRegles moteur;
    private final Notificateur notificateur;
    private final ParametresBoussole parametres;
    private final Clock horloge;

    public DemandeService(DemandeRepository demandes, EntenteRepository ententes, OffreRepository offres,
                          PlanRepository plans, ProfilService profils, MoteurRegles moteur,
                          Notificateur notificateur, ParametresBoussole parametres, Clock horloge) {
        this.demandes = demandes;
        this.ententes = ententes;
        this.offres = offres;
        this.plans = plans;
        this.profils = profils;
        this.moteur = moteur;
        this.notificateur = notificateur;
        this.parametres = parametres;
        this.horloge = horloge;
    }

    public ResultatDemande envoyer(Appelant appelant, UUID offreId, String message) {
        ProfilEtudiant profil = profils.lireProfil(appelant);
        OffreEncadree offre = chargerOffre(offreId);
        if (offre.getEtat() != EtatOffre.PUBLIEE || !offre.getType().exigeDemande()) {
            throw new TransitionInterditeException("Cette offre ne reçoit pas de demandes.");
        }
        if (demandes.existsByEtudiantIdAndOffreIdAndEtatIn(appelant.id(), offreId,
                List.of(EtatDemande.ENVOYEE, EtatDemande.RELANCEE, EtatDemande.ACCEPTEE))) {
            throw new TransitionInterditeException("Vous avez déjà une demande en cours ou acceptée pour cette offre.");
        }
        List<Verdict> verdicts = moteur.verifier(ContexteVerification.pourOffre(Operation.DEMANDE,
                new PlanDeSession(appelant.id(), offre.getSession()), profil, offre));
        if (MoteurRegles.estBloquant(verdicts)) {
            return new ResultatDemande(null, verdicts, equivalentes(offre, profil));
        }
        Demande demande = new Demande(appelant.id(), appelant.nom(), offreId, message, aujourdhui(),
                offre.getDelaiReponseJours());
        if (offre.placesRestantes() == 0) {
            demande.noter(aujourdhui(), "Envoyée grâce à une dérogation");
        }
        demande = demandes.save(demande);
        notificateur.envoyer(offre.getResponsableId(), "Nouvelle demande : " + offre.getTitre(),
                "Réponse attendue au plus tard le " + demande.getEcheanceReponse() + ".");
        return new ResultatDemande(demande, verdicts, List.of());
    }

    public Demande relancer(Appelant appelant, UUID demandeId) {
        Demande demande = chargerPourAuteur(appelant, demandeId);
        demande.relancer(aujourdhui(), parametres.prolongationRelanceJours());
        OffreEncadree offre = chargerOffre(demande.getOffreId());
        notificateur.envoyer(offre.getResponsableId(), "Relance : " + offre.getTitre(),
                "Nouvelle échéance : " + demande.getEcheanceReponse() + ".");
        return demandes.save(demande);
    }

    /** La demande d'origine n'est fermée que si la nouvelle est acceptée par les règles. */
    public ResultatDemande rediriger(Appelant appelant, UUID demandeId, UUID nouvelleOffreId) {
        Demande ancienne = chargerPourAuteur(appelant, demandeId);
        if (!ancienne.getEtat().estEnAttente()) {
            throw new TransitionInterditeException("Seule une demande en attente peut être redirigée (état " + ancienne.getEtat() + ").");
        }
        ResultatDemande resultat = envoyer(appelant, nouvelleOffreId, ancienne.getMessage());
        if (resultat.demande() != null) {
            ancienne.retirer(aujourdhui(), "Redirigée vers une autre offre");
            demandes.save(ancienne);
        }
        return resultat;
    }

    /** Seule la personne responsable de l'offre répond. */
    public Demande repondre(Appelant appelant, UUID demandeId, boolean accepte, String motif) {
        Demande demande = charger(demandeId);
        OffreEncadree offre = chargerPourResponsable(appelant, demande.getOffreId());
        demande.repondre(accepte, motif, aujourdhui());
        if (accepte) {
            offre.prendrePlace(demande.getEtudiantId());
            offres.save(offre);
        }
        notificateur.envoyer(demande.getEtudiantId(), (accepte ? "Demande acceptée : " : "Demande refusée : ")
                + offre.getTitre(), accepte ? "Prochaine étape : l'entente de projet." : motif);
        return demandes.save(demande);
    }

    public OffreEncadree accorderDerogation(Appelant appelant, UUID offreId, String etudiantId) {
        OffreEncadree offre = chargerPourResponsable(appelant, offreId);
        offre.accorderDerogation(etudiantId);
        return offres.save(offre);
    }

    public Entente proposerEntente(Appelant appelant, UUID demandeId, String sujet) {
        Demande demande = charger(demandeId);
        OffreEncadree offre = chargerPourResponsable(appelant, demande.getOffreId());
        if (demande.getEtat() != EtatDemande.ACCEPTEE) {
            throw new TransitionInterditeException("Une entente exige une demande acceptée.");
        }
        if (ententes.findByDemandeId(demandeId).isPresent()) {
            throw new TransitionInterditeException("Cette demande a déjà une entente.");
        }
        return ententes.save(new Entente(demandeId, sujet == null || sujet.isBlank() ? offre.getTitre() : sujet,
                offre.getCredits()));
    }

    /** La personne étudiante accepte l'entente proposée en la soumettant au conseil. */
    public Entente soumettreEntente(Appelant appelant, UUID ententeId) {
        Entente entente = chargerEntente(ententeId);
        chargerPourAuteur(appelant, entente.getDemandeId());
        entente.soumettre();
        return ententes.save(entente);
    }

    /** À l'approbation, le projet entre dans le plan, après une nouvelle vérification du plafond de crédits. */
    public Entente deciderEntente(Appelant appelant, UUID ententeId, boolean approuve, String motif) {
        appelant.exiger(Role.CONSEIL);
        Entente entente = chargerEntente(ententeId);
        Demande demande = charger(entente.getDemandeId());
        OffreEncadree offre = chargerOffre(demande.getOffreId());
        entente.approuver(approuve, motif);
        if (approuve) {
            ajouterProjetAuPlan(demande, offre);
        }
        notificateur.envoyer(demande.getEtudiantId(), (approuve ? "Projet approuvé : " : "Projet refusé : ")
                + offre.getTitre(), approuve ? "Le projet est dans votre plan." : motif);
        return ententes.save(entente);
    }

    /** Appelée chaque jour : rappels à J-2, puis expirations. Retourne le nombre de demandes modifiées. */
    public int traiterDelais(LocalDate jour) {
        int modifiees = 0;
        for (Demande demande : demandes.findByEtatIn(EtatDemande.EN_ATTENTE)) {
            OffreEncadree offre = chargerOffre(demande.getOffreId());
            if (demande.expirer(jour)) {
                notificateur.envoyer(demande.getEtudiantId(), "Demande expirée : " + offre.getTitre(),
                        "Délai de réponse dépassé (règle de Boussole). Choisissez une autre offre.");
            } else if (demande.doitEtreRappelee(jour)) {
                demande.marquerRappelee();
                notificateur.envoyer(offre.getResponsableId(), "Rappel : " + offre.getTitre(),
                        "Une demande attend votre réponse avant le " + demande.getEcheanceReponse() + ".");
                notificateur.envoyer(demande.getEtudiantId(), "Toujours sans réponse : " + offre.getTitre(),
                        "Échéance le " + demande.getEcheanceReponse() + ". Vous pouvez "
                                + (demande.isRelanceUtilisee() ? "" : "relancer ou ") + "choisir une autre offre.");
            } else {
                continue;
            }
            demandes.save(demande);
            modifiees++;
        }
        return modifiees;
    }

    public int fermerDemandesDe(UUID offreId) {
        List<Demande> enAttente = demandes.findByOffreIdAndEtatIn(offreId, EtatDemande.EN_ATTENTE);
        for (Demande demande : enAttente) {
            demande.retirer(aujourdhui(), "Offre retirée par la personne responsable");
            demandes.save(demande);
            notificateur.envoyer(demande.getEtudiantId(), "Offre retirée", "Votre demande a été fermée : l'offre n'existe plus.");
        }
        return enAttente.size();
    }

    @Transactional(readOnly = true)
    public IndicateurDisponibilite indicateur(UUID offreId) {
        OffreEncadree offre = chargerOffre(offreId);
        List<Long> delais = demandes.findTop10ByOffreIdAndEtatInOrderByRepondueLeDesc(offreId, EtatDemande.TRAITEES)
                .stream().map(Demande::delaiDeReponse).sorted().toList();
        Integer mediane = delais.size() < REPONSES_MINIMALES ? null : (int) Math.round(
                (delais.get((delais.size() - 1) / 2) + delais.get(delais.size() / 2)) / 2.0);
        return new IndicateurDisponibilite(offre.placesRestantes(),
                demandes.countByOffreIdAndEtatIn(offreId, EtatDemande.EN_ATTENTE), mediane, delais.size(),
                LocalDateTime.now(horloge));
    }

    @Transactional(readOnly = true)
    public List<Demande> demandesVisiblesPar(Appelant appelant) {
        return switch (appelant.role()) {
            case ETUDIANT -> demandes.findByEtudiantIdOrderByEnvoyeeLeDesc(appelant.id());
            case ENCADRANT -> demandes.findByOffreIdIn(
                    offres.findByResponsableId(appelant.id()).stream().map(OffreEncadree::getId).toList());
            case CONSEIL -> ententes.findByEtat(EtatEntente.SOUMISE_CONSEIL).stream()
                    .map(e -> charger(e.getDemandeId())).toList();
        };
    }

    @Transactional(readOnly = true)
    public Entente ententeDe(UUID demandeId) {
        return ententes.findByDemandeId(demandeId).orElse(null);
    }

    private void ajouterProjetAuPlan(Demande demande, OffreEncadree offre) {
        PlanDeSession plan = plans.findByEtudiantIdAndSession(demande.getEtudiantId(), offre.getSession())
                .orElseGet(() -> new PlanDeSession(demande.getEtudiantId(), offre.getSession()));
        if (plan.getElements().stream().anyMatch(e -> !e.estCours() && e.estCredite())) {
            throw new TransitionInterditeException("Le plan contient déjà un projet pour cette session.");
        }
        ElementPlan element = ElementPlan.pourOffre(offre, LocalDateTime.now(horloge));
        List<Verdict> verdicts = moteur.verifier(
                ContexteVerification.pourOffre(Operation.AJOUT_PROJET, plan.candidatAvec(element), null, offre));
        verdicts.stream().filter(Verdict::estBloquant).findFirst().ifPresent(v -> {
            throw new TransitionInterditeException("Approbation impossible : " + v.message());
        });
        plan.ajouter(element);
        plans.save(plan);
    }

    private List<OffreEncadree> equivalentes(OffreEncadree offre, ProfilEtudiant profil) {
        return offres.findByEtatOrderByTitre(EtatOffre.PUBLIEE).stream()
                .filter(o -> !o.getId().equals(offre.getId()) && o.getType() == offre.getType())
                .filter(o -> o.getSession().equals(offre.getSession()))
                .filter(o -> o.placesRestantes() > 0 && o.estAdmissible(profil))
                .toList();
    }

    private Demande charger(UUID id) {
        return demandes.findById(id).orElseThrow(() -> new IntrouvableException("Demande introuvable."));
    }

    private Demande chargerPourAuteur(Appelant appelant, UUID id) {
        Demande demande = charger(id);
        if (!demande.getEtudiantId().equals(appelant.id())) {
            throw new AccesRefuseException("Cette demande appartient à une autre personne.");
        }
        return demande;
    }

    private OffreEncadree chargerOffre(UUID id) {
        return offres.findById(id).orElseThrow(() -> new IntrouvableException("Offre introuvable."));
    }

    private OffreEncadree chargerPourResponsable(Appelant appelant, UUID offreId) {
        OffreEncadree offre = chargerOffre(offreId);
        if (!offre.peutEtreModifieePar(appelant.id())) {
            throw new AccesRefuseException("Seule la personne qui encadre cette offre peut faire cette action.");
        }
        return offre;
    }

    private Entente chargerEntente(UUID id) {
        return ententes.findById(id).orElseThrow(() -> new IntrouvableException("Entente introuvable."));
    }

    private LocalDate aujourdhui() {
        return LocalDate.now(horloge);
    }
}
