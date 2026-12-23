package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record ContactDto(Long id, String name, String phone, String phoneDisplay) {
        public static ContactDto of(Contact c) {
            return new ContactDto(c.getId(), c.getName(), c.getPhone(), c.getPhoneDisplay());
        }
    }
    public record ContactRequest(@NotBlank String name, @NotBlank String phone) {}

    public record ServiceDto(Long id, String name, int durationMinutes, BigDecimal price, boolean active) {
        public static ServiceDto of(ServiceOffering s) {
            return new ServiceDto(s.getId(), s.getName(), s.getDurationMinutes(), s.getPrice(), s.isActive());
        }
    }
    public record ServiceRequest(@NotBlank String name, @Min(5) int durationMinutes, BigDecimal price) {}

    public record AppointmentDto(Long id, ContactDto contact, ServiceDto service,
                                 LocalDateTime startAt, LocalDateTime endAt,
                                 String status, String source, String rawMessage) {
        public static AppointmentDto of(Appointment a) {
            return new AppointmentDto(a.getId(), ContactDto.of(a.getContact()),
                    a.getService() == null ? null : ServiceDto.of(a.getService()),
                    a.getStartAt(), a.getEndAt(), a.getStatus().name(), a.getSource().name(),
                    a.getRawMessage());
        }
    }
    public record AppointmentRequest(Long contactId, Long serviceId, LocalDateTime startAt) {}
    public record ApproveRequest(Long serviceId, LocalDateTime startAt) {}

    public record ParseRequest(@NotBlank String text) {}
    public record ParseResponse(String raw, String nameQuery, LocalDate date, LocalTime time,
                                String serviceName, Long serviceId, boolean complete,
                                List<String> missing, List<ContactDto> candidates,
                                boolean slotFree, String conflictWith, LocalDateTime nextFreeStart) {}

    public record ConfirmMessageRequest(Long contactId, String newContactName, String newContactPhone,
                                        Long serviceId, LocalDate date, LocalTime time, String raw) {}

    public record ImportResponse(int totalCards, int imported, int duplicates, int invalid) {}
    public record ErrorResponse(String error, String conflictWith, LocalDateTime nextFreeStart) {}
}
