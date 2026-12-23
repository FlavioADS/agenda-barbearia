package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.AppointmentRepository;
import br.com.flavioads.agendabarbearia.repository.ContactRepository;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AppointmentServiceTest {
    @Autowired AppointmentService appointments;
    @Autowired ContactRepository contacts;
    @Autowired ServiceRepository services;
    @Autowired AppointmentRepository appointmentRepository;

    @Test
    void detectaConflitoESugereProximoHorarioLivre() {
        Contact joao = contacts.save(new Contact("João Silva", "11987654321", null));
        Contact maria = contacts.save(new Contact("Maria Clara", "11912345678", null));
        ServiceOffering corte = services.save(new ServiceOffering("Corte Teste", 30, BigDecimal.TEN));
        LocalDateTime sexta15h = LocalDateTime.of(2026, 12, 25, 15, 0);

        appointments.create(joao, corte, sexta15h, Appointment.Source.PANEL, null);

        // 15h15 sobrepõe o corte das 15h00-15h30
        assertThatThrownBy(() -> appointments.create(maria, corte,
                sexta15h.plusMinutes(15), Appointment.Source.PANEL, null))
                .isInstanceOf(AppointmentService.ConflictException.class)
                .satisfies(e -> {
                    var conflict = ((AppointmentService.ConflictException) e).getConflict();
                    assertThat(conflict.existing().getContact().getName()).isEqualTo("João Silva");
                    assertThat(conflict.nextFreeStart()).isEqualTo(sexta15h.plusMinutes(30));
                });

        // 15h30 em ponto não conflita (intervalo [início, fim) )
        Appointment ok = appointments.create(maria, corte, sexta15h.plusMinutes(30),
                Appointment.Source.PANEL, null);
        assertThat(ok.getEndAt()).isEqualTo(sexta15h.plusMinutes(60));
    }

    @Test
    void canceladoLiberaHorario() {
        Contact joao = contacts.save(new Contact("João Silva", "11987654321", null));
        ServiceOffering corte = services.save(new ServiceOffering("Corte Teste 2", 30, BigDecimal.TEN));
        LocalDateTime start = LocalDateTime.of(2026, 12, 26, 10, 0);
        Appointment a = appointments.create(joao, corte, start, Appointment.Source.PANEL, null);
        appointments.cancel(a.getId());
        assertThat(appointments.checkConflict(start, corte, null)).isEmpty();
    }
}
