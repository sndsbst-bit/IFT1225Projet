package ca.umontreal.boussole.synchro;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.planifium.PlanifiumAdapter;
import ca.umontreal.boussole.profil.CoursReussi;

/** Lit un relevé de notes JSON (remplace l'accès à Synchro). Tout le fichier est validé avant d'être utilisé. */
@Component
public class ReleveFichierAdapter implements SourceDossier {

    /** Échec, abandon ou cours en cours : le cours n'est pas réussi. */
    private static final Set<String> NOTES_SANS_REUSSITE = Set.of("E", "F", "ABA", "ABN", "W", "");

    private final ObjectMapper json;

    public ReleveFichierAdapter(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public DossierImporte lireDossier(String contenu) {
        JsonNode racine = analyser(contenu);
        String matricule = texteObligatoire(racine, "matricule");
        String programme = texteObligatoire(racine, "programmeId");
        if (!racine.path("cours").isArray() || racine.path("cours").isEmpty()) {
            throw new RequeteInvalideException("Relevé illisible : la liste « cours » est absente ou vide.");
        }
        Map<String, CoursReussi> reussis = new LinkedHashMap<>();
        for (JsonNode c : racine.path("cours")) {
            String sigle = PlanifiumAdapter.normaliserSigle(texteObligatoire(c, "sigle"));
            if (!PlanifiumAdapter.estSigleComplet(sigle)) {
                throw new RequeteInvalideException("Relevé illisible : « " + sigle + " » n'est pas un sigle de cours.");
            }
            if (!c.path("credits").isNumber() || c.path("credits").asDouble() < 0) {
                throw new RequeteInvalideException("Relevé illisible : crédits absents pour " + sigle + ".");
            }
            if (!NOTES_SANS_REUSSITE.contains(c.path("note").asText("").trim().toUpperCase())) {
                reussis.put(sigle, new CoursReussi(sigle, c.path("credits").asDouble()));
            }
        }
        return new DossierImporte(matricule, programme, List.copyOf(reussis.values()));
    }

    private JsonNode analyser(String contenu) {
        try {
            JsonNode racine = json.readTree(contenu == null ? "" : contenu);
            if (racine == null || !racine.isObject()) {
                throw new RequeteInvalideException("Relevé illisible : un objet JSON est attendu.");
            }
            return racine;
        } catch (JsonProcessingException e) {
            throw new RequeteInvalideException("Relevé illisible : le fichier n'est pas du JSON valide.");
        }
    }

    private static String texteObligatoire(JsonNode n, String champ) {
        String valeur = n.path(champ).asText("").trim();
        if (valeur.isEmpty()) {
            throw new RequeteInvalideException("Relevé illisible : le champ « " + champ + " » est absent.");
        }
        return valeur;
    }
}
