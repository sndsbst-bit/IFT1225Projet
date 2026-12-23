package ca.umontreal.boussole.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.config.HorlogeBoussole;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.demo.DonneesDemo;
import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.depots.NotificationRepository;
import ca.umontreal.boussole.echeances.Echeance;
import ca.umontreal.boussole.echeances.GestionnaireEcheances;
import ca.umontreal.boussole.notification.Notification;
import ca.umontreal.boussole.planifium.ClientPlanifiumHttp;

/** Date, échéances, notifications et outils de démonstration. */
@RestController
@RequestMapping("/api")
public class ControleurContexte {

    private final Comptes comptes;
    private final ParametresBoussole parametres;
    private final HorlogeBoussole horlogeDemo;
    private final Clock horloge;
    private final EcheanceRepository echeances;
    private final NotificationRepository notifications;
    private final GestionnaireEcheances gestionnaire;
    private final ClientPlanifiumHttp planifium;
    private final DonneesDemo donnees;

    public ControleurContexte(Comptes comptes, ParametresBoussole parametres, HorlogeBoussole horlogeDemo, Clock horloge,
                              EcheanceRepository echeances, NotificationRepository notifications,
                              GestionnaireEcheances gestionnaire, ClientPlanifiumHttp planifium, DonneesDemo donnees) {
        this.comptes = comptes;
        this.parametres = parametres;
        this.horlogeDemo = horlogeDemo;
        this.horloge = horloge;
        this.echeances = echeances;
        this.notifications = notifications;
        this.gestionnaire = gestionnaire;
        this.planifium = planifium;
        this.donnees = donnees;
    }

    public record CompteVue(String id, String nom, String role) {
    }

    public record ContexteVue(LocalDate aujourdhui, String session, int plafondCredits, int seuilTempsPlein,
                              boolean demo, boolean panneSimulee, List<CompteVue> comptes, List<Echeance> echeances) {
    }

    @GetMapping("/contexte")
    public ContexteVue contexte() {
        return new ContexteVue(LocalDate.now(horloge), parametres.sessionParDefaut(), parametres.plafondCredits(),
                parametres.seuilTempsPlein(), parametres.demo().active(), planifium.isPanneSimulee(),
                comptes.tous().stream().map(c -> new CompteVue(c.id(), c.nom(), c.role().name())).toList(),
                echeances.findBySession(parametres.sessionParDefaut()).stream()
                        .sorted((a, b) -> a.getDate().compareTo(b.getDate())).toList());
    }

    @GetMapping("/notifications")
    public List<Notification> notifications(Appelant appelant) {
        return notifications.findTop20ByDestinataireIdOrderByCreeeLeDesc(appelant.id());
    }

    /** Avance l'horloge d'un jour et exécute les tâches de ce jour, comme le ferait le gestionnaire. */
    @PostMapping("/demo/avancer")
    public ContexteVue avancer() {
        exigerDemo();
        horlogeDemo.avancer(1);
        gestionnaire.executerQuotidien();
        return contexte();
    }

    public record Panne(boolean active) {
    }

    @PostMapping("/demo/panne")
    public ContexteVue simulerPanne(@RequestBody Panne panne) {
        exigerDemo();
        planifium.simulerPanne(panne.active());
        return contexte();
    }

    @PostMapping("/demo/reinitialiser")
    public ContexteVue reinitialiser() {
        exigerDemo();
        horlogeDemo.reinitialiser();
        planifium.simulerPanne(false);
        donnees.reinitialiser();
        return contexte();
    }

    private void exigerDemo() {
        if (!parametres.demo().active()) {
            throw new AccesRefuseException("Le mode démonstration est désactivé.");
        }
    }
}
