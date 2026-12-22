package ca.umontreal.boussole;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import ca.umontreal.boussole.catalogue.Bloc;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Rencontre;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.catalogue.Segment;
import ca.umontreal.boussole.catalogue.StatutAnalyse;
import ca.umontreal.boussole.catalogue.TypeBloc;
import ca.umontreal.boussole.catalogue.TypeOffre;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.Role;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.echeances.Echeance;
import ca.umontreal.boussole.echeances.TypeEcheance;
import ca.umontreal.boussole.planification.ElementPlan;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.profil.CoursReussi;
import ca.umontreal.boussole.profil.ProfilEtudiant;

/** Fabriques des jeux D1 à D4 de B3 (section 5.2). Chaque test reçoit de nouveaux objets. */
public final class JeuxDEssai {

    public static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    public static final Appelant CAMILLE = new Appelant("camille", "Camille Roy", Role.ETUDIANT, "20000001");
    public static final Appelant ALEX = new Appelant("alex", "Alex Tremblay", Role.ETUDIANT, "20000002");
    public static final Appelant LAVOIE = new Appelant("lavoie", "Prof. Lavoie", Role.ENCADRANT, null);
    public static final Appelant OKONKWO = new Appelant("okonkwo", "Prof. Okonkwo", Role.ENCADRANT, null);
    public static final Appelant CONSEIL = new Appelant("conseil", "Conseil de programme", Role.CONSEIL, null);

    private JeuxDEssai() {
    }

    /** Horloge arrêtée à midi, heure de Montréal. */
    public static Clock horlogeAu(String date) {
        return Clock.fixed(LocalDate.parse(date).atTime(12, 0).atZone(MONTREAL).toInstant(), MONTREAL);
    }

    // D2 : règles
    public static ParametresBoussole parametres() {
        return new ParametresBoussole(18, 12, "Le temps partiel peut réduire l'aide financière.", 3, "A26", "117510",
                null, new ParametresBoussole.Planifium("http://planifium.invalid", 100),
                new ParametresBoussole.Demo(false, null), List.of(), List.of(CAMILLE, ALEX, LAVOIE, OKONKWO, CONSEIL));
    }

    public static Echeance limiteModification() {
        return new Echeance(TypeEcheance.MODIFICATION_SANS_FRAIS, "A26", LocalDate.parse("2026-09-16"),
                "L'ajout d'un cours n'est plus possible.");
    }

    public static Echeance limiteAbandon() {
        return new Echeance(TypeEcheance.ABANDON_AVEC_FRAIS, "A26", LocalDate.parse("2026-11-06"),
                "Frais dus et mention au relevé.");
    }

    // D1 : profil de l'étudiante, 10 cours réussis, 30 crédits
    public static ProfilEtudiant profil() {
        ProfilEtudiant profil = new ProfilEtudiant(CAMILLE.id(), CAMILLE.matricule(), "117510", null);
        profil.remplacerParImport("117510", coursReussis("IFT1015", "IFT1025", "IFT1065", "IFT1215", "IFT1227",
                "MAT1400", "MAT1978", "IFT1005", "STT1700", "IFT1575"), LocalDateTime.parse("2026-09-08T09:00"));
        return profil;
    }

    public static List<CoursReussi> coursReussis(String... sigles) {
        return List.of(sigles).stream().map(s -> new CoursReussi(s, 3)).toList();
    }

    /** Structure simplifiée du prototype : 51 crédits obligatoires, 30 à option, 9 au choix. */
    public static Programme programme() {
        return new Programme("117510", "Baccalauréat en informatique", List.of(new Segment("01", "Commun", List.of(
                new Bloc("01A", "Obligatoires", TypeBloc.OBLIGATOIRE, 51, 51, List.of("IFT1015", "IFT1025", "IFT1065",
                        "IFT1215", "IFT1227", "MAT1400", "MAT1978", "IFT2015", "IFT2035", "IFT2105", "IFT2255", "IFT2245")),
                new Bloc("01B", "Options", TypeBloc.OPTION, 30, 30, List.of("IFT1005", "STT1700", "IFT3395", "IFT3225", "IFT2905")),
                new Bloc("01C", "Au choix", TypeBloc.CHOIX, 9, 9, List.of("IFT1575", "COM1500"))))),
                List.of(), LocalDateTime.parse("2026-09-08T03:00"));
    }

    // D3 : cours et sections
    public static Section section(String sigle, String nom, DayOfWeek jour, String debut, String fin, int inscrits,
                                  int places) {
        return new Section("A26" + sigle + nom, nom, "A26", places, inscrits, false, LocalDate.parse("2026-09-07"),
                List.of(new Rencontre("TH", jour, LocalTime.parse(debut), LocalTime.parse(fin), "P",
                        LocalDate.parse("2026-09-01"), LocalDate.parse("2026-12-09"))));
    }

    public static Cours cours(String sigle, Section... sections) {
        return new Cours(sigle, "Cours " + sigle, 3, "", Set.of(), null, StatutAnalyse.EXACT, List.of(sections),
                LocalDateTime.parse("2026-09-08T03:00"), false);
    }

    public static Cours ift2015() {
        return cours("IFT2015", section("IFT2015", "A", DayOfWeek.TUESDAY, "13:30", "15:29", 31, 40));
    }

    public static Cours ift2105() {
        return cours("IFT2105", section("IFT2105", "A", DayOfWeek.TUESDAY, "14:30", "16:29", 41, 60),
                section("IFT2105", "B", DayOfWeek.WEDNESDAY, "09:30", "11:29", 41, 60));
    }

    public static Cours ift2255Complet() {
        return cours("IFT2255", section("IFT2255", "A", DayOfWeek.MONDAY, "13:30", "15:29", 40, 40));
    }

    public static PlanDeSession planAvec(Cours... cours) {
        PlanDeSession plan = new PlanDeSession(CAMILLE.id(), "A26");
        for (Cours c : cours) {
            plan.ajouter(ElementPlan.pourCours(c, c.sections().isEmpty() ? null : c.sections().getFirst().id(),
                    LocalDateTime.parse("2026-09-08T12:00")));
        }
        return plan;
    }

    // D4 : offres encadrées
    public static OffreEncadree offre(String titre, String domaine, int capacite, int creditsMinimum, Appelant responsable) {
        return publiee(new OffreEncadree(TypeOffre.PROJET_SUPERVISE, titre, domaine, "A26", 3, capacite,
                creditsMinimum, 7, responsable.id(), responsable.nom()));
    }

    public static OffreEncadree p1() {
        return offre("Outil d'aide à la correction", "Génie logiciel", 2, 24, LAVOIE);
    }

    public static OffreEncadree p2() {
        return offre("Tolérance aux pannes", "Systèmes", 3, 24, OKONKWO);
    }

    public static OffreEncadree p3() {
        return offre("Détection d'anomalies", "Données et IA", 2, 60, LAVOIE);
    }

    public static OffreEncadree p4() {
        return offre("Visualisation de réseaux", "Systèmes", 2, 24, OKONKWO);
    }

    public static OffreEncadree activite(TypeOffre type, String titre) {
        return publiee(new OffreEncadree(type, titre, "Sécurité", "A26", 0, 60, 0, 0, LAVOIE.id(), LAVOIE.nom()));
    }

    private static OffreEncadree publiee(OffreEncadree offre) {
        offre.changerEtat(EtatOffre.PUBLIEE);
        return offre;
    }
}
