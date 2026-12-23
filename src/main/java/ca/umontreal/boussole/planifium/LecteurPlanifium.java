package ca.umontreal.boussole.planifium;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;

import ca.umontreal.boussole.catalogue.Bloc;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.Exigence;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceAuMoins;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceCours;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceCredits;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceManuelle;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceToutes;
import ca.umontreal.boussole.catalogue.Exigence.ExigenceUneParmi;
import ca.umontreal.boussole.catalogue.Parcours;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Rencontre;
import ca.umontreal.boussole.catalogue.Saison;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.catalogue.Segment;
import ca.umontreal.boussole.catalogue.StatutAnalyse;
import ca.umontreal.boussole.catalogue.TypeBloc;
import ca.umontreal.boussole.regles.RegleConflitHoraire;
import ca.umontreal.boussole.regles.RegleEligibilite;
import ca.umontreal.boussole.regles.StatutVerdict;
import ca.umontreal.boussole.regles.Verdict;

/** Traduction pure du JSON de Planifium vers le modèle de Boussole. Aucun appel réseau. */
class LecteurPlanifium {

    Cours cours(JsonNode n, LocalDateTime recupereLe, boolean deSecours) {
        JsonNode exigences = n.path("requirements");
        List<Section> sections = new ArrayList<>();
        for (JsonNode horaire : n.path("schedules")) {
            LocalDate majLe = horaire.path("updated_at").isTextual() ? LocalDate.parse(horaire.path("updated_at").asText()) : null;
            for (JsonNode s : horaire.path("sections")) {
                sections.add(section(s, horaire.path("semester").asText(), majLe));
            }
        }
        return new Cours(n.path("id").asText(), n.path("name").asText(), n.path("credits").asDouble(),
                n.path("description").asText(""), saisons(n.path("available_terms")),
                prealables(n), StatutAnalyse.depuis(exigences.path("status").asText()),
                sections, recupereLe, deSecours);
    }

    /** Sans analyse structurée (requirements nul), on affiche le texte brut de Planifium. */
    private Exigence prealables(JsonNode n) {
        if (n.path("requirements").isObject()) {
            return exigence(n.path("requirements").path("prerequisites"));
        }
        for (String ligne : n.path("requirement_text").asText("").split("\\n")) {
            if (ligne.startsWith("prerequisite_courses")) {
                return new ExigenceManuelle(ligne.substring(ligne.indexOf(':') + 1).trim());
            }
        }
        List<String> sigles = new ArrayList<>();
        n.path("prerequisite_courses").forEach(s -> sigles.add(s.asText()));
        return sigles.isEmpty() ? null : new ExigenceManuelle(String.join(", ", sigles));
    }

    private Section section(JsonNode s, String session, LocalDate majLe) {
        List<Rencontre> rencontres = new ArrayList<>();
        for (JsonNode m : s.path("meetings")) {
            for (JsonNode p : m.path("periods")) {
                rencontres.add(new Rencontre(m.path("kind").asText(), DayOfWeek.of(m.path("weekday").asInt()),
                        LocalTime.parse(m.path("start_time").asText()), LocalTime.parse(m.path("end_time").asText()),
                        p.path("mode").asText(), LocalDate.parse(p.path("start_date").asText()),
                        LocalDate.parse(p.path("end_date").asText())));
            }
        }
        return new Section(s.path("id").asText(), s.path("name").asText(), session, entier(s.path("capacity")),
                entier(s.path("enrolled")), s.path("synthetic").asBoolean(), majLe, rencontres);
    }

