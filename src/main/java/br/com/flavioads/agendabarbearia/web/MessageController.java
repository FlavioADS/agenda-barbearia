package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import br.com.flavioads.agendabarbearia.service.AppointmentService;
import br.com.flavioads.agendabarbearia.service.ContactService;
import br.com.flavioads.agendabarbearia.service.MessageParser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Fluxo da mensagem curta: /parse interpreta e devolve candidatos sem salvar;
 * /confirm salva após a confirmação (com desempate de homônimos e cadastro
 * rápido de contato novo).
 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private final MessageParser parser;
    private final ContactService contactService;
    private final AppointmentService appointmentService;
    private final ServiceRepository services;

    public MessageController(MessageParser parser, ContactService contactService,
                             AppointmentService appointmentService, ServiceRepository services) {
        this.parser = parser; this.contactService = contactService;
        this.appointmentService = appointmentService; this.services = services;
    }

    @PostMapping("/parse")
    public ApiDtos.ParseResponse parse(@Valid @RequestBody ApiDtos.ParseRequest req) {
        MessageParser.ParsedMessage parsed = parser.parse(req.text(), LocalDate.now(ZONE));
        ServiceOffering offering = services.findByNameIgnoreCase(parsed.serviceName()).orElse(null);
        List<ApiDtos.ContactDto> candidates = contactService.findCandidates(parsed.nameQuery())
                .stream().map(ApiDtos.ContactDto::of).toList();

        boolean slotFree = true;
        String conflictWith = null;
        LocalDateTime nextFree = null;
        if (parsed.date() != null && parsed.time() != null && offering != null) {
            var conflict = appointmentService.checkConflict(
                    LocalDateTime.of(parsed.date(), parsed.time()), offering, null);
            if (conflict.isPresent()) {
                slotFree = false;
                conflictWith = conflict.get().existing().getContact().getName();
                nextFree = conflict.get().nextFreeStart();
            }
        }
        return new ApiDtos.ParseResponse(parsed.raw(), parsed.nameQuery(), parsed.date(), parsed.time(),
                parsed.serviceName(), offering != null ? offering.getId() : null, parsed.complete(),
                parsed.missing(), candidates, slotFree, conflictWith, nextFree);
    }

    @PostMapping("/confirm")
    public ApiDtos.AppointmentDto confirm(@RequestBody ApiDtos.ConfirmMessageRequest req) {
        Contact contact;
        if (req.contactId() != null) {
            contact = contactService.list(null).stream()
                    .filter(c -> c.getId().equals(req.contactId())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Contato não encontrado."));
        } else {
            if (req.newContactName() == null || req.newContactPhone() == null) {
                throw new IllegalArgumentException("Selecione um contato ou cadastre nome e telefone.");
            }
            contact = contactService.create(req.newContactName(), req.newContactPhone());
        }
        ServiceOffering offering = services.findById(req.serviceId())
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado."));
        LocalDateTime start = LocalDateTime.of(req.date(), req.time());
        return ApiDtos.AppointmentDto.of(appointmentService.create(
                contact, offering, start, Appointment.Source.MESSAGE, req.raw()));
    }
}
