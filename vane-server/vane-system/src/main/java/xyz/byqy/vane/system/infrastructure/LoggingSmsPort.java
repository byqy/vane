package xyz.byqy.vane.system.infrastructure;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import xyz.byqy.vane.system.application.SmsMessage;
import xyz.byqy.vane.system.application.SmsPort;
import xyz.byqy.vane.system.application.SmsSendResult;

/** 未接入厂商 SDK 时（或 vane.sms.mode=logging）的降级实现：脱敏记录日志，不真实发送。 */
@Component
@ConditionalOnProperty(name = "vane.sms.mode", havingValue = "logging", matchIfMissing = true)
public class LoggingSmsPort implements SmsPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingSmsPort.class);
    private static final Set<String> SENSITIVE_KEYS = Set.of("code", "otp", "password", "token", "secret", "pin");

    @Override
    public SmsSendResult send(SmsMessage message) {
        log.info("[sms:logging] provider={} phone={} template={} signature={} variables={}",
                message.providerCode(), maskPhone(message.phoneE164()), message.providerTemplateCode(),
                message.signature(), redactVariables(message.variables()));
        return SmsSendResult.ok("logging-" + UUID.randomUUID(), "LOGGED");
    }

    static String maskPhone(String phone) {
        if (phone == null || phone.length() <= 6) {
            return "***";
        }
        return phone.substring(0, Math.min(4, phone.length() - 4)) + "****" + phone.substring(phone.length() - 4);
    }

    static Map<String, String> redactVariables(Map<String, String> variables) {
        if (variables == null || variables.isEmpty()) {
            return Map.of();
        }
        Map<String, String> masked = new LinkedHashMap<>(variables.size());
        variables.forEach((k, v) -> {
            String key = k == null ? "" : k.toLowerCase(Locale.ROOT);
            boolean sensitive = SENSITIVE_KEYS.stream().anyMatch(key::contains);
            masked.put(k, sensitive ? "***" : v);
        });
        return masked;
    }
}
