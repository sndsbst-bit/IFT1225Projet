package ca.umontreal.boussole.planifium;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import ca.umontreal.boussole.cache.CacheSources;
import ca.umontreal.boussole.cache.ReponseEnCache;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.regles.RegleConflitHoraire;
import ca.umontreal.boussole.regles.RegleEligibilite;
import ca.umontreal.boussole.regles.StatutVerdict;
import ca.umontreal.boussole.regles.Verdict;

/** Couche anticorruption : choisit entre Planifium et la copie datée, puis traduit vers le modèle de Boussole. */
@Component
public class PlanifiumAdapter implements SourceCatalogue {

    private static final String SOURCE = "Planifium";
    static final Duration FRAICHEUR = Duration.ofHours(24);

    private final ClientPlanifium client;
    private final CacheSources cache;
    private final Clock horloge;
    private final ObjectMapper json;
    private final LecteurPlanifium lecteur = new LecteurPlanifium();

    public PlanifiumAdapter(ClientPlanifium client, CacheSources cache, Clock horloge, ObjectMapper json) {
        this.client = client;
        this.cache = cache;
        this.horloge = horloge;
        this.json = json;
    }

    /** Une réponse, sa date, et si elle remplace une source muette. */
    private record Lecture(JsonNode contenu, LocalDateTime date, boolean deSecours) {
    }

    @Override
    public List<Cours> rechercherCours(String texte, String session) {
        String propre = texte.trim();
        String compact = normaliserSigle(propre);
        if (estSigleComplet(compact)) {
            return chercherCours(List.of(compact), session);
        }
        Map<String, String> parametres = parametresCours(session);
        parametres.put(compact.matches("[A-Z]{3}\\d{0,4}") ? "sigle" : "name",
                compact.matches("[A-Z]{3}\\d{0,4}") ? compact : propre);
        parametres.put("limit", "30");
        Lecture lecture = lire("recherche:" + session + ":" + propre.toLowerCase(Locale.ROOT), "/courses", parametres);
        List<Cours> cours = new ArrayList<>();
        lecture.contenu().forEach(n -> cours.add(lecteur.cours(n, lecture.date(), lecture.deSecours())));
        return cours;
    }

    /** Chaque cours a sa propre copie : la panne d'une requête n'efface pas les autres. */
    @Override
    public List<Cours> chercherCours(Collection<String> sigles, String session) {
        Map<String, Cours> trouves = new LinkedHashMap<>();
        List<String> aDemander = new ArrayList<>();
        for (String sigle : sigles) {
            Optional<ReponseEnCache> copie = cache.relire(cleCours(sigle, session)).filter(this::estFraiche);
            if (copie.isPresent()) {
                trouves.put(sigle, versCours(copie.get(), false));
            } else {
                aDemander.add(sigle);
            }
        }
        if (aDemander.isEmpty()) {
            return List.copyOf(trouves.values());
        }
        try {
            Map<String, String> parametres = parametresCours(session);
            parametres.put("courses_sigle", String.join(",", aDemander));
            for (JsonNode n : analyser(client.get("/courses", parametres))) {
                String sigle = n.path("id").asText();
                trouves.put(sigle, versCours(cache.enregistrer(cleCours(sigle, session), SOURCE, n.toString()), false));
            }
        } catch (SourceIndisponibleException panne) {
            for (String sigle : aDemander) {
                cache.relire(cleCours(sigle, session)).ifPresent(c -> trouves.put(sigle, versCours(c, true)));
            }
            if (trouves.isEmpty()) {
                throw panne;
            }
        }
        return List.copyOf(trouves.values());
    }

    @Override
    public Programme lireProgramme(String id) {
        Lecture lecture = lire("programme:" + id, "/programs/" + id, Map.of());
        return lecteur.programme(lecture.contenu(), lecture.date());
    }

    @Override
    public List<Verdict> verifierPlan(String session, List<String> sigles, List<String> sections,
                                      Set<String> reussis, String programmeId) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("semester", session);
        corps.put("courses", sigles);
        corps.put("sections", sections);
        corps.put("checks", List.of("eligibility", "conflicts"));
        corps.put("completed_courses", reussis);
        corps.put("program_id", programmeId);
        try {
            return lecteur.verdicts(analyser(client.post("/courseplan/check", json.writeValueAsString(corps))));
        } catch (SourceIndisponibleException | RequeteInvalideException e) {
            return List.of(
                    Verdict.de(RegleEligibilite.CODE, StatutVerdict.NON_VERIFIABLE,
                            "Préalables non vérifiables : Planifium ne répond pas."),
                    Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.NON_VERIFIABLE,
                            "Conflits d'horaire non vérifiables : Planifium ne répond pas."));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** « ift 2255 » et « IFT-2255 » deviennent IFT2255. */
    public static String normaliserSigle(String texte) {
        return texte.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public static boolean estSigleComplet(String sigle) {
        return sigle.matches("[A-Z]{3,4}\\d{4,5}[A-Z]?");
    }

    private Lecture lire(String cle, String chemin, Map<String, String> parametres) {
        Optional<ReponseEnCache> copie = cache.relire(cle);
        if (copie.filter(this::estFraiche).isPresent()) {
            return new Lecture(analyser(copie.get().getContenuJson()), copie.get().getRecupereeLe(), false);
        }
        try {
            String reponse = client.get(chemin, parametres);
            JsonNode contenu = analyser(reponse);
            return new Lecture(contenu, cache.enregistrer(cle, SOURCE, reponse).getRecupereeLe(), false);
        } catch (SourceIndisponibleException panne) {
            ReponseEnCache secours = copie.orElseThrow(() -> panne);
            return new Lecture(analyser(secours.getContenuJson()), secours.getRecupereeLe(), true);
        }
    }

    private Cours versCours(ReponseEnCache copie, boolean deSecours) {
        return lecteur.cours(analyser(copie.getContenuJson()), copie.getRecupereeLe(), deSecours);
    }

    private boolean estFraiche(ReponseEnCache copie) {
        Duration age = copie.age(LocalDateTime.now(horloge));
        // Une copie datée du futur (horloge de démonstration remise à zéro) est à refaire.
        return !age.isNegative() && age.compareTo(FRAICHEUR) < 0;
    }

    private JsonNode analyser(String texte) {
        try {
            return json.readTree(texte);
        } catch (JsonProcessingException e) {
            throw new SourceIndisponibleException("Réponse illisible de Planifium.", e);
        }
    }

    private static String cleCours(String sigle, String session) {
        return "cours:" + session + ":" + sigle;
    }

    private static Map<String, String> parametresCours(String session) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("response_level", "full");
        p.put("include_schedule", "true");
        p.put("schedule_semester", session);
        return p;
    }

    static String joindre(Collection<String> textes) {
        return textes.stream().collect(Collectors.joining(", "));
    }
}
