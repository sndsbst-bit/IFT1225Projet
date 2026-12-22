package ca.umontreal.boussole.profil;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class ProfilEtudiant {

    /** Identifiant du compte de la personne : un profil par compte. */
    @Id
    private String id;
    @Version
    private Long version;
    private String matricule;
    private String programmeId;
    private String parcours;
    @ElementCollection(fetch = FetchType.EAGER)
    private Set<CoursReussi> coursReussis = new HashSet<>();
    @Enumerated(EnumType.STRING)
    private Provenance provenance = Provenance.SAISIE_MANUELLE;
    private LocalDateTime importeLe;

    protected ProfilEtudiant() {
    }

    /** Profil vide : rien n'est encore importé, donc rien n'est vérifié. */
    public ProfilEtudiant(String id, String matricule, String programmeId, String parcours) {
        this.id = id;
        this.matricule = matricule;
        this.programmeId = programmeId;
        this.parcours = parcours;
    }

    public void remplacerParImport(String programme, Collection<CoursReussi> cours, LocalDateTime quand) {
        programmeId = programme;
        coursReussis.clear();
        coursReussis.addAll(cours);
        provenance = Provenance.IMPORTEE_SYNCHRO;
        importeLe = quand;
    }

    public void remplacerParSaisie(Collection<CoursReussi> cours) {
        coursReussis.clear();
        coursReussis.addAll(cours);
        provenance = Provenance.SAISIE_MANUELLE;
        importeLe = null;
    }

    public boolean estVerifie() {
        return provenance == Provenance.IMPORTEE_SYNCHRO;
    }

    public boolean aReussi(String sigle) {
        return coursReussis.stream().anyMatch(c -> c.sigle().equals(sigle));
    }

    public Set<String> siglesReussis() {
        return coursReussis.stream().map(CoursReussi::sigle).collect(Collectors.toSet());
    }

    public double getCreditsAcquis() {
        return coursReussis.stream().mapToDouble(CoursReussi::credits).sum();
    }

    public String getId() { return id; }
    public String getMatricule() { return matricule; }
    public String getProgrammeId() { return programmeId; }
    public String getParcours() { return parcours; }
    public Set<CoursReussi> getCoursReussis() { return Set.copyOf(coursReussis); }
    public Provenance getProvenance() { return provenance; }
    public LocalDateTime getImporteLe() { return importeLe; }
}
