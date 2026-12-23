package br.com.flavioads.agendabarbearia.util;

/** Normaliza telefones brasileiros para DDD + número (sem +55), base da deduplicação. */
public final class PhoneNormalizer {
    private PhoneNormalizer() {}

    public static String normalize(String raw) {
        if (raw == null) return "";
        String d = raw.replaceAll("\\D", "");
        if (d.startsWith("0055")) d = d.substring(4);
        else if (d.startsWith("55") && d.length() >= 12) d = d.substring(2);
        if (d.startsWith("0") && d.length() > 10) d = d.substring(1);
        return d;
    }

    public static boolean isValid(String normalized) {
        return normalized != null && (normalized.length() == 10 || normalized.length() == 11);
    }

    public static String display(String normalized) {
        if (!isValid(normalized)) return normalized == null ? "" : normalized;
        String ddd = normalized.substring(0, 2);
        String rest = normalized.substring(2);
        if (rest.length() == 9) return "(" + ddd + ") " + rest.substring(0, 5) + "-" + rest.substring(5);
        return "(" + ddd + ") " + rest.substring(0, 4) + "-" + rest.substring(4);
    }
}
