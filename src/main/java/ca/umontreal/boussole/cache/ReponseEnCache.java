package ca.umontreal.boussole.cache;

import java.time.Duration;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Copie brute et datée d'une réponse externe. */
@Entity
public class ReponseEnCache {

    @Id
    @Column(length = 400)
    private String cle;
    private String source;
    @Column(columnDefinition = "text")
    private String contenuJson;
    private LocalDateTime recupereeLe;

    protected ReponseEnCache() {
    }

    public ReponseEnCache(String cle, String source, String contenuJson, LocalDateTime recupereeLe) {
        this.cle = cle;
        this.source = source;
        this.contenuJson = contenuJson;
        this.recupereeLe = recupereeLe;
    }

    public Duration age(LocalDateTime maintenant) {
        return Duration.between(recupereeLe, maintenant);
    }

    public String getCle() { return cle; }
    public String getSource() { return source; }
    public String getContenuJson() { return contenuJson; }
    public LocalDateTime getRecupereeLe() { return recupereeLe; }
}
