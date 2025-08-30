package com.nearprop.service;

import com.nearprop.config.EmailConfig;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final EmailConfig emailConfig;
    private final JavaMailSender mailSender;
    private final DigitalSmsService digitalSmsService;

    @Async
    public void sendSmsOtp(String mobileNumber, String otp) {
        sendSms(mobileNumber, String.format("Your NearProp verification code is: %s", otp));
    }

    @Async
    public void sendEmailOtp(String email, String otp) {
        sendEmail(email, "NearProp - Email Verification", String.format(
                "Your verification code is: %s\n\nThis code will expire in 10 minutes.",
                otp
        ));
    }

    @Async
    public void sendWelcomeEmail(String email, String name) {
        sendEmail(email, "Welcome to NearProp!", String.format(
                "Dear %s,\n\n" +
                "Welcome to NearProp! We're excited to have you on board.\n\n" +
                "Best regards,\n" +
                "The NearProp Team",
                name
        ));
    }

    @Async
    public void sendSms(String to, String message) {
        log.info("Sending SMS to {}", to);
        try {
            // Use Digital SMS API service to send SMS
            digitalSmsService.sendSms(to, message);
        } catch (Exception e) {
            log.error("Failed to send SMS to {}: {}", to, e.getMessage());
        }
    }

    @Async
    public void sendEmail(String to, String subject, String body) {
        log.info("Sending email to {}", to);
        try {
            if (isEmailConfigured()) {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true);

                helper.setFrom(emailConfig.getUsername());
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(body);

                mailSender.send(message);
                log.info("Email sent successfully to {}", to);
            } else {
                // Mock implementation for local development
                log.info("MOCK EMAIL: \"{}\" to {} with subject {}", body, to, subject);
            }
        } catch (MessagingException e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
        }
    }
    
    private boolean isEmailConfigured() {
        return StringUtils.hasText(emailConfig.getUsername()) && 
               StringUtils.hasText(emailConfig.getPassword());
    }
    
    /**
     * Get the status of SMS balance from DigitalSmsService
     * @return Map containing balance status information
     */
    public Map<String, Object> getSmsBalanceStatus() {
        return digitalSmsService.getSmsBalanceStatus();
    }
    
    /**
     * Manually check the SMS balance
     * Useful for admin purposes or when troubleshooting
     */
    public void checkSmsBalance() {
        digitalSmsService.checkSmsBalance();
    }
} 