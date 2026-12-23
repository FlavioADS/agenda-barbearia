package br.com.flavioads.agendabarbearia.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class MessageParserTest {
    private final MessageParser parser = new MessageParser();
    // Quarta-feira, 23/12/2026
    private final LocalDate today = LocalDate.of(2026, 12, 23);

    @Test
    void interpretaNomeDiaDaSemanaHoraEServicoPadrao() {
        var p = parser.parse("João sexta 15h", today);
        assertThat(p.complete()).isTrue();
        assertThat(p.nameQuery()).isEqualTo("joao");
        assertThat(p.date().getDayOfWeek()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(p.time()).isEqualTo(LocalTime.of(15, 0));
        assertThat(p.serviceName()).isEqualTo("corte");
    }

    @Test
    void interpretaAmanhaComMinutosEServico() {
        var p = parser.parse("Maria amanhã 10h30 barba", today);
        assertThat(p.complete()).isTrue();
        assertThat(p.nameQuery()).isEqualTo("maria");
        assertThat(p.date()).isEqualTo(today.plusDays(1));
        assertThat(p.time()).isEqualTo(LocalTime.of(10, 30));
        assertThat(p.serviceName()).isEqualTo("barba");
    }

    @Test
    void interpretaSabadoComCombo() {
        var p = parser.parse("Pedro sábado 9h combo", today);
        assertThat(p.complete()).isTrue();
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(p.time()).isEqualTo(LocalTime.of(9, 0));
        assertThat(p.serviceName()).isEqualTo("combo");
    }

    @Test
    void interpretaDataNumericaEHoraComDoisPontos() {
        var p = parser.parse("Ana Clara 28/12 14:00", today);
        assertThat(p.complete()).isTrue();
        assertThat(p.nameQuery()).isEqualTo("ana clara");
        assertThat(p.date()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(p.time()).isEqualTo(LocalTime.of(14, 0));
    }

    @Test
    void diaDaSemanaDeHojeValeHoje() {
        var p = parser.parse("Lucas quarta 18h", today);
        assertThat(p.date()).isEqualTo(today);
    }

    @Test
    void mensagemIncompletaInformaOQueFalta() {
        var p = parser.parse("João", today);
        assertThat(p.complete()).isFalse();
        assertThat(p.missing()).contains("dia", "horario");
    }
}
