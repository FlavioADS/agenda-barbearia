package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.util.TextNormalizer;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interpreta mensagens curtas em pt-BR, ex.: "João sexta 15h",
 * "Maria amanhã 10h30 barba", "Pedro sábado 9h combo", "Ana 26/12 14:00".
 * Serviço é opcional (padrão: corte).
 */
@Component
public class MessageParser {

    public record ParsedMessage(String raw, String nameQuery, LocalDate date, LocalTime time,
                                String serviceName, boolean complete, List<String> missing) {}

    private static final Map<String, DayOfWeek> WEEKDAYS = Map.ofEntries(
            Map.entry("segunda", DayOfWeek.MONDAY), Map.entry("seg", DayOfWeek.MONDAY),
            Map.entry("terca", DayOfWeek.TUESDAY), Map.entry("ter", DayOfWeek.TUESDAY),
            Map.entry("quarta", DayOfWeek.WEDNESDAY), Map.entry("qua", DayOfWeek.WEDNESDAY),
            Map.entry("quinta", DayOfWeek.THURSDAY), Map.entry("qui", DayOfWeek.THURSDAY),
            Map.entry("sexta", DayOfWeek.FRIDAY), Map.entry("sex", DayOfWeek.FRIDAY),
            Map.entry("sabado", DayOfWeek.SATURDAY), Map.entry("sab", DayOfWeek.SATURDAY),
            Map.entry("domingo", DayOfWeek.SUNDAY), Map.entry("dom", DayOfWeek.SUNDAY));

    private static final List<String> SERVICES = List.of("combo", "barba", "corte");
    private static final Pattern TIME = Pattern.compile(
            "(?<!\\d)(\\d{1,2})(?:[:hH](\\d{2})?|\\s*horas?)(?!\\d)");
    private static final Pattern DATE = Pattern.compile("(?<!\\d)(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?(?!\\d)");

    public ParsedMessage parse(String raw, LocalDate today) {
        String original = raw == null ? "" : raw.trim();
        String norm = TextNormalizer.normalize(original);
        String work = " " + norm + " ";

        // Serviço
        String service = "corte";
        for (String s : SERVICES) {
            if (work.contains(" " + s + " ") || work.contains(" " + s + ",")) {
                service = s;
                work = work.replaceFirst("\\b" + s + "\\b", " ");
                break;
            }
        }

        // Data relativa
        LocalDate date = null;
        if (work.contains(" depois de amanha ")) {
            date = today.plusDays(2);
            work = work.replace(" depois de amanha ", " ");
        } else if (work.contains(" amanha ")) {
            date = today.plusDays(1);
            work = work.replace(" amanha ", " ");
        } else if (work.contains(" hoje ")) {
            date = today;
            work = work.replace(" hoje ", " ");
        }

        // Data dd/MM[/aaaa]
        Matcher dm = DATE.matcher(work);
        if (date == null && dm.find()) {
            int day = Integer.parseInt(dm.group(1));
            int month = Integer.parseInt(dm.group(2));
            int year = dm.group(3) != null ? Integer.parseInt(dm.group(3)) : today.getYear();
            if (year < 100) year += 2000;
            try {
                date = LocalDate.of(year, month, day);
                if (dm.group(3) == null && date.isBefore(today)) date = date.plusYears(1);
            } catch (RuntimeException ignored) { date = null; }
            work = DATE.matcher(work).replaceFirst(" ");
        }

        // Dia da semana: próximo dia com esse nome (se for hoje, vale hoje)
        if (date == null) {
            for (Map.Entry<String, DayOfWeek> e : WEEKDAYS.entrySet()) {
                Pattern p = Pattern.compile("\\b" + e.getKey() + "(-feira)?\\b");
                if (p.matcher(work).find()) {
                    date = today.with(TemporalAdjusters.nextOrSame(e.getValue()));
                    work = p.matcher(work).replaceFirst(" ");
                    break;
                }
            }
        }

        // Hora
        LocalTime time = null;
        Matcher tm = TIME.matcher(work);
        if (tm.find()) {
            int hour = Integer.parseInt(tm.group(1));
            int minute = tm.group(2) != null ? Integer.parseInt(tm.group(2)) : 0;
            if (hour <= 23 && minute <= 59) time = LocalTime.of(hour, minute);
            work = TIME.matcher(work).replaceFirst(" ");
        }

        // O que sobrou é o nome (na grafia normalizada; a busca é sem acento)
        String name = work.replaceAll("[,;]", " ").replaceAll("\\s+", " ").trim();
        name = name.replaceAll("(?i)\\b(as|às|a|de|do|da|para|pra|dia)\\b", " ")
                   .replaceAll("\\s+", " ").trim();

        List<String> missing = new java.util.ArrayList<>();
        if (name.isBlank()) missing.add("nome");
        if (date == null) missing.add("dia");
        if (time == null) missing.add("horario");

        return new ParsedMessage(original, name, date, time, service, missing.isEmpty(), missing);
    }
}
