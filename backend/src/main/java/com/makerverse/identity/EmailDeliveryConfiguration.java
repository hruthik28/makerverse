package com.makerverse.identity;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "makerverse.email.dispatch.enabled", havingValue = "true")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class EmailDeliveryConfiguration {
    @Bean
    EmailDelivery emailDelivery(ObjectProvider<JavaMailSender> smtpSender, Environment environment,
                                @Value("${makerverse.email.transport:smtp}") String transport,
                                @Value("${makerverse.email.resend.api-key:}") String resendKey,
                                @Value("${makerverse.email.brevo.api-key:}") String brevoKey,
                                @Value("${makerverse.email.mailjet.api-key:}") String mailjetKey,
                                @Value("${makerverse.email.mailjet.api-secret:}") String mailjetSecret) {
        if ("smtp".equals(transport)) {
            JavaMailSender sender = smtpSender.getObject();
            return (outboxId, message) -> sender.send(message);
        }
        if ("resend".equals(transport) || "brevo".equals(transport) || "mailjet".equals(transport)) {
            if (!environment.matchesProfiles("production & acceptance")) {
                throw new IllegalStateException("Email API transport requires both production and acceptance profiles");
            }
            if ("resend".equals(transport)) return new ResendEmailDelivery(resendKey);
            if ("brevo".equals(transport)) return new BrevoEmailDelivery(brevoKey);
            if ("mailjet".equals(transport)) return new MailjetEmailDelivery(mailjetKey, mailjetSecret);
        }
        throw new IllegalStateException("Unsupported email transport for this deployment profile");
    }
}
