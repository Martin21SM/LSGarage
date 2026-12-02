package com.example.lsgarage.util;

import android.util.Patterns;

import java.util.Locale;
import java.util.regex.Pattern;

/** Validaciones de formularios: obligatorios, formatos, rangos y tipos de datos. */
public final class Validator {

    // Patentes chilenas: AB1234 (antiguo) o BCDF12 (nuevo). Se normaliza a mayúsculas sin espacios ni guiones.
    private static final Pattern PLATE = Pattern.compile("^([A-Z]{2}\\d{4}|[A-Z]{4}\\d{2})$");

    private Validator() { }

    public static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** @return patente normalizada, o null si el formato es inválido. */
    public static String normalizePlate(String raw) {
        if (isEmpty(raw)) return null;
        String clean = raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return PLATE.matcher(clean).matches() ? clean : null;
    }

    /** @return entero entre 0 y 100, o null si no es un número válido en ese rango. */
    public static Integer parsePercent(String raw) {
        if (isEmpty(raw)) return null;
        try {
            int v = Integer.parseInt(raw.trim());
            return (v >= 0 && v <= 100) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean isValidEmail(String email) {
        return !isEmpty(email) && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(String pass) {
        return pass != null && pass.length() >= 6;
    }
}
