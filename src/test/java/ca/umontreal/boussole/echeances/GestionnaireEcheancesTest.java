package ca.umontreal.boussole.echeances;

import static ca.umontreal.boussole.JeuxDEssai.CAMILLE;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.ift2015;
import static ca.umontreal.boussole.JeuxDEssai.limiteAbandon;
import static ca.umontreal.boussole.JeuxDEssai.parametres;
import static ca.umontreal.boussole.JeuxDEssai.planAvec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.calendrier.CalendrierAdapter;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.depots.NotificationRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.notification.Notificateur;
import ca.umontreal.boussole.notification.Notification;
import ca.umontreal.boussole.planifium.SourceCatalogue;

class GestionnaireEcheancesTest {

    private final EcheanceRepository echeances = mock(EcheanceRepository.class);
    private final PlanRepository plans = mock(PlanRepository.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final List<Notification> envoyees = new ArrayList<>();

    @BeforeEach
    void preparerLesDoublures() {
        Set<String> cles = new HashSet<>();
        when(notifications.existsById(any())).thenAnswer(i -> cles.contains(i.<String>getArgument(0)));
        when(notifications.save(any())).thenAnswer(i -> {
            Notification n = i.getArgument(0);
            cles.add(n.getCle());
            envoyees.add(n);
            return n;
        });
        when(echeances.findAll()).thenReturn(List.of(limiteAbandon()));
        when(plans.findBySession("A26")).thenReturn(List.of(planAvec(ift2015())));
    }

    private GestionnaireEcheances gestionnaireAu(String date) {
        return new GestionnaireEcheances(echeances, plans, mock(DemandeService.class), mock(CalendrierAdapter.class),
                mock(SourceCatalogue.class), new Notificateur(notifications, horlogeAu(date)), parametres(), horlogeAu(date));
    }

    @Test
    @DisplayName("T15 (limite) : à J-7, un seul rappel même si la tâche est réexécutée")
    void rappelJ7Unique() {
        // Arrange
        GestionnaireEcheances gestionnaire = gestionnaireAu("2026-10-30");
        // Act
        gestionnaire.executerQuotidien();
        gestionnaire.executerQuotidien();
        // Assert
        assertThat(envoyees).hasSize(1);
        assertThat(envoyees.getFirst().getDestinataireId()).isEqualTo(CAMILLE.id());
        assertThat(envoyees.getFirst().getCorps()).contains("IFT2015").contains("mention au relevé").doesNotContain("IFT2035");
    }

    @Test
    @DisplayName("T15 (limite) : un second rappel part à J-2")
    void rappelJ2() {
        // Arrange
        gestionnaireAu("2026-10-30").executerQuotidien();
        // Act
        gestionnaireAu("2026-11-04").executerQuotidien();
        // Assert
        assertThat(envoyees).extracting(Notification::getSujet).containsExactly(
                "Échéance dans 7 jours (2026-11-06)", "Échéance dans 2 jours (2026-11-06)");
    }

    @Test
    @DisplayName("T15 (limite) : aucun rappel les autres jours")
    void aucunRappelJ6() {
        // Arrange
        GestionnaireEcheances gestionnaire = gestionnaireAu("2026-10-31");
        // Act
        gestionnaire.executerQuotidien();
        // Assert
        assertThat(envoyees).isEmpty();
    }
}
