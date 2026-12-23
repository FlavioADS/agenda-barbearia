package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.ContactRepository;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import br.com.flavioads.agendabarbearia.service.AppointmentService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {
    private final AppointmentService service;
    private final ContactRepository contacts;
    private final ServiceRepository services;

    public AppointmentController(AppointmentService service, ContactRepository contacts,
                                 ServiceRepository services) {
        this.service = service; this.contacts = contacts; this.services = services;
    }

    @GetMapping("/day")
    public List<ApiDtos.AppointmentDto> day(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.listDay(date).stream().map(ApiDtos.AppointmentDto::of).toList();
    }

    @GetMapping("/week")
    public List<ApiDtos.AppointmentDto> week(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.listWeek(date).stream().map(ApiDtos.AppointmentDto::of).toList();
    }

    @GetMapping("/pending")
    public List<ApiDtos.AppointmentDto> pending() {
        return service.listPending().stream().map(ApiDtos.AppointmentDto::of).toList();
    }

    @GetMapping("/{id}")
    public ApiDtos.AppointmentDto get(@PathVariable Long id) {
        return ApiDtos.AppointmentDto.of(service.get(id));
    }

    @PostMapping
    public ApiDtos.AppointmentDto create(@RequestBody ApiDtos.AppointmentRequest req) {
        Contact contact = contacts.findById(req.contactId())
                .orElseThrow(() -> new IllegalArgumentException("Contato não encontrado."));
        ServiceOffering offering = services.findById(req.serviceId())
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado."));
        return ApiDtos.AppointmentDto.of(service.create(contact, offering, req.startAt(),
                Appointment.Source.PANEL, null));
    }

    @PostMapping("/{id}/approve")
    public ApiDtos.AppointmentDto approve(@PathVariable Long id,
                                          @RequestBody(required = false) ApiDtos.ApproveRequest req) {
        ServiceOffering offering = (req != null && req.serviceId() != null)
                ? services.findById(req.serviceId())
                        .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado."))
                : null;
        return ApiDtos.AppointmentDto.of(service.approve(id, offering, req != null ? req.startAt() : null));
    }

    @PostMapping("/{id}/reject")
    public ApiDtos.AppointmentDto reject(@PathVariable Long id) {
        return ApiDtos.AppointmentDto.of(service.cancel(id));
    }

    @PostMapping("/{id}/cancel")
    public ApiDtos.AppointmentDto cancel(@PathVariable Long id) {
        return ApiDtos.AppointmentDto.of(service.cancel(id));
    }
}
