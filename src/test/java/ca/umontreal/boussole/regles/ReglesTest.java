package ca.umontreal.boussole.regles;

import static ca.umontreal.boussole.JeuxDEssai.cours;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.ift2015;
import static ca.umontreal.boussole.JeuxDEssai.ift2105;
import static ca.umontreal.boussole.JeuxDEssai.ift2255Complet;
import static ca.umontreal.boussole.JeuxDEssai.limiteAbandon;
import static ca.umontreal.boussole.JeuxDEssai.limiteModification;
import static ca.umontreal.boussole.JeuxDEssai.parametres;
import static ca.umontreal.boussole.JeuxDEssai.planAvec;
import static ca.umontreal.boussole.JeuxDEssai.profil;
import static ca.umontreal.boussole.JeuxDEssai.programme;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.JeuxDEssai;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.echeances.TypeEcheance;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.profil.ProfilEtudiant;

/** Chaque règle est testée seule ; Planifium et les dépôts sont des doublures. */
class ReglesTest {

    private static ContexteVerification contexte(Operation operation, ProfilEtudiant profil, Programme programme,
                                                 Cours... cours) {
        return new ContexteVerification(operation, planAvec(cours), profil, programme,
                Stream.of(cours).collect(Collectors.toMap(Cours::sigle, Function.identity())), Set.of(), null);
    }

    private static ContexteVerification ajout(Cours... cours) {
        return contexte(Operation.AJOUT_COURS, profil(), programme(), cours);
    }

    private static SourceCatalogue planifiumRepond(Verdict... verdicts) {
        SourceCatalogue source = mock(SourceCatalogue.class);
        when(source.verifierPlan(any(), any(), any(), any(), any())).thenReturn(List.of(verdicts));
        return source;
    }

    private static RegleEcheance regleEcheanceAu(String date) {
        EcheanceRepository depot = mock(EcheanceRepository.class);
        when(depot.findBySessionAndType("A26", TypeEcheance.MODIFICATION_SANS_FRAIS)).thenReturn(Optional.of(limiteModification()));
        when(depot.findBySessionAndType("A26", TypeEcheance.ABANDON_AVEC_FRAIS)).thenReturn(Optional.of(limiteAbandon()));
        return new RegleEcheance(depot, horlogeAu(date));
    }

    @Test
    @DisplayName("T13 (limite) : 18 crédits est accepté")
    void plafondAtteint() {
        // Arrange
        ReglePlafondCredits regle = new ReglePlafondCredits(parametres());
        ContexteVerification contexte = ajout(cours("IFT2015"), cours("IFT2035"), cours("IFT2105"), cours("IFT3225"),
                cours("IFT2905"), cours("COM1500"));
        // Act
        List<Verdict> verdicts = regle.evaluer(contexte);
        // Assert
        assertThat(verdicts).extracting(Verdict::statut).containsExactly(StatutVerdict.RESPECTEE);
    }