    /** Un type de nœud inconnu devient une condition à vérifier : jamais une condition oubliée. */
    Exigence exigence(JsonNode n) {
        if (n.isMissingNode() || n.isNull()) {
            return null;
        }
        return switch (n.path("type").asText()) {
            case "course" -> new ExigenceCours(n.path("id").asText());
            case "all" -> new ExigenceToutes(items(n));
            case "any" -> new ExigenceUneParmi(items(n));
            case "at_least" -> new ExigenceAuMoins(n.path("count").asInt(), items(n));
            case "credits" -> new ExigenceCredits(n.path("min").asInt(), portee(n.path("scope")));
            case "manual" -> new ExigenceManuelle(n.path("text").asText());
            case "gpa" -> new ExigenceManuelle("Moyenne cumulative d'au moins " + n.path("min").asText());
            case "program" -> new ExigenceManuelle("Être inscrit au programme " + PlanifiumAdapter.joindre(textes(n.path("ids"))));
            default -> new ExigenceManuelle("Condition particulière : voir le répertoire des cours");
        };
    }

    private List<Exigence> items(JsonNode n) {
        List<Exigence> items = new ArrayList<>();
        n.path("items").forEach(i -> items.add(exigence(i)));
        return items;
    }

    private String portee(JsonNode scope) {
        if (!textes(scope.path("prefixes")).isEmpty()) {
            return "de sigle " + PlanifiumAdapter.joindre(textes(scope.path("prefixes")));
        }
        if (!textes(scope.path("programs")).isEmpty()) {
            return "dans le programme";
        }
        return scope.path("text").asText("");
    }

    Programme programme(JsonNode n, LocalDateTime recupereLe) {
        List<Segment> segments = new ArrayList<>();
        for (JsonNode s : n.path("segments")) {
            List<Bloc> blocs = new ArrayList<>();
            for (JsonNode b : s.path("blocs")) {
                String nom = b.path("name").asText("").isBlank() ? b.path("id").asText() : b.path("name").asText();
                blocs.add(new Bloc(b.path("id").asText(), nom, TypeBloc.depuis(b.path("type").asText()),
                        b.path("min").asDouble(), b.path("max").asDouble(), textes(b.path("courses"))));
            }
            segments.add(new Segment(s.path("id").asText(), s.path("name").asText(), blocs));
        }
        List<Parcours> parcours = new ArrayList<>();
        for (JsonNode p : n.path("paths")) {
            parcours.add(new Parcours(p.path("title").isNull() ? null : p.path("title").asText(),
                    p.path("kind").asText(), textes(p.path("segments"))));
        }
        return new Programme(n.path("id").asText(), n.path("name").asText(), segments, parcours, recupereLe);
    }

