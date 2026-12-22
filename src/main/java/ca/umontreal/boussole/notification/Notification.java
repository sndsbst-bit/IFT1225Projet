package ca.umontreal.boussole.notification;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Notification {

    /** Clé fonctionnelle : le même rappel ne peut pas être créé deux fois. */
    @Id
    private String cle;
    private String destinataireId;
    private String sujet;
    @Column(length = 1000)
    private String corps;
    private LocalDateTime creeeLe;

    protected Notification() {
    }

    public Notification(String cle, String destinataireId, String sujet, String corps, LocalDateTime creeeLe) {
        this.cle = cle;
        this.destinataireId = destinataireId;
        this.sujet = sujet;
        this.corps = corps;
        this.creeeLe = creeeLe;
    }

    public String getCle() { return cle; }
    public String getDestinataireId() { return destinataireId; }
    public String getSujet() { return sujet; }
    public String getCorps() { return corps; }
    public LocalDateTime getCreeeLe() { return creeeLe; }
}
