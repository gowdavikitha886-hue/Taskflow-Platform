package com.scheduler.repository;
import com.scheduler.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop20ByOrderBySentAtDesc();
    long countByStatus(String status);
    List<Notification> findByRecipientOrderBySentAtDesc(String recipient);
}
