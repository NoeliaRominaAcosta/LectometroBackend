package com.lectometro.readingwrapped.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/**
 * Valida un ISBN opcional (vacío = válido, el backend genera SYNTH-*).
 * Replica exactamente las reglas de validación ISBN-10 (módulo 11 con X) e ISBN-13 (978/979, módulo 10).
 */
public class OptionalIsbnValidator implements ConstraintValidator<ValidOptionalIsbn, String> {

    private static final Pattern ALLOWED_CHARS = Pattern.compile("^[\\d\\s\\-xX]+$");
    private static final Pattern ISBN_10_FORMAT = Pattern.compile("^\\d{9}[\\dX]$");
    private static final Pattern ISBN_13_DIGITS = Pattern.compile("^\\d{13}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (!StringUtils.hasText(value)) {
            return true;
        }

        String trimmed = value.trim();
        if (!ALLOWED_CHARS.matcher(trimmed).matches()) {
            return fail(
                    context,
                    "Ingresá un ISBN-10 o ISBN-13 válido (solo dígitos y guiones), o dejalo vacío.");
        }

        String cleaned = trimmed.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);

        if (cleaned.length() == 10) {
            if (!ISBN_10_FORMAT.matcher(cleaned).matches()) {
                return fail(context, "En ISBN-10 la letra X solo puede ir en el último carácter.");
            }
            if (!isValidIsbn10(cleaned)) {
                return fail(
                        context,
                        "El dígito verificador del ISBN-10 no es válido. Revisá los números ingresados.");
            }
            return true;
        }

        if (cleaned.length() == 13) {
            if (!ISBN_13_DIGITS.matcher(cleaned).matches()) {
                return fail(context, "Un ISBN-13 solo puede contener 13 dígitos numéricos.");
            }
            if (!cleaned.startsWith("978") && !cleaned.startsWith("979")) {
                return fail(context, "Un ISBN-13 válido debe comenzar con 978 o 979.");
            }
            if (!isValidIsbn13(cleaned)) {
                return fail(
                        context,
                        "El dígito verificador del ISBN-13 no es válido. Revisá los números ingresados.");
            }
            return true;
        }

        return fail(
                context,
                "El ISBN debe tener 10 o 13 dígitos (guiones opcionales), o quedar vacío.");
    }

    public static boolean isValidIsbn10(String cleaned) {
        if (cleaned == null || !ISBN_10_FORMAT.matcher(cleaned).matches()) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            char ch = cleaned.charAt(i);
            int digit = (ch == 'X') ? 10 : (ch - '0');
            sum += (10 - i) * digit;
        }
        return sum % 11 == 0;
    }

    public static boolean isValidIsbn13(String cleaned) {
        if (cleaned == null || !ISBN_13_DIGITS.matcher(cleaned).matches()) {
            return false;
        }
        if (!cleaned.startsWith("978") && !cleaned.startsWith("979")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 13; i++) {
            int digit = cleaned.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        return sum % 10 == 0;
    }

    private static boolean fail(ConstraintValidatorContext context, String message) {
        if (context != null) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        }
        return false;
    }
}
