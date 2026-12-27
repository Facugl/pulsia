package com.pulsia.vitals;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reconoce mediciones escritas en un mensaje de Telegram:
 * <ul>
 *   <li>Presión: {@code 120/80}, {@code 120-80 en reposo}, {@code 135/85 mmHg}</li>
 *   <li>Glucosa: {@code 95}, {@code 95 ayunas}, {@code glucosa 140 post comida}, {@code 110 mg/dl}</li>
 * </ul>
 * Solo interpreta el formato: los rangos válidos los controla {@link VitalsService}.
 */
public final class VitalsMessageParser {

    private VitalsMessageParser() {}

    public sealed interface Parsed permits Pressure, Glucose {}

    public record Pressure(int systolic, int diastolic, String notes) implements Parsed {}

    public record Glucose(int value, GlucoseMoment moment, String notes) implements Parsed {}

    private static final Pattern PRESSURE = Pattern.compile(
            "^(?:presi[oó]n\\s*:?\\s*)?(\\d{2,3})\\s*[/\\-]\\s*(\\d{2,3})\\s*(?:mm\\s*hg)?(?:[\\s,.;:]+(.*))?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern GLUCOSE = Pattern.compile(
            "^(?:(?:glucosa|gluc|g)\\s*:?\\s*)?(\\d{2,4})\\s*(?:mg\\s*(?:/\\s*dl)?)?(?:[\\s,.;:]+(.*))?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public static Optional<Parsed> parse(String text) {
        if (text == null) return Optional.empty();
        String t = text.trim();

        Matcher p = PRESSURE.matcher(t);
        if (p.matches()) {
            return Optional.of(new Pressure(Integer.parseInt(p.group(1)), Integer.parseInt(p.group(2)), clean(p.group(3))));
        }
        Matcher g = GLUCOSE.matcher(t);
        if (g.matches()) {
            String rest = clean(g.group(2));
            GlucoseMoment moment = momentOf(rest);
            // "95 ayunas" no necesita nota; "95 ayunas, después de caminar" sí la conserva
            String notes = moment != null && rest.split("\\s+").length <= 3 ? null : rest;
            return Optional.of(new Glucose(Integer.parseInt(g.group(1)), moment, notes));
        }
        return Optional.empty();
    }

    static GlucoseMoment momentOf(String text) {
        if (text == null) return null;
        String n = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        if (n.contains("ayun")) return GlucoseMoment.FASTING;
        if (n.contains("dormir") || n.contains("acostar") || n.contains("noche")) return GlucoseMoment.BEDTIME;
        if (n.matches(".*\\b(post|despues|luego)\\b.*") || n.contains("post-")) return GlucoseMoment.AFTER_MEAL;
        if (n.matches(".*\\b(pre|antes)\\b.*") || n.contains("pre-")) return GlucoseMoment.BEFORE_MEAL;
        return null;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : (t.length() > 255 ? t.substring(0, 255) : t);
    }
}