    /** Réponse de courseplan/check : yes, no et unknown deviennent des verdicts expliqués. */
    List<Verdict> verdicts(JsonNode n) {
        List<Verdict> verdicts = new ArrayList<>();
        for (JsonNode c : n.path("courses")) {
            verdicts.add(eligibilite(c.path("id").asText(), c.path("eligibility")));
        }
        for (JsonNode i : n.path("issues")) {
            verdicts.add(new Verdict(RegleEligibilite.CODE, StatutVerdict.BLOQUANTE, i.path("message").asText() + ".",
                    List.of(), textes(i.path("courses"))));
        }
        for (JsonNode c : n.path("conflicts")) {
            verdicts.add(conflit(c));
        }
        for (String sigle : textes(n.path("unselected"))) {
            verdicts.add(Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.AVERTISSEMENT,
                    "Aucune section choisie pour " + sigle + " : conflits non vérifiés.", sigle));
        }
        for (JsonNode w : n.path("warnings")) {
            String a = sigleDeSection(w.path("a").asText());
            String b = sigleDeSection(w.path("b").asText());
            verdicts.add(Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.AVERTISSEMENT,
                    "Examens de %s et %s le même jour (%s).".formatted(a, b, w.path("date").asText()), a, b));
        }
        for (JsonNode m : n.path("missing_choices")) {
            String sigle = sigleDeSection(m.path("section").asText());
            verdicts.add(Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.A_VERIFIER, sigle
                    + " demande de choisir un groupe (" + PlanifiumAdapter.joindre(textes(m.path("kinds")))
                    + ") : son horaire n'est pas vérifié ici.", sigle));
        }
        if (n.path("conflicts").isEmpty()) {
            verdicts.add(Verdict.de(RegleConflitHoraire.CODE,
                    n.path("selected").isEmpty() ? StatutVerdict.NON_VERIFIABLE : StatutVerdict.RESPECTEE,
                    n.path("selected").isEmpty() ? "Aucun horaire publié : conflits non vérifiables." : "Aucun conflit d'horaire."));
        }
        return verdicts;
    }

    private Verdict eligibilite(String sigle, JsonNode e) {
        List<String> aVerifier = textes(e.path("to_verify"));
        List<String> manquants = new ArrayList<>(textes(e.path("missing_courses")));
        manquants.addAll(textes(e.path("unmet")));
        List<String> concomitants = textes(e.path("concomitants"));
        return switch (e.path("status").asText()) {
            case "yes" -> concomitants.isEmpty()
                    ? Verdict.de(RegleEligibilite.CODE, StatutVerdict.RESPECTEE, "Préalables de " + sigle + " satisfaits.", sigle)
                    : new Verdict(RegleEligibilite.CODE, StatutVerdict.AVERTISSEMENT, "À suivre en même temps que "
                            + sigle + " : " + PlanifiumAdapter.joindre(concomitants) + ".", List.of(), List.of(sigle));
            case "no" -> Verdict.de(RegleEligibilite.CODE, StatutVerdict.BLOQUANTE,
                    "Préalable manquant pour " + sigle + " : " + PlanifiumAdapter.joindre(manquants) + ".", sigle);
            default -> new Verdict(RegleEligibilite.CODE, StatutVerdict.A_VERIFIER,
                    "Préalables de " + sigle + " à vérifier : " + PlanifiumAdapter.joindre(aVerifier) + ".",
                    aVerifier, List.of(sigle));
        };
    }

    private Verdict conflit(JsonNode c) {
        String a = sigleDeSection(c.path("a").asText());
        String b = sigleDeSection(c.path("b").asText());
        String quoi = "exam".equals(c.path("kind").asText()) ? "Conflit d'examen" : "Conflit d'horaire";
        return Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.BLOQUANTE, "%s entre %s (%s) et %s (%s)%s.".formatted(
                quoi, a, c.path("a_time").asText(), b, c.path("b_time").asText(), jour(c.path("day").asText(""))), a, b);
    }

    private static String jour(String code) {
        return switch (code) {
            case "Lu" -> " le lundi";
            case "Ma" -> " le mardi";
            case "Me" -> " le mercredi";
            case "Je" -> " le jeudi";
            case "Ve" -> " le vendredi";
            case "Sa" -> " le samedi";
            case "De" -> " le dimanche";
            default -> "";
        };
    }

    /** H27IFT2015A → IFT2015. */
    static String sigleDeSection(String sectionId) {
        return sectionId.replaceFirst("^[AHE]\\d{2}([A-Z]{3,4}\\d{4,5}).*$", "$1");
    }

    private static Set<Saison> saisons(JsonNode termes) {
        Set<Saison> saisons = EnumSet.noneOf(Saison.class);
        if (termes.path("autumn").asBoolean()) {
            saisons.add(Saison.AUTOMNE);
        }
        if (termes.path("winter").asBoolean()) {
            saisons.add(Saison.HIVER);
        }
        if (termes.path("summer").asBoolean()) {
            saisons.add(Saison.ETE);
        }
        return saisons;
    }

    private static Integer entier(JsonNode n) {
        return n.isNumber() ? n.asInt() : null;
    }

    private static List<String> textes(JsonNode tableau) {
        List<String> textes = new ArrayList<>();
        tableau.forEach(t -> textes.add(t.isTextual() ? t.asText() : t.toString()));
        return textes;
    }
}
