package ca.umontreal.boussole.echeances;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.umontreal.boussole.calendrier.CalendrierAdapter;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.notification.Notificateur;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;

/** Tâches datées : rappels d'échéance, délais des demandes, rafraîchissement des copies. */
@Service
public class GestionnaireEcheances {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionnaireEcheances.class);
    private static final Set<Long> JOURS_DE_RAPPEL = Set.of(7L, 2L);

    private final EcheanceRepository echeances;
    private final PlanRepository plans;
    private final DemandeService demandes;
    private final CalendrierAdapter calendrier;
    private final SourceCatalogue source;
    private final Notificateur notificateur;
    private final ParametresBoussole parametres;
    private final Clock horloge;

    public GestionnaireEcheances(EcheanceRepository echeances, PlanRepository plans, DemandeService demandes,
                                 CalendrierAdapter calendrier, SourceCatalogue source, Notificateur notificateur,
                                 ParametresBoussole parametres, Clock horloge) {
        this.echeances = echeances;
        this.plans = plans;
        this.demandes = demandes;
        this.calendrier = calendrier;
        this.source = source;
        this.notificateur = notificateur;
        this.parametres = parametres;
        this.horloge = horloge;
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "America/Toronto")
    @Transactional
    public void executerQuotidien() {
        LocalDate aujourdhui = LocalDate.now(horloge);
        demandes.traiterDelais(aujourdhui);
        for (Echeance echeance : echeances.findAll()) {
            if (JOURS_DE_RAPPEL.contains(echeance.joursAvant(aujourdhui))) {
                rappeler(echeance, echeance.joursAvant(aujourdhui));
            }
        }
    }

    @Transactional
    public void importerCalendrier() {
        echeances.saveAll(calendrier.lireEcheances());
    }

    /** Relit le programme et les cours prévus pour garder une copie récente si Planifium tombe. */
    @Scheduled(cron = "0 0 3 * * *", zone = "America/Toronto")
    @Transactional
    public void rafraichirOffre() {
        String session = parametres.sessionParDefaut();
        try {
            source.lireProgramme(parametres.programmeParDefaut());
            List<String> sigles = plans.findBySession(session).stream()
                    .flatMap(p -> p.siglesPrevus().stream()).distinct().toList();
            if (!sigles.isEmpty()) {
                source.chercherCours(sigles, session);
            }
        } catch (SourceIndisponibleException panne) {
            JOURNAL.warn("Rafraîchissement reporté : {}", panne.getMessage());
        }
    }

    private void rappeler(Echeance echeance, long jours) {
        for (PlanDeSession plan : plans.findBySession(echeance.getSession())) {
            if (!plan.siglesPrevus().isEmpty()) {
                notificateur.envoyerUneFois(
                        "rappel-" + echeance.getId() + "-" + echeance.getDate() + "-J" + jours + "-" + plan.getId(),
                        plan.getEtudiantId(), "Échéance dans " + jours + " jours (" + echeance.getDate() + ")",
                        "Cours concernés : " + String.join(", ", plan.siglesPrevus()) + ". " + echeance.getConsequence());
            }
        }
    }
}
