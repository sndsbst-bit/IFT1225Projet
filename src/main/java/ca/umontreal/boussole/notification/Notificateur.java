package ca.umontreal.boussole.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ca.umontreal.boussole.depots.NotificationRepository;

/** Conserve et journalise les notifications, affichées dans l'application (remplace le courriel SMTP). */
@Component
public class Notificateur {

    private static final Logger JOURNAL = LoggerFactory.getLogger(Notificateur.class);

    private final NotificationRepository depot;
    private final Clock horloge;

    public Notificateur(NotificationRepository depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    public void envoyer(String destinataireId, String sujet, String corps) {
        envoyerUneFois(UUID.randomUUID().toString(), destinataireId, sujet, corps);
    }

    /** Retourne faux si cette notification est déjà partie. */
    public boolean envoyerUneFois(String cle, String destinataireId, String sujet, String corps) {
        if (depot.existsById(cle)) {
            return false;
        }
        depot.save(new Notification(cle, destinataireId, sujet, corps, LocalDateTime.now(horloge)));
        JOURNAL.info("Notification pour {} : {}", destinataireId, sujet);
        return true;
    }
}
