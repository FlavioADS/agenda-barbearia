package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.util.PhoneNormalizer;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parser de vCard (.vcf) focado no formato exportado pelo iPhone/iCloud:
 * vCard 3.0, parâmetros TYPE= em maiúsculas, campos itemN.TEL/itemN.X-ABLabel,
 * linhas dobradas (folded lines), acentos UTF-8 ou quoted-printable e
 * PHOTO em base64 (ignorada). Um contato inválido nunca derruba o arquivo.
 */
@Component
public class VCardParser {

    public record ParsedContact(String name, String phone) {}
    public record ParseResult(List<ParsedContact> contacts, int totalCards, int invalid) {}

    public ParseResult parse(String content) {
        List<ParsedContact> contacts = new ArrayList<>();
        int total = 0, invalid = 0;
        if (content == null || content.isBlank()) return new ParseResult(contacts, 0, 0);

        for (String card : splitCards(unfold(content))) {
            total++;
            try {
                ParsedContact c = parseCard(card);
                if (c == null) invalid++; else contacts.add(c);
            } catch (RuntimeException e) {
                invalid++;
            }
        }
        return new ParseResult(contacts, total, invalid);
    }

    /** Junta linhas dobradas: continuação começa com espaço ou tab. */
    static String unfold(String content) {
        return content.replace("\r\n", "\n").replace("\r", "\n")
                .replaceAll("\n[ \t]", "");
    }

    private List<String> splitCards(String content) {
        List<String> cards = new ArrayList<>();
        String upper = content.toUpperCase(Locale.ROOT);
        int idx = 0;
        while (true) {
            int begin = upper.indexOf("BEGIN:VCARD", idx);
            if (begin < 0) break;
            int end = upper.indexOf("END:VCARD", begin);
            if (end < 0) break;
            cards.add(content.substring(begin, end));
            idx = end + "END:VCARD".length();
        }
        return cards;
    }

    private ParsedContact parseCard(String card) {
        String fn = null, n = null;
        String bestPhone = null;
        int bestScore = -1;

        for (String line : card.split("\n")) {
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String head = line.substring(0, colon);
            String value = line.substring(colon + 1).trim();
            String[] headParts = head.split(";");
            String field = headParts[0].trim().toUpperCase(Locale.ROOT);
            // item1.TEL -> TEL ; item1.X-ABLabel -> X-ABLABEL (ignorado)
            if (field.contains(".")) field = field.substring(field.indexOf('.') + 1);
            boolean quotedPrintable = head.toUpperCase(Locale.ROOT).contains("QUOTED-PRINTABLE");

            switch (field) {
                case "FN" -> fn = decode(value, quotedPrintable);
                case "N" -> n = decode(value, quotedPrintable);
                case "TEL" -> {
                    String phone = PhoneNormalizer.normalize(decode(value, quotedPrintable));
                    if (PhoneNormalizer.isValid(phone)) {
                        String params = head.toUpperCase(Locale.ROOT);
                        int score = 0;
                        if (params.contains("PREF")) score += 2;
                        if (params.contains("CELL") || params.contains("MOBILE")) score += 1;
                        if (score > bestScore) { bestScore = score; bestPhone = phone; }
                    }
                }
                default -> { /* PHOTO, EMAIL, X-ABLabel etc. são ignorados */ }
            }
        }

        String name = firstNonBlank(fn, nameFromN(n));
        if (name == null || bestPhone == null) return null;
        return new ParsedContact(name.trim(), bestPhone);
    }

    /** N tem formato Sobrenome;Nome;SegundoNome;Prefixo;Sufixo */
    private String nameFromN(String n) {
        if (n == null || n.isBlank()) return null;
        String[] parts = n.split(";", -1);
        String last = parts.length > 0 ? parts[0].trim() : "";
        String first = parts.length > 1 ? parts[1].trim() : "";
        String middle = parts.length > 2 ? parts[2].trim() : "";
        String full = (first + " " + middle + " " + last).replaceAll("\\s+", " ").trim();
        return full.isBlank() ? null : full;
    }

    private String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        return (b != null && !b.isBlank()) ? b : null;
    }

    static String decode(String value, boolean quotedPrintable) {
        String v = value.replace("\\,", ",").replace("\\;", ";").replace("\\n", " ").trim();
        if (!quotedPrintable) return v;
        // Quoted-printable -> bytes -> UTF-8 (soft breaks "=" no fim da linha já
        // foram removidos pelo unfold quando seguidos de espaço; aqui tratamos o resto)
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '=' && i + 2 < v.length() + 0 && i + 2 <= v.length() - 1
                    && isHex(v.charAt(i + 1)) && isHex(v.charAt(i + 2))) {
                bytes.write(Integer.parseInt(v.substring(i + 1, i + 3), 16));
                i += 2;
            } else if (c == '=') {
                // soft break solto: ignora
            } else {
                byte[] b = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                bytes.write(b, 0, b.length);
            }
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    private static boolean isHex(char c) {
        return Character.digit(c, 16) >= 0;
    }
}
