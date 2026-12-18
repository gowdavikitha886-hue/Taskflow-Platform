package com.scheduler.service;

import com.scheduler.model.Notification;
import com.scheduler.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final NotificationRepository notificationRepository;
    private final JavaMailSender mailSender;
    @Value("${app.mail.enabled:false}") private boolean mailEnabled;
    @Value("${app.mail.from:noreply@taskscheduler.local}") private String mailFrom;

    public NotificationService(NotificationRepository notificationRepository, JavaMailSender mailSender) {
        this.notificationRepository = notificationRepository;
        this.mailSender = mailSender;
    }

    @Transactional
    public Notification notify(String recipient, String title, String message, String type, com.scheduler.model.Job job) {
        Notification n = new Notification();
        n.setRecipient(recipient);
        n.setTitle(title);
        n.setMessage(message);
        n.setType(type);
        n.setStatus("UNREAD");
        n.setJob(job);
        Notification saved = notificationRepository.save(n);
        if (mailEnabled && recipient != null && recipient.contains("@")) {
            try {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setFrom(mailFrom);
                mail.setTo(recipient);
                mail.setSubject("[TaskScheduler] " + title);
                mail.setText(message);
                mailSender.send(mail);
            } catch (Exception e) {
                log.warn("Email notification failed: {}", e.getMessage());
            }
        }
        return saved;
    }

    public List<Notification> recent() { return notificationRepository.findTop20ByOrderBySentAtDesc(); }
    public long unreadCount() { return notificationRepository.countByStatus("UNREAD"); }

    @Transactional
    public void markAllRead() {
        List<Notification> all = notificationRepository.findAll();
        for (Notification n : all) { if ("UNREAD".equals(n.getStatus())) n.setStatus("READ"); }
        notificationRepository.saveAll(all);
    }

    @Transactional
    public void markRead(Long id) {
        notificationRepository.findById(id).ifPresent(n -> { n.setStatus("READ"); notificationRepository.save(n); });
    }
}
