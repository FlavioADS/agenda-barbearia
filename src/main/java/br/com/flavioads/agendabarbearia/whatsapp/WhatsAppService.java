package br.com.flavioads.agendabarbearia.whatsapp;

import br.com.flavioads.agendabarbearia.config.AppProperties;
import br.com.flavioads.agendabarbearia.domain.Appointment;
import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.domain.PendingConfirmation;
import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.PendingConfirmationRepository;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import br.com.flavioads.agendabarbearia.service.AppointmentService;
import br.com.flavioads.agendabarbearia.service.ContactService;
import br.com.flavioads.agendabarbearia.service.MessageParser;
import br.com.flavioads.agendabarbearia.util.PhoneNormalizer;
import br.com.flavioads.agendabarbearia.util.TextNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Regras do canal WhatsApp (número comercial com Cloud API oficial):
 * - Mensagem do barbeiro = comando ("João sexta 15h"); o sistema interpreta,
 *   responde pedindo confirmação e só salva quando ele responde "SIM".
 * - Mensagem de cliente = solicitação pendente para o barbeiro aprovar no painel.
 * O WhatsApp pessoal do barbeiro não é lido (não existe API oficial para isso).
 */
@Service
public class WhatsAppService {
    private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("EEE dd/MM 'às' HH:mm", new Locale("pt", "BR"));
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final AppProperties props;
    private final MessageParser messageParser;
    private final ContactService contactService;
    private final AppointmentService appointmentService;
    private final ServiceRepository serviceRepository;
    private final PendingConfirmationRepository pendingRepository;
    private final WhatsAppSender sender;

    public WhatsAppService(AppProperties props, MessageParser messageParser,
                           ContactService contactService, AppointmentService appointmentService,
                           ServiceRepository serviceRepository,
                           PendingConfirmationRepository pendingRepository,
                           WhatsAppSender sender) {
        this.props = props;
        this.messageParser = messageParser;
        this.contactService = contactService;
        this.appointmentService = appointmentService;
        this.serviceRepository = serviceRepository;
        this.pendingRepository = pendingRepository;
        this.sender = sender;
    }

    @Transactional
    public void handle(WhatsAppPayloadParser.IncomingMessage msg) {
        String fromNormalized = PhoneNormalizer.normalize(msg.from());
        String barberPhone = props.whatsapp() == null ? null
                : PhoneNormalizer.normalize(props.whatsapp().barberPhone());
        if (barberPhone != null && !barberPhone.isBlank() && barberPhone.equals(fromNormalized)) {
            handleBarberCommand(msg, fromNormalized);
        } else {
            handleClientRequest(msg, fromNormalized);
        }
    }