    @Test
    @DisplayName("T13 (limite) : 21 crédits est refusé et le message nomme le plafond")
    void plafondDepasse() {
        // Arrange
        ReglePlafondCredits regle = new ReglePlafondCredits(parametres());
        ContexteVerification contexte = ajout(cours("IFT2015"), cours("IFT2035"), cours("IFT2105"), cours("IFT3225"),
                cours("IFT2905"), cours("COM1500"), cours("FINA10200"));
        // Act
        Verdict verdict = regle.evaluer(contexte).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.BLOQUANTE);
        assertThat(verdict.message()).contains("21 crédits").contains("plafond de 18");
    }

    @Test
    @DisplayName("T11 (limite) : à 6 crédits, il en manque 6 et la conséquence est affichée")
    void sousLeTempsPlein() {
        // Arrange
        RegleTempsPlein regle = new RegleTempsPlein(parametres());
        ContexteVerification contexte = ajout(cours("IFT2015"), cours("IFT2035"));
        // Act
        Verdict verdict = regle.evaluer(contexte).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.AVERTISSEMENT);
        assertThat(verdict.message()).contains("manque 6 crédits").contains("aide financière");
    }

    @Test
    @DisplayName("T11 (limite) : à 12 crédits, aucun avertissement")
    void tempsPleinAtteint() {
        // Arrange
        RegleTempsPlein regle = new RegleTempsPlein(parametres());
        ContexteVerification contexte = ajout(cours("IFT2015"), cours("IFT2035"), cours("IFT2105"), cours("COM1500"));
        // Act
        Verdict verdict = regle.evaluer(contexte).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.RESPECTEE);
    }

    @Test
    @DisplayName("T03 (échec) : un dossier saisi à la main est signalé dans le verdict des préalables")
    void eligibiliteSurDossierNonVerifie() {
        // Arrange
        ProfilEtudiant saisi = new ProfilEtudiant("camille", "20000001", "117510", null);
        saisi.remplacerParSaisie(JeuxDEssai.coursReussis("IFT1025", "IFT1065"));
        RegleEligibilite regle = new RegleEligibilite(planifiumRepond(
                Verdict.de(RegleEligibilite.CODE, StatutVerdict.RESPECTEE, "Préalables satisfaits.", "IFT2015")));
        // Act
        Verdict verdict = regle.evaluer(contexte(Operation.AJOUT_COURS, saisi, programme(), ift2015())).getFirst();
        // Assert
        assertThat(verdict.message()).contains("sur dossier non vérifié");
    }

    @Test
    @DisplayName("Ajout : éligibilité et conflits partagent un seul appel à Planifium")
    void unSeulAppelAPlanifium() {
        // Arrange
        SourceCatalogue source = planifiumRepond();
        ContexteVerification contexte = ajout(ift2015());
        MoteurRegles moteur = new MoteurRegles(List.of(new RegleEligibilite(source), new RegleConflitHoraire(source)));
        // Act
        moteur.verifier(contexte);
        // Assert
        verify(source, times(1)).verifierPlan(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("T06 (échec) : un conflit bloque et propose la section B")
    void conflitProposeUneAutreSection() {
        // Arrange
        RegleConflitHoraire regle = new RegleConflitHoraire(planifiumRepond(Verdict.de(RegleConflitHoraire.CODE,
                StatutVerdict.BLOQUANTE, "Conflit d'horaire entre IFT2015 et IFT2105.", "IFT2015", "IFT2105")));
        // Act
        Verdict verdict = regle.evaluer(ajout(ift2015(), ift2105())).getFirst();
        // Assert
        assertThat(verdict.estBloquant()).isTrue();
        assertThat(verdict.message()).contains("Sections sans conflit : IFT2105 B");
    }

    @Test
    @DisplayName("T07 (nominal) : un cours hors programme donne un avertissement, pas un refus")
    void horsProgramme() {
        // Arrange
        RegleRattachementProgramme regle = new RegleRattachementProgramme();
        // Act
        Verdict verdict = regle.evaluer(ajout(cours("FINA10200"))).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.AVERTISSEMENT);
        assertThat(verdict.message()).contains("ne compte dans aucun bloc").contains("Autorisation");
    }

    @Test
    @DisplayName("T24 (échec) : sans structure de programme, le rattachement est non vérifiable")
    void rattachementNonVerifiable() {
        // Arrange
        RegleRattachementProgramme regle = new RegleRattachementProgramme();
        // Act
        Verdict verdict = regle.evaluer(contexte(Operation.AJOUT_COURS, profil(), null, cours("IFT2105"))).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.NON_VERIFIABLE);
    }

    @Test
    @DisplayName("T09 (échec) : un cours complet donne un avertissement daté et propose le même bloc")
    void coursComplet() {
        // Arrange
        RegleCapaciteCours regle = new RegleCapaciteCours();
        // Act
        Verdict verdict = regle.evaluer(ajout(ift2255Complet())).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.AVERTISSEMENT);
        assertThat(verdict.message()).contains("complet selon les données du 2026-09-07").contains("IFT2035");
    }

    @Test
    @DisplayName("T10 (échec) : une offre encadrée pleine est refusée")
    void offrePleine() {
        // Arrange
        OffreEncadree p1 = JeuxDEssai.p1();
        p1.prendrePlace("x");
        p1.prendrePlace("y");
        ContexteVerification contexte = ContexteVerification.pourOffre(Operation.DEMANDE, planAvec(), profil(), p1);
        // Act
        Verdict verdict = new RegleCapaciteOffre().evaluer(contexte).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.BLOQUANTE);
    }

    @Test
    @DisplayName("T22 (échec) : 60 crédits requis, 30 acquis")
    void creditsInsuffisants() {
        // Arrange
        ContexteVerification contexte = ContexteVerification.pourOffre(Operation.DEMANDE, planAvec(), profil(), JeuxDEssai.p3());
        // Act
        Verdict verdict = new RegleAdmissibiliteOffre().evaluer(contexte).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.BLOQUANTE);
        assertThat(verdict.message()).contains("60 crédits requis, 30 acquis");
    }

    @Test
    @DisplayName("T14 (limite) : le jour de la date limite, l'ajout est permis")
    void ajoutLeDernierJour() {
        // Arrange
        RegleEcheance regle = regleEcheanceAu("2026-09-16");
        // Act
        Verdict verdict = regle.evaluer(ajout(ift2015())).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.RESPECTEE);
    }

    @Test
    @DisplayName("T14 (limite) : le lendemain, l'ajout est refusé avec la date et la conséquence")
    void ajoutTropTard() {
        // Arrange
        RegleEcheance regle = regleEcheanceAu("2026-09-17");
        // Act
        Verdict verdict = regle.evaluer(ajout(ift2015())).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.BLOQUANTE);
        assertThat(verdict.message()).contains("2026-09-16").contains("n'est plus possible");
    }

    @Test
    @DisplayName("T27 (limite) : le retrait reste possible avec frais jusqu'au jour de la limite d'abandon")
    void retraitAvecFrais() {
        // Arrange
        RegleEcheance regle = regleEcheanceAu("2026-11-06");
        // Act
        Verdict verdict = regle.evaluer(contexte(Operation.RETRAIT, profil(), programme(), ift2015())).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.AVERTISSEMENT);
        assertThat(verdict.message()).contains("Frais dus et mention au relevé");
    }

    @Test
    @DisplayName("T27 (échec) : après la limite d'abandon, le retrait est refusé")
    void retraitTropTard() {
        // Arrange
        RegleEcheance regle = regleEcheanceAu("2026-11-07");
        // Act
        Verdict verdict = regle.evaluer(contexte(Operation.RETRAIT, profil(), programme(), ift2015())).getFirst();
        // Assert
        assertThat(verdict.statut()).isEqualTo(StatutVerdict.BLOQUANTE);
    }
}
