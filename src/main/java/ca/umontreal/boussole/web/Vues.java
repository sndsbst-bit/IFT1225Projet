package ca.umontreal.boussole.web;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import ca.umontreal.boussole.catalogue.Bloc;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Rencontre;
import ca.umontreal.boussole.catalogue.Repere;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.demandes.Demande;
import ca.umontreal.boussole.demandes.Entente;
import ca.umontreal.boussole.demandes.EvenementDemande;
import ca.umontreal.boussole.demandes.IndicateurDisponibilite;
import ca.umontreal.boussole.planification.ElementPlan;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.planification.ProgressionBloc;
import ca.umontreal.boussole.profil.CoursReussi;
import ca.umontreal.boussole.profil.ProfilEtudiant;
import ca.umontreal.boussole.regles.Verdict;

/** Ce qui est présenté (B4) : les objets envoyés au navigateur, distincts des objets conservés. */
public final class Vues {

    private Vues() {
    }

    public record SectionVue(String id, String nom, List<String> horaire, Integer placesRestantes, Integer capacite,
                             boolean complete, LocalDate placesDu) {
        static SectionVue de(Section s) {
            return new SectionVue(s.id(), s.nom(),
                    s.rencontres().stream().map(Vues::enTexte).distinct().toList(),
                    s.placesRestantes(), s.capacite(), s.estComplete(), s.misAJourLe());
        }
    }

    public record CoursVue(String sigle, String titre, double credits, String description, String prealables,
                           List<String> aVerifier, String bloc, boolean dejaReussi, List<SectionVue> sections,
                           LocalDateTime donneesDu, boolean copieDeSecours) {
        static CoursVue de(Cours c, String session, Programme programme, ProfilEtudiant profil) {
            List<Bloc> blocs = programme == null || profil == null ? List.of()
                    : programme.blocsContenant(c.sigle(), profil.getParcours());
            return new CoursVue(c.sigle(), c.titre(), c.credits(), c.description(),
                    c.exigence() == null ? null : c.exigence().enTexte(),
                    c.exigence() == null ? List.of() : c.exigence().textesAVerifier().stream()
                            .filter(t -> !t.equals(c.exigence().enTexte())).toList(),
                    blocs.isEmpty() ? null : blocs.getFirst().nom(),
                    profil != null && profil.aReussi(c.sigle()),
                    c.sectionsPour(session).stream().map(SectionVue::de).toList(), c.recupereLe(), c.copieDeSecours());
        }
    }

    public record OffreVue(UUID id, String type, String titre, String domaine, String session, double credits,
                           int creditsMinimum, int capacite, int delaiReponseJours, String etat, String responsable,
                           boolean exigeDemande, IndicateurDisponibilite indicateur) {
        static OffreVue de(OffreEncadree o, IndicateurDisponibilite indicateur) {
            return new OffreVue(o.getId(), o.getType().name(), o.getTitre(), o.getDomaine(), o.getSession(),
                    o.getCredits(), o.getCreditsMinimum(), o.getCapacite(), o.getDelaiReponseJours(),
                    o.getEtat().name(), o.getResponsableNom(), o.getType().exigeDemande(), indicateur);
        }
    }

    public record RechercheVue(List<CoursVue> cours, List<OffreVue> offres, LocalDateTime donneesDu,
                               String avertissement) {
    }

    public record ElementVue(UUID id, String sigle, String sectionId, String titre, double credits, String etat,
                             boolean credite, String mention) {
        static ElementVue de(ElementPlan e) {
            return new ElementVue(e.getId(), e.getSigle(), e.getSectionId(), e.getTitre(), e.getCredits(),
                    e.getEtat().name(), e.estCredite(), e.getMention());
        }
    }

    public record PlanVue(UUID id, String session, String statut, double totalCredits, List<ElementVue> elements,
                          List<ProgressionBloc> progression) {
        static PlanVue de(PlanDeSession p, List<ProgressionBloc> progression) {
            return new PlanVue(p.getId(), p.getSession(), p.getStatut().name(), p.totalCredits(),
                    p.getElements().stream().map(ElementVue::de).toList(), progression);
        }
    }

    public record ResultatPlanVue(boolean applique, List<Verdict> verdicts, PlanVue plan) {
    }

    public record ProfilVue(String matricule, String programmeId, String parcours, List<CoursReussi> coursReussis,
                            double creditsAcquis, String provenance, boolean verifie, LocalDateTime importeLe) {
        static ProfilVue de(ProfilEtudiant p) {
            return new ProfilVue(p.getMatricule(), p.getProgrammeId(), p.getParcours(),
                    p.getCoursReussis().stream().sorted((a, b) -> a.sigle().compareTo(b.sigle())).toList(),
                    p.getCreditsAcquis(), p.getProvenance().name(), p.estVerifie(), p.getImporteLe());
        }
    }

    public record EntenteVue(UUID id, String sujet, double credits, String etat, String motifRefus) {
        static EntenteVue de(Entente e) {
            return e == null ? null : new EntenteVue(e.getId(), e.getSujet(), e.getCredits(), e.getEtat().name(), e.getMotifRefus());
        }
    }

    public record DemandeVue(UUID id, UUID offreId, String offreTitre, String responsable, String etudiant,
                             String message, String etat, LocalDate envoyeeLe, LocalDate echeanceReponse,
                             long joursRestants, boolean relanceUtilisee, boolean rappelEnvoye, String motifRefus,
                             List<EvenementDemande> historique, EntenteVue entente) {
        static DemandeVue de(Demande d, OffreEncadree o, Entente entente, LocalDate aujourdhui) {
            return new DemandeVue(d.getId(), d.getOffreId(), o.getTitre(), o.getResponsableNom(), d.getEtudiantNom(),
                    d.getMessage(), d.getEtat().name(), d.getEnvoyeeLe(), d.getEcheanceReponse(),
                    d.joursRestants(aujourdhui), d.isRelanceUtilisee(), d.isRappelEnvoye(), d.getMotifRefus(),
                    d.getHistorique(), EntenteVue.de(entente));
        }
    }

    public record ResultatDemandeVue(DemandeVue demande, List<Verdict> verdicts, List<OffreVue> equivalentes) {
    }

    /** Sans auteur : un repère publié reste anonyme (EX-15). */
    public record RepereVue(UUID id, String cible, String texte, String statut, LocalDate expireLe) {
        static RepereVue de(Repere r) {
            return new RepereVue(r.getId(), r.getCible(), r.getTexte(), r.getStatut().name(), r.getExpireLe());
        }
    }

    /** Planifium publie des fins comme 15:29 : on affiche 15 h 30. */
    static String enTexte(Rencontre r) {
        LocalTime fin = r.fin().getMinute() % 10 == 9 ? r.fin().plusMinutes(1) : r.fin();
        return jour(r.jour()) + " " + heure(r.debut()) + " à " + heure(fin) + " (" + r.type() + ")";
    }

    private static String heure(LocalTime h) {
        return h.getHour() + " h" + (h.getMinute() == 0 ? "" : " %02d".formatted(h.getMinute()));
    }

    private static String jour(DayOfWeek j) {
        return switch (j) {
            case MONDAY -> "lundi";
            case TUESDAY -> "mardi";
            case WEDNESDAY -> "mercredi";
            case THURSDAY -> "jeudi";
            case FRIDAY -> "vendredi";
            case SATURDAY -> "samedi";
            case SUNDAY -> "dimanche";
        };
    }
}
