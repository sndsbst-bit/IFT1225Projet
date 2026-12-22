package ca.umontreal.boussole.synchro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.profil.CoursReussi;

class ReleveFichierAdapterTest {

    private final ReleveFichierAdapter adaptateur = new ReleveFichierAdapter(new ObjectMapper());

    @Test
    @DisplayName("T02 (nominal) : un cours échoué ou abandonné n'est pas importé comme réussi")
    void coursNonReussis() {
        // Arrange
        String releve = """
                {"matricule": "20000001", "programmeId": "117510", "cours": [
                  {"sigle": "IFT1025", "credits": 3, "note": "A-"},
                  {"sigle": "MAT1600", "credits": 4, "note": "E"},
                  {"sigle": "IFT2105", "credits": 3, "note": "ABA"}]}""";
        // Act
        DossierImporte dossier = adaptateur.lireDossier(releve);
        // Assert
        assertThat(dossier.coursReussis()).containsExactly(new CoursReussi("IFT1025", 3));
    }

    @Test
    @DisplayName("T03 (échec) : un fichier qui n'est pas du JSON est refusé avec un message clair")
    void pasDuJson() {
        // Act et Assert
        assertThatThrownBy(() -> adaptateur.lireDossier("Relevé de notes.pdf"))
                .isInstanceOf(RequeteInvalideException.class).hasMessageContaining("JSON");
    }

    @Test
    @DisplayName("T03 (échec) : un seul cours invalide refuse tout le relevé")
    void coursInvalide() {
        // Arrange
        String releve = """
                {"matricule": "20000001", "programmeId": "117510", "cours": [
                  {"sigle": "IFT1025", "credits": 3, "note": "A"}, {"sigle": "???", "credits": 3, "note": "A"}]}""";
        // Act et Assert
        assertThatThrownBy(() -> adaptateur.lireDossier(releve)).isInstanceOf(RequeteInvalideException.class);
    }
}
