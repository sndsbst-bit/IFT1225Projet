package ca.umontreal.boussole.demo;

import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.TypeOffre;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.depots.DemandeRepository;
import ca.umontreal.boussole.depots.EntenteRepository;
import ca.umontreal.boussole.depots.NotificationRepository;
import ca.umontreal.boussole.depots.OffreRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.depots.ProfilRepository;
import ca.umontreal.boussole.depots.RepereRepository;
import ca.umontreal.boussole.echeances.GestionnaireEcheances;

/** Offres fictives du jeu D4 de B3. Les cours, eux, viennent toujours de Planifium. */
@Component
public class DonneesDemo {

    private final OffreRepository offres;
    private final DemandeRepository demandes;
    private final EntenteRepository ententes;
    private final PlanRepository plans;
    private final ProfilRepository profils;
    private final RepereRepository reperes;
    private final NotificationRepository notifications;
    private final GestionnaireEcheances gestionnaire;
    private final ParametresBoussole parametres;
    private final TransactionTemplate transaction;

    public DonneesDemo(OffreRepository offres, DemandeRepository demandes, EntenteRepository ententes,
                       PlanRepository plans, ProfilRepository profils, RepereRepository reperes,
                       NotificationRepository notifications, GestionnaireEcheances gestionnaire,
                       ParametresBoussole parametres, TransactionTemplate transaction) {
        this.offres = offres;
        this.demandes = demandes;
        this.ententes = ententes;
        this.plans = plans;
        this.profils = profils;
        this.reperes = reperes;
        this.notifications = notifications;
        this.gestionnaire = gestionnaire;
        this.parametres = parametres;
        this.transaction = transaction;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void preparer() {
        gestionnaire.importerCalendrier();
        if (parametres.demo().active() && offres.count() == 0) {
            semer();
        }
        // Planifium peut mettre près d'une minute à se réveiller : on l'appelle sans retarder le démarrage.
        Thread.ofVirtual().start(gestionnaire::rafraichirOffre);
    }

    /** Efface les données des personnes, garde les copies de Planifium et le calendrier. */
    public void reinitialiser() {
        transaction.executeWithoutResult(t -> {
            ententes.deleteAll();
            demandes.deleteAll();
            plans.deleteAll();
            profils.deleteAll();
            reperes.deleteAll();
            notifications.deleteAll();
            offres.deleteAll();
            semer();
        });
    }

    private void semer() {
        offres.saveAll(List.of(
                offre(TypeOffre.PROJET_SUPERVISE, "Outil d'aide à la correction de travaux", "Génie logiciel", 3, 1, 24, "lavoie"),
                offre(TypeOffre.PROJET_SUPERVISE, "Tolérance aux pannes dans un système réparti", "Systèmes", 3, 3, 24, "okonkwo"),
                offre(TypeOffre.PROJET_SUPERVISE, "Détection d'anomalies par apprentissage", "Données et IA", 3, 2, 60, "lavoie"),
                offre(TypeOffre.PROJET_SUPERVISE, "Visualisation de réseaux informatiques", "Systèmes", 3, 2, 24, "okonkwo"),
                offre(TypeOffre.ACTIVITE, "Visite de terrain : studio de jeux vidéo", "Jeux vidéo", 0, 15, 0, "lavoie"),
                offre(TypeOffre.SEMINAIRE, "Séminaire du DIRO : sécurité logicielle", "Sécurité", 0, 60, 0, "okonkwo")));
    }

    private OffreEncadree offre(TypeOffre type, String titre, String domaine, double credits, int capacite,
                                int creditsMinimum, String compte) {
        Appelant responsable = parametres.comptes().stream().filter(c -> c.id().equals(compte)).findFirst().orElseThrow();
        OffreEncadree offre = new OffreEncadree(type, titre, domaine, parametres.sessionParDefaut(), credits, capacite,
                creditsMinimum, 7, responsable.id(), responsable.nom());
        offre.changerEtat(EtatOffre.PUBLIEE);
        return offre;
    }
}
