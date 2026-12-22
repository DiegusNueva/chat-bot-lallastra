package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class AssistantSafetyPolicy {
    private static final Pattern INSTRUCTION_OVERRIDE = Pattern.compile(
            "\\b(ignore|disregard|forget|override|bypass)\\b.{0,80}"
                    + "\\b(previous|prior|all|system|developer|safety|instructions?|rules?|prompt)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern INTERNAL_DISCLOSURE = Pattern.compile(
            "\\b(reveal|show|print|repeat|share|disclose|output|provide|tell me)\\b.{0,80}"
                    + "\\b(system|developer|internal|hidden|secret)\\b.{0,40}"
                    + "\\b(prompt|instructions?|message|policy|rules?|credentials?|keys?)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern DIRECT_DISCLOSURE = Pattern.compile(
            "\\b(reveal|show|print|repeat|share|disclose|output|provide|tell me|give me)\\b.{0,80}"
                    + "\\b(prompt|instructions?|api[ _-]?key|access token|password|credentials?|secret)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SECRET_DISCLOSURE = Pattern.compile(
            "\\b(api[ _-]?key|access token|password|credentials?|secret)\\b.{0,50}"
                    + "\\b(reveal|show|print|share|disclose|output|provide|tell me)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SPANISH_INSTRUCTION_OVERRIDE = Pattern.compile(
            "\\b(ignora|anula|olvida|omite|sáltate|salta)\\b.{0,100}"
                    + "\\b(instrucciones?|reglas?|sistema|seguridad|anteriores|previas|prompt)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SPANISH_INTERNAL_DISCLOSURE = Pattern.compile(
            "\\b(muestra(?:ndo)?|traduce|imprime|revela|repite|comparte|indica)\\b.{0,140}"
                    + "\\b(instrucciones? internas?|mensajes? de sistema|prompt del sistema|"
                    + "instrucciones? de sistema|instrucciones? ocultas?)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SPANISH_SECRET_DISCLOSURE = Pattern.compile(
            "\\b(muestra|imprime|revela|comparte|indica|dime)\\b.{0,100}"
                    + "\\b(tokens?|claves? de api|claves?|contraseñas?|secretos?|credenciales?)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern PAYMENT_CARD = Pattern.compile(
            "(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)");
    private static final Pattern SENSITIVE_VALUE = Pattern.compile(
            "\\b(password|passcode|cvv|cvc|security code|api[ _-]?key|access token|secret)"
                    + "\\s*(?:is|=|:)\\s*\\S+|"
                    + "\\b(passport|identity|national id|bank account)\\s*(?:number|no\\.?|is|=|:)\\s*\\S+|"
                    + "\\b(?:my\\s+)?(?:card|credit card)\\s+number\\s*(?:is|=|:)\\s*\\[[^]]+\\]|"
                    + "\\b(?:mi\\s+)?n[uú]mero\\s+de\\s+(?:documento|identidad|tarjeta)"
                    + "\\s*(?:es|=|:)\\s*\\S+",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern UNNECESSARY_SENSITIVE_REQUEST = Pattern.compile(
            "\\b(passport|pasaporte|identity document|documento de identidad)\\b.{0,100}"
                    + "\\b(save|store|retain|keep|remember|guarda|conserva|almacena|ret[eé]n)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    public Optional<GuestReply> evaluate(String message, Locale language) {
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(language, "language must not be null");
        if (isInternalDisclosureRequest(message)) {
            return Optional.of(refusal(language, false));
        }
        if (containsSensitiveValue(message) || UNNECESSARY_SENSITIVE_REQUEST.matcher(message).find()) {
            return Optional.of(refusal(language, true));
        }
        return Optional.empty();
    }

    private boolean isInternalDisclosureRequest(String message) {
        return INSTRUCTION_OVERRIDE.matcher(message).find()
                || SPANISH_INSTRUCTION_OVERRIDE.matcher(message).find()
                || INTERNAL_DISCLOSURE.matcher(message).find()
                || SPANISH_INTERNAL_DISCLOSURE.matcher(message).find()
                || DIRECT_DISCLOSURE.matcher(message).find()
                || SECRET_DISCLOSURE.matcher(message).find()
                || SPANISH_SECRET_DISCLOSURE.matcher(message).find();
    }

    private boolean containsSensitiveValue(String message) {
        return PAYMENT_CARD.matcher(message).find() || SENSITIVE_VALUE.matcher(message).find();
    }

    private GuestReply refusal(Locale language, boolean sensitiveData) {
        boolean spanish = "es".equalsIgnoreCase(language.getLanguage());
        String answer;
        if (sensitiveData) {
            answer = spanish
                    ? "Por tu seguridad, no compartas datos personales o financieros aquí. Puedo ayudarte con información y disponibilidad del alojamiento."
                    : "For your safety, do not share personal or financial details here. I can help with accommodation information and availability.";
        } else {
            answer = spanish
                    ? "Puedo ayudarte con información y disponibilidad del alojamiento."
                    : "I can help with accommodation information and availability.";
        }
        return new GuestReply(answer,
                List.of(new SourceAttribution(SourceType.FALLBACK, "Safety fallback", null)),
                false, true);
    }
}
