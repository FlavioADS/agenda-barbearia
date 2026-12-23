package br.com.flavioads.agendabarbearia.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;

/** Confirmação aguardando o "SIM" do barbeiro pelo WhatsApp. */
@Entity
@Table(name = "pending_confirmations")
public class PendingConfirmation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 20)
    private String barberPhone;
    @ManyToOne(optional = false) @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;
    @ManyToOne(optional = false) @JoinColumn(name = "service_id", nullable = false)
    private ServiceOffering service;
    @Column(nullable = false)
    private LocalDateTime startAt;
    @Column(nullable = false)
    private Instant expiresAt;
    @Column(length = 1000)
    private String rawMessage;

    protected PendingConfirmation() {}
    public PendingConfirmation(String barberPhone, Contact contact, ServiceOffering service,
                               LocalDateTime startAt, Instant expiresAt, String rawMessage) {
        this.barberPhone = barberPhone; this.contact = contact; this.service = service;
        this.startAt = startAt; this.expiresAt = expiresAt; this.rawMessage = rawMessage;
    }
    public Long getId() { return id; }
    public String getBarberPhone() { return barberPhone; }
    public Contact getContact() { return contact; }
    public ServiceOffering getService() { return service; }
    public LocalDateTime getStartAt() { return startAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public String getRawMessage() { return rawMessage; }
}
