package com.ratvic.support;

import com.ratvic.auth.email.EmailSender;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records outbound mail so tests can read the verification link without an SMTP server. */
public class CapturingEmailSender implements EmailSender {

    public record Message(String to, String subject, String html, String text) {
    }

    private final List<Message> sent = new CopyOnWriteArrayList<>();

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public String describe() {
        return "capturing";
    }

    @Override
    public void send(String to, String subject, String htmlBody, String textBody) {
        sent.add(new Message(to, subject, htmlBody, textBody));
    }

    public List<Message> messages() {
        return sent;
    }

    public void clear() {
        sent.clear();
    }

    /** Extracts the six-digit code from the last verification email. */
    public String lastOtp() {
        for (int i = sent.size() - 1; i >= 0; i--) {
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern.compile("code:\\s*(\\d{6})").matcher(sent.get(i).text());
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return null;
    }

    /** Extracts the token from the last verification link. */
    public String lastToken() {
        for (int i = sent.size() - 1; i >= 0; i--) {
            String text = sent.get(i).text();
            int index = text.indexOf("token=");
            if (index >= 0) {
                return text.substring(index + 6).split("\\s")[0].trim();
            }
        }
        return null;
    }
}
