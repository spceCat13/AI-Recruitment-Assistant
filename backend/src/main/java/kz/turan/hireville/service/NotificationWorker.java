package kz.turan.hireville.service;

import kz.turan.hireville.repository.NotificationRepository;
import kz.turan.hireville.repository.NotificationRepository.PendingMail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
public class NotificationWorker {

    private final NotificationRepository notifications;
    private final TransactionTemplate transactions;
    private final JavaMailSender mailSender;
    private final String from;
    private final String checkLinkTemplate;

    public NotificationWorker(
            NotificationRepository notifications,
            TransactionTemplate transactions,
            JavaMailSender mailSender,
            @Value("${app.mail.from:no-reply@hireville.test}") String from,
            @Value("${app.mail.check-link-template}") String checkLinkTemplate
    ) {
        this.notifications = notifications;
        this.transactions = transactions;
        this.mailSender = mailSender;
        this.from = from;
        this.checkLinkTemplate = checkLinkTemplate;
    }

    @Scheduled(fixedDelay = 1000)
    public void sendNext() {
        transactions.executeWithoutResult(status ->
                notifications.lockNext().ifPresent(this::deliver));
    }

    private void deliver(PendingMail pending) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(pending.getEmail());
        message.setSubject(pending.getSubject());

        String body = pending.getBody();
        if (pending.getCheckId() != null) {
            String link = checkLinkTemplate.replace("{id}", pending.getCheckId().toString());
            body += "\n\nОткрыть проверку: " + link;
        }
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            notifications.markFailed(pending.getId());
            log.warn("Не удалось отправить уведомление {} ({})",
                    pending.getId(), exception.getClass().getSimpleName());
            return;
        }

        notifications.markSent(pending.getId());
    }
}