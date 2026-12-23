package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.AppointmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
public class AppointmentService {
    private final AppointmentRepository repository;
    private final LocalTime openTime;
    private final LocalTime closeTime;

    public AppointmentService(AppointmentRepository repository,
                              @Value("${app.business.open-time:08:00}") String openTime,
                              @Value("${app.business.close-time:20:00}") String closeTime) {
        this.repository = repository;
        this.openTime = LocalTime.parse(openTime);
        this.closeTime = LocalTime.parse(closeTime);
    }

    public record Conflict(Appointment existing, LocalDateTime nextFreeStart) {}

    public List<Appointment> listDay(LocalDate day) {
        return repository.findByStatusAndStartAtBetweenOrderByStartAtAsc(
                Appointment.Status.CONFIRMED, day.atStartOfDay(), day.plusDays(1).atStartOfDay().minusNanos(1));
    }

    public List<Appointment> listWeek(LocalDate anyDayInWeek) {
        LocalDate monday = anyDayInWeek.minusDays(anyDayInWeek.getDayOfWeek().getValue() - 1L);
        return repository.findByStatusAndStartAtBetweenOrderByStartAtAsc(
                Appointment.Status.CONFIRMED, monday.atStartOfDay(),
                monday.plusDays(7).atStartOfDay().minusNanos(1));
    }

    public List<Appointment> listPending() {
        return repository.findByStatusOrderByCreatedAtDesc(Appointment.Status.PENDING);
    }

    public Optional<Conflict> checkConflict(LocalDateTime start, ServiceOffering service, Long ignoreId) {
        LocalDateTime end = start.plusMinutes(service.getDurationMinutes());
        List<Appointment> overlapping = repository.findOverlapping(Appointment.Status.CONFIRMED, start, end)
                .stream().filter(a -> ignoreId == null || !a.getId().equals(ignoreId)).toList();
        if (overlapping.isEmpty()) return Optional.empty();
        return Optional.of(new Conflict(overlapping.get(0), nextFreeStart(start, service, ignoreId)));
    }

    /** Próximo início livre no mesmo dia, em passos de 5 min, dentro do horário comercial. */
    public LocalDateTime nextFreeStart(LocalDateTime from, ServiceOffering service, Long ignoreId) {
        LocalDateTime candidate = from;
        LocalDateTime dayLimit = from.toLocalDate().atTime(closeTime);
        while (!candidate.plusMinutes(service.getDurationMinutes()).isAfter(dayLimit)) {
            LocalDateTime end = candidate.plusMinutes(service.getDurationMinutes());
            List<Appointment> overlapping = repository
                    .findOverlapping(Appointment.Status.CONFIRMED, candidate, end)
                    .stream().filter(a -> ignoreId == null || !a.getId().equals(ignoreId)).toList();
            if (overlapping.isEmpty()) return candidate;
            LocalDateTime jump = overlapping.get(0).getEndAt();
            candidate = jump.isAfter(candidate) ? jump : candidate.plusMinutes(5);
        }
        return null;
    }

    @Transactional
    public Appointment create(Contact contact, ServiceOffering service, LocalDateTime start,
                              Appointment.Source source, String rawMessage) {
        checkConflict(start, service, null).ifPresent(conflict -> {
            throw new ConflictException(conflict);
        });
        return repository.save(new Appointment(contact, service, start,
                Appointment.Status.CONFIRMED, source, rawMessage));
    }

    @Transactional
    public Appointment createPending(Contact contact, ServiceOffering service, LocalDateTime start,
                                     Appointment.Source source, String rawMessage) {
        return repository.save(new Appointment(contact, service, start,
                Appointment.Status.PENDING, source, rawMessage));
    }

    @Transactional
    public Appointment approve(Long id, ServiceOffering service, LocalDateTime start) {
        Appointment a = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Solicitação não encontrada."));
        if (service != null) a.setService(service);
        if (start != null) a.setStartAt(start);
        if (a.getService() == null || a.getStartAt() == null) {
            throw new IllegalArgumentException("Informe serviço e horário para aprovar esta solicitação.");
        }
        checkConflict(a.getStartAt(), a.getService(), a.getId()).ifPresent(conflict -> {
            throw new ConflictException(conflict);
        });
        a.setStatus(Appointment.Status.CONFIRMED);
        return repository.save(a);
    }

    @Transactional
    public Appointment cancel(Long id) {
        Appointment a = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Agendamento não encontrado."));
        a.setStatus(Appointment.Status.CANCELLED);
        return repository.save(a);
    }

    public Appointment get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Agendamento não encontrado."));
    }

    public static class ConflictException extends RuntimeException {
        private final Conflict conflict;
        public ConflictException(Conflict conflict) {
            super("Horário ocupado por " + conflict.existing().getContact().getName());
            this.conflict = conflict;
        }
        public Conflict getConflict() { return conflict; }
    }
}
