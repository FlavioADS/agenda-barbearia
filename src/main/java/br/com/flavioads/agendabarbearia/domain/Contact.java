package br.com.flavioads.agendabarbearia.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "contacts")
public class Contact {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 160)
    private String name;
    /** Telefone normalizado (DDD + número, sem +55), único — base da deduplicação. */
    @Column(nullable = false, unique = true, length = 20)
    private String phone;
    @Column(length = 30)
    private String phoneDisplay;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Contact() {}
    public Contact(String name, String phone, String phoneDisplay) {
        this.name = name; this.phone = phone; this.phoneDisplay = phoneDisplay;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPhoneDisplay() { return phoneDisplay; }
    public void setPhoneDisplay(String phoneDisplay) { this.phoneDisplay = phoneDisplay; }
    public Instant getCreatedAt() { return createdAt; }
}
