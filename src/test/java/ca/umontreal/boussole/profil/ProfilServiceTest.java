package ca.umontreal.boussole.profil;

import static ca.umontreal.boussole.JeuxDEssai.CAMILLE;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.parametres;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.JeuxDEssai;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.depots.ProfilRepository;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;
import ca.umontreal.boussole.synchro.DossierImporte;
import ca.umontreal.boussole.synchro.SourceDossier;

class ProfilServiceTest {

    private final ProfilRepository depot = mock(ProfilRepository.class);
    private final SourceDossier dossiers = mock(SourceDossier.class);
    private final SourceCatalogue catalogue = mock(SourceCatalogue.class);
    private final ProfilService service = new ProfilService(depot, dossiers, catalogue, parametres(), horlogeAu("2026-09-08"));

    @BeforeEach
    void preparerLesDoublures() {
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.findById(CAMILLE.id())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("T02 (nominal) : l'import conserve 10 cours, 30 crédits, la provenance et la date")
    void importReussi() {
        // Arrange
        when(dossiers.lireDossier("relevé")).thenReturn(new DossierImporte("20000001", "117510",
                java.util.List.copyOf(JeuxDEssai.profil().getCoursReussis())));
        // Act
        ProfilEtudiant profil = service.importerDossier(CAMILLE, true, "relevé");
        // Assert
        assertThat(profil.getCoursReussis()).hasSize(10);
        assertThat(profil.getCreditsAcquis()).isEqualTo(30);
        assertThat(profil.getProvenance()).isEqualTo(Provenance.IMPORTEE_SYNCHRO);
        assertThat(profil.getImporteLe()).isEqualTo(LocalDateTime.parse("2026-09-08T12:00"));
    }

    @Test
    @DisplayName("T03 (échec) : sans consentement, le relevé n'est même pas lu")
    void consentementRefuse() {
        // Act et Assert
        assertThatThrownBy(() -> service.importerDossier(CAMILLE, false, "relevé"))
                .isInstanceOf(RequeteInvalideException.class).hasMessageContaining("consentement");
        verifyNoMoreInteractions(dossiers);
    }

    @Test
    @DisplayName("T03 (échec) : un relevé illisible laisse le profil intact")
    void releveIllisible() {
        // Arrange
        ProfilEtudiant existant = JeuxDEssai.profil();
        when(depot.findById(CAMILLE.id())).thenReturn(Optional.of(existant));
        when(dossiers.lireDossier("???")).thenThrow(new RequeteInvalideException("Relevé illisible"));
        // Act et Assert
        assertThatThrownBy(() -> service.importerDossier(CAMILLE, true, "???")).isInstanceOf(RequeteInvalideException.class);
        assertThat(existant.getCreditsAcquis()).isEqualTo(30);
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("T03 (échec) : la saisie manuelle fonctionne sans Planifium et reste non vérifiée")
    void saisieManuelle() {
        // Arrange
        when(catalogue.chercherCours(any(), any())).thenThrow(new SourceIndisponibleException("muet", null));
        // Act
        ProfilEtudiant profil = service.saisirManuellement(CAMILLE, Set.of("ift 1025", "IFT1065"));
        // Assert
        assertThat(profil.siglesReussis()).containsExactlyInAnyOrder("IFT1025", "IFT1065");
        assertThat(profil.getCreditsAcquis()).isEqualTo(6);
        assertThat(profil.estVerifie()).isFalse();
    }

    @Test
    @DisplayName("T29 (échec) : le relevé d'une autre personne est refusé")
    void releveDUneAutrePersonne() {
        // Arrange
        when(dossiers.lireDossier("relevé")).thenReturn(new DossierImporte("20000002", "117510", java.util.List.of()));
        // Act et Assert
        assertThatThrownBy(() -> service.importerDossier(CAMILLE, true, "relevé")).isInstanceOf(AccesRefuseException.class);
        verify(depot, never()).save(any());
    }
}
