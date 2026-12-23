package br.com.flavioads.agendabarbearia.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "services")
public class ServiceOffering {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 80)
    private String name;
    @Column(nullable = false)
    private int durationMinutes;
    @Column(precision = 10, scale = 2)
    private BigDecimal price;
    @Column(nullable = false)
    private boolean active = true;

    protected ServiceOffering() {}
    public ServiceOffering(String name, int durationMinutes, BigDecimal price) {
        this.name = name; this.durationMinutes = durationMinutes; this.price = price;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
