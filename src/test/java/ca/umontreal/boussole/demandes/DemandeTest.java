package ca.umontreal.boussole.demandes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TransitionInterditeException;

/** Le cycle de vie seul, sans service ni dépôt. */
class DemandeTest {

    private static Demande envoyeeLe8Septembre() {
        return new Demande("camille", "Camille Roy", UUID.randomUUID(), "Bonjour", jour(8), 7);
    }

    private static LocalDate jour(int septembre) {
        return LocalDate.of(2026, 9, septembre);
    }

    @Test
    @DisplayName("T18 (nominal) : la relance repousse l'échéance du 15 au 18 septembre")
    void premiereRelance() {
        // Arrange
        Demande demande = envoyeeLe8Septembre();
        // Act
        demande.relancer(jour(12), 3);
        // Assert
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.RELANCEE);
        assertThat(demande.getEcheanceReponse()).isEqualTo(jour(18));
        assertThat(demande.isRelanceUtilisee()).isTrue();
    }

    @Test
    @DisplayName("T18 (échec) : une seconde relance est refusée")
    void secondeRelance() {
        // Arrange
        Demande demande = envoyeeLe8Septembre();
        demande.relancer(jour(12), 3);
        // Act et Assert
        assertThatThrownBy(() -> demande.relancer(jour(13), 3))
                .isInstanceOf(TransitionInterditeException.class).hasMessageContaining("Relance déjà utilisée");
        assertThat(demande.getEcheanceReponse()).isEqualTo(jour(18));
    }

    @Test
    @DisplayName("T17 (limite) : le jour de l'échéance, la demande n'expire pas encore")
    void pasEncoreExpiree() {
        // Arrange
        Demande demande = envoyeeLe8Septembre();
        // Act
        boolean expiree = demande.expirer(jour(15));
        // Assert
        assertThat(expiree).isFalse();
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.ENVOYEE);
    }

    @Test
    @DisplayName("T17 (échec) : après l'expiration, ni relance ni réponse")
    void expireeEstFinale() {
        // Arrange
        Demande demande = envoyeeLe8Septembre();
        demande.expirer(jour(16));
        // Act et Assert
        assertThatThrownBy(() -> demande.relancer(jour(16), 3)).isInstanceOf(TransitionInterditeException.class);
        assertThatThrownBy(() -> demande.repondre(true, null, jour(16))).isInstanceOf(TransitionInterditeException.class);
        assertThat(demande.getHistorique()).last().extracting(EvenementDemande::note)
                .isEqualTo("Délai de réponse dépassé (règle de Boussole)");
    }

    @Test
    @DisplayName("T22 (échec) : un refus sans motif est rejeté et la demande reste en attente")
    void refusSansMotif() {
        // Arrange
        Demande demande = envoyeeLe8Septembre();
        // Act et Assert
        assertThatThrownBy(() -> demande.repondre(false, " ", jour(10))).isInstanceOf(RequeteInvalideException.class);
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.ENVOYEE);
    }
}
