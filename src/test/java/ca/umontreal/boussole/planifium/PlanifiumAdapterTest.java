package ca.umontreal.boussole.planifium;

import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.cache.CacheSources;
import ca.umontreal.boussole.cache.ReponseEnCache;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.depots.ReponseEnCacheRepository;
import ca.umontreal.boussole.regles.RegleConflitHoraire;
import ca.umontreal.boussole.regles.RegleEligibilite;
import ca.umontreal.boussole.regles.StatutVerdict;
import ca.umontreal.boussole.regles.Verdict;

/** Les fichiers de src/test/resources/planifium sont des extraits de vraies réponses, relevées le 21 décembre 2026. */
class PlanifiumAdapterTest {

    private static final String CLE = "cours:H27:IFT2255";

    private final ClientPlanifium client = mock(ClientPlanifium.class);
    private final ReponseEnCacheRepository depot = mock(ReponseEnCacheRepository.class);
    private final PlanifiumAdapter adaptateur = new PlanifiumAdapter(client,
            new CacheSources(depot, horlogeAu("2027-01-08")), horlogeAu("2027-01-08"), new ObjectMapper());

    @BeforeEach
    void cacheVide() {
        when(depot.findById(any())).thenReturn(Optional.empty());
    }

    private static String fichier(String nom) {
        try (InputStream flux = PlanifiumAdapterTest.class.getResourceAsStream("/planifium/" + nom)) {
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void copieAgeeDe(int heures) {
        String liste = fichier("cours-IFT2255-H27.json").trim();
        String cours = liste.substring(1, liste.length() - 1);
        when(depot.findById(CLE)).thenReturn(Optional.of(new ReponseEnCache(CLE, "Planifium", cours,
                LocalDateTime.parse("2027-01-08T12:00").minusHours(heures))));
    }

    private void planifiumEnPanne() {
        when(client.get(any(), any())).thenThrow(new SourceIndisponibleException("Planifium ne répond pas.", null));
        when(client.post(any(), any())).thenThrow(new SourceIndisponibleException("Planifium ne répond pas.", null));
    }

    private List<Verdict> verifier(String reponse) {
        when(client.post(eq("/courseplan/check"), any())).thenReturn(fichier(reponse));
        return adaptateur.verifierPlan("H27", List.of("IFT2015"), List.of(), Set.of("IFT1025"), "117510");
    }

    @Test
    @DisplayName("Recherche nominale : « ift 2255 » est normalisé et traduit dans le modèle")
    void traductionDUnCours() {
        // Arrange
        when(client.get(eq("/courses"), any())).thenReturn(fichier("cours-IFT2255-H27.json"));
        // Act
        Cours cours = adaptateur.rechercherCours("ift 2255", "H27").getFirst();
        // Assert
        Section section = cours.sectionsPour("H27").getFirst();
        assertThat(cours.sigle()).isEqualTo("IFT2255");
        assertThat(cours.exigence().enTexte()).isEqualTo("IFT1025");
        assertThat(section.placesRestantes()).isEqualTo(72);
        assertThat(section.misAJourLe()).isEqualTo(LocalDate.parse("2026-05-27"));
        assertThat(section.rencontres()).hasSize(4);
    }

    @Test
    @DisplayName("Copie de moins de 24 h : Planifium n'est pas appelé")
    void copieFraiche() {
        // Arrange
        copieAgeeDe(23);
        // Act
        Cours cours = adaptateur.chercherCours(List.of("IFT2255"), "H27").getFirst();
        // Assert
        assertThat(cours.copieDeSecours()).isFalse();
        verifyNoMoreInteractions(client);
    }

    @Test
    @DisplayName("T24 (échec) : Planifium en panne, la copie de 30 h sert et garde sa date")
    void copieDeSecours() {
        // Arrange
        copieAgeeDe(30);
        planifiumEnPanne();
        // Act
        Cours cours = adaptateur.chercherCours(List.of("IFT2255"), "H27").getFirst();
        // Assert
        assertThat(cours.copieDeSecours()).isTrue();
        assertThat(cours.recupereLe()).isEqualTo(LocalDateTime.parse("2027-01-07T06:00"));
    }

    @Test
    @DisplayName("T24 (échec) : en panne et sans copie, l'indisponibilité est signalée")
    void panneSansCopie() {
        // Arrange
        planifiumEnPanne();
        // Act et Assert
        assertThatThrownBy(() -> adaptateur.chercherCours(List.of("IFT2255"), "H27"))
                .isInstanceOf(SourceIndisponibleException.class);
    }

    @Test
    @DisplayName("T24 (échec) : en panne, préalables et conflits sont non vérifiables, jamais respectés")
    void verificationEnPanne() {
        // Arrange
        planifiumEnPanne();
        // Act
        List<Verdict> verdicts = adaptateur.verifierPlan("H27", List.of("IFT2105"), List.of(), Set.of(), "117510");
        // Assert
        assertThat(verdicts).extracting(Verdict::codeRegle).containsExactly(RegleEligibilite.CODE, RegleConflitHoraire.CODE);
        assertThat(verdicts).allMatch(v -> v.statut() == StatutVerdict.NON_VERIFIABLE);
    }

    @Test
    @DisplayName("T04 (nominal) : « no » devient un refus qui nomme les cours manquants")
    void prealableManquant() {
        // Act
        List<Verdict> verdicts = verifier("check-refus.json");
        // Assert
        assertThat(verdicts).filteredOn(Verdict::estBloquant).extracting(Verdict::message)
                .containsExactly("Préalable manquant pour IFT3395 : IFT2125, MAT1600, MAT1720.");
    }

    @Test
    @DisplayName("T05 (limite) : « unknown » devient A_VERIFIER avec le texte de la condition")
    void prealableInconnu() {
        // Act
        Verdict verdict = verifier("check-inconnu.json").getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.A_VERIFIER);
        assertThat(verdict.aVerifier()).containsExactly("Collège 201-203-77 et 201-105-77");
    }

    @Test
    @DisplayName("T06 (échec) : un conflit nomme les deux cours, le jour et les heures")
    void conflit() {
        // Act
        List<Verdict> verdicts = verifier("check-conflit.json");
        // Assert
        Verdict conflit = verdicts.stream().filter(Verdict::estBloquant).findFirst().orElseThrow();
        assertThat(conflit.cibles()).containsExactly("IFT2015", "IFT1800");
        assertThat(conflit.message()).contains("13:30-15:29").contains("14:30-16:29").contains("mardi");
    }

    @Test
    @DisplayName("T23 (limite) : un préalable planifié à la même session est bloquant")
    void prealableMemeSession() {
        // Act
        List<Verdict> verdicts = verifier("check-meme-session.json");
        // Assert
        assertThat(verdicts).filteredOn(Verdict::estBloquant).extracting(Verdict::message)
                .anyMatch(m -> m.contains("planifié à la même session"));
    }

    @Test
    @DisplayName("Programme : le parcours choisit ses segments et un bloc « Choix » vide reste à confirmer")
    void traductionDuProgramme() {
        // Arrange
        when(client.get(eq("/programs/117510"), any())).thenReturn(fichier("programme-117510-extrait.json"));
        // Act
        Programme programme = adaptateur.lireProgramme("117510");
        // Assert
        assertThat(programme.compteDansProgramme("IFT3395", "générale")).isTrue();
        assertThat(programme.compteDansProgramme("IFT4055", "générale")).isFalse();
        assertThat(programme.pourraitCompterAuChoix("PSY1000", "générale")).isTrue();
        assertThat(programme.pourraitCompterAuChoix("IFT1800", "générale")).isFalse();
    }

    @Test
    @DisplayName("E35 : sans analyse structurée, les préalables viennent du texte de Planifium")
    void prealablesDepuisLeTexte() {
        // Arrange
        when(client.get(any(), any())).thenReturn("""
                [{"id": "IFT2015", "name": "Structures de données", "credits": 3.0, "requirements": null,
                  "requirement_text": "prerequisite_courses :  IFT1025 et IFT1065",
                  "prerequisite_courses": ["IFT1025", "IFT1065"]}]""");
        // Act
        Cours cours = adaptateur.chercherCours(List.of("IFT2015"), "H27").getFirst();
        // Assert
        assertThat(cours.exigence().enTexte()).isEqualTo("IFT1025 et IFT1065");
    }

    @Test
    @DisplayName("E36 (limite) : une copie datée du futur est redemandée à Planifium")
    void copieDuFutur() {
        // Arrange
        copieAgeeDe(-48);
        when(client.get(any(), any())).thenReturn(fichier("cours-IFT2255-H27.json"));
        // Act
        adaptateur.chercherCours(List.of("IFT2255"), "H27");
        // Assert
        verify(client).get(eq("/courses"), any());
    }
}
