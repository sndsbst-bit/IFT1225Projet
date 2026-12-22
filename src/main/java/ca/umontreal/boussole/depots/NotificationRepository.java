package ca.umontreal.boussole.depots;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.notification.Notification;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    List<Notification> findTop20ByDestinataireIdOrderByCreeeLeDesc(String destinataireId);
}