    private void handleBarberCommand(WhatsAppPayloadParser.IncomingMessage msg, String barberPhone) {
        String text = TextNormalizer.normalize(msg.text());
        if (text.equals("sim") || text.equals("confirmo") || text.equals("ok")) {
            confirmPending(msg, barberPhone);
            return;
        }
        if (text.equals("nao") || text.equals("cancelar")) {
            pendingRepository.deleteByBarberPhone(barberPhone);
            sender.sendText(msg.from(), "Tudo bem, não marquei nada.");
            return;
        }

        MessageParser.ParsedMessage parsed = messageParser.parse(msg.text(), LocalDate.now(ZONE));
        if (!parsed.complete()) {
            sender.sendText(msg.from(), "Não entendi tudo (faltou: " + String.join(", ", parsed.missing())
                    + "). Exemplo: \"João sexta 15h\" ou \"Maria amanhã 10h30 barba\".");
            return;
        }
        List<Contact> candidates = contactService.findCandidates(parsed.nameQuery());
        if (candidates.isEmpty()) {
            sender.sendText(msg.from(), "Não achei \"" + parsed.nameQuery()
                    + "\" nos contatos. Cadastre no painel ou confira o nome e tente de novo.");
            return;
        }
        if (candidates.size() > 1) {
            StringBuilder sb = new StringBuilder("Achei mais de um contato. Qual deles?\n");
            candidates.stream().limit(5).forEach(c ->
                    sb.append("- ").append(c.getName()).append(" (").append(c.getPhoneDisplay()).append(")\n"));
            sb.append("Responda com o nome completo, ex.: \"")
              .append(candidates.get(0).getName()).append(" sexta 15h\".");
            sender.sendText(msg.from(), sb.toString());
            return;
        }

        Contact contact = candidates.get(0);
        ServiceOffering service = findService(parsed.serviceName());
        LocalDateTime start = LocalDateTime.of(parsed.date(), parsed.time());
        var conflict = appointmentService.checkConflict(start, service, null);
        if (conflict.isPresent()) {
            var c = conflict.get();
            String suggestion = c.nextFreeStart() != null
                    ? " Próximo horário livre: " + c.nextFreeStart().format(FMT) + "." : "";
            sender.sendText(msg.from(), "Esse horário já está ocupado por "
                    + c.existing().getContact().getName() + "." + suggestion);
            return;
        }

        pendingRepository.deleteByBarberPhone(barberPhone);
        pendingRepository.save(new PendingConfirmation(barberPhone, contact, service, start,
                Instant.now().plusSeconds(15 * 60), msg.text()));
        sender.sendText(msg.from(), "Confirmo " + contact.getName() + ", " + start.format(FMT)
                + ", " + service.getName().toLowerCase(Locale.ROOT) + "? Responda SIM para salvar.");
    }

    private void confirmPending(WhatsAppPayloadParser.IncomingMessage msg, String barberPhone) {
        var pending = pendingRepository.findFirstByBarberPhoneOrderByIdDesc(barberPhone);
        if (pending.isEmpty() || pending.get().getExpiresAt().isBefore(Instant.now())) {
            sender.sendText(msg.from(), "Não há confirmação pendente (ou ela expirou). Mande o comando de novo, ex.: \"João sexta 15h\".");
            return;
        }
        PendingConfirmation p = pending.get();
        try {
            Appointment saved = appointmentService.create(p.getContact(), p.getService(), p.getStartAt(),
                    Appointment.Source.WHATSAPP_BARBER, p.getRawMessage());
            pendingRepository.deleteByBarberPhone(barberPhone);
            sender.sendText(msg.from(), "Marcado: " + saved.getContact().getName() + ", "
                    + saved.getStartAt().format(FMT) + ", "
                    + saved.getService().getName().toLowerCase(Locale.ROOT) + ".");
        } catch (AppointmentService.ConflictException e) {
            pendingRepository.deleteByBarberPhone(barberPhone);
            sender.sendText(msg.from(), "Não consegui salvar: " + e.getMessage() + ".");
        }
    }

    private void handleClientRequest(WhatsAppPayloadParser.IncomingMessage msg, String fromNormalized) {
        Contact contact = contactService.getOrCreate(msg.profileName(), fromNormalized);
        MessageParser.ParsedMessage parsed = messageParser.parse(msg.text(), LocalDate.now(ZONE));
        ServiceOffering service = findService(parsed.serviceName());
        LocalDateTime start = (parsed.date() != null && parsed.time() != null)
                ? LocalDateTime.of(parsed.date(), parsed.time()) : null;
        appointmentService.createPending(contact, service, start,
                Appointment.Source.WHATSAPP_CLIENT, msg.text());
        log.info("Solicitação pendente de {}: {}", fromNormalized, msg.text());
        sender.sendText(msg.from(), "Recebido! Vou confirmar seu horário e já te respondo por aqui.");
    }

    private ServiceOffering findService(String serviceName) {
        return serviceRepository.findByNameIgnoreCase(serviceName)
                .or(() -> serviceRepository.findByActiveTrueOrderByNameAsc().stream().findFirst())
                .orElseThrow(() -> new IllegalStateException("Nenhum serviço cadastrado."));
    }
}
