package br.com.flavioads.agendabarbearia.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "appointments")
public class Appointment {
    public enum Status { CONFIRMED, CANCELLED, PENDING }
    public enum Source { PANEL, MESSAGE, WHATSAPP_BARBER, WHATSAPP_CLIENT }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "service_id")
    private ServiceOffering service;
    /** Pode ser nulo numa solicitação pendente vinda de mensagem que não foi interpretada. */
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Status status;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
    private Source source;
    @Column(length = 1000)
    private String rawMessage;
    @Column(length = 500)
    private String notes;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Appointment() {}
    public Appointment(Contact contact, ServiceOffering service, LocalDateTime startAt,
                       Status status, Source source, String rawMessage) {
        this.contact = contact; this.service = service; this.startAt = startAt;
        this.endAt = (startAt != null && service != null) ? startAt.plusMinutes(service.getDurationMinutes()) : null;
        this.status = status; this.source = source; this.rawMessage = rawMessage;
    }
    public Long getId() { return id; }
    public Contact getContact() { return contact; }
    public ServiceOffering getService() { return service; }
    public void setService(ServiceOffering service) { this.service = service; recalcEnd(); }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; recalcEnd(); }
    public LocalDateTime getEndAt() { return endAt; }
    private void recalcEnd() {
        this.endAt = (startAt != null && service != null) ? startAt.plusMinutes(service.getDurationMinutes()) : null;
    }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Source getSource() { return source; }
    public String getRawMessage() { return rawMessage; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
}
