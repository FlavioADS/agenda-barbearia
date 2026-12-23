package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.domain.Contact;
import br.com.flavioads.agendabarbearia.repository.ContactRepository;
import br.com.flavioads.agendabarbearia.util.PhoneNormalizer;
import br.com.flavioads.agendabarbearia.util.TextNormalizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ContactService {
    private final ContactRepository repository;
    private final VCardParser vCardParser;

    public ContactService(ContactRepository repository, VCardParser vCardParser) {
        this.repository = repository;
        this.vCardParser = vCardParser;
    }

    public record ImportResult(int totalCards, int imported, int duplicates, int invalid) {}

    public List<Contact> list(String query) {
        List<Contact> all = repository.findAllByOrderByNameAsc();
        if (query == null || query.isBlank()) return all;
        String q = TextNormalizer.normalize(query);
        return all.stream()
                .filter(c -> TextNormalizer.normalize(c.getName()).contains(q)
                        || c.getPhone().contains(q.replaceAll("\\D", "")) && !q.replaceAll("\\D", "").isEmpty())
                .toList();
    }

    /** Candidatos para desempate: nome normalizado contém a busca, melhores primeiro. */
    public List<Contact> findCandidates(String nameQuery) {
        if (nameQuery == null || nameQuery.isBlank()) return List.of();
        String q = TextNormalizer.normalize(nameQuery);
        return repository.findAll().stream()
                .filter(c -> {
                    String n = TextNormalizer.normalize(c.getName());
                    return n.contains(q) || q.contains(n)
                            || n.startsWith(q.split(" ")[0]);
                })
                .sorted(Comparator.comparingInt(c -> score(TextNormalizer.normalize(c.getName()), q)))
                .limit(10)
                .toList();
    }

    private int score(String name, String q) {
        if (name.equals(q)) return 0;
        if (name.startsWith(q)) return 1;
        if (name.contains(q)) return 2;
        return 3;
    }

    @Transactional
    public Contact create(String name, String rawPhone) {
        String phone = PhoneNormalizer.normalize(rawPhone);
        if (!PhoneNormalizer.isValid(phone)) {
            throw new IllegalArgumentException("Telefone inválido: informe DDD + número.");
        }
        return repository.findByPhone(phone).orElseGet(() ->
                repository.save(new Contact(name.trim(), phone, PhoneNormalizer.display(phone))));
    }

    @Transactional
    public Contact update(Long id, String name, String rawPhone) {
        Contact c = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Contato não encontrado."));
        String phone = PhoneNormalizer.normalize(rawPhone);
        if (!PhoneNormalizer.isValid(phone)) {
            throw new IllegalArgumentException("Telefone inválido: informe DDD + número.");
        }
        repository.findByPhone(phone).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new IllegalArgumentException("Já existe um contato com esse telefone: " + other.getName());
            }
        });
        c.setName(name.trim());
        c.setPhone(phone);
        c.setPhoneDisplay(PhoneNormalizer.display(phone));
        return repository.save(c);
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    public Contact getOrCreate(String name, String normalizedPhone) {
        return repository.findByPhone(normalizedPhone).orElseGet(() ->
                repository.save(new Contact(
                        name == null || name.isBlank() ? "Cliente " + PhoneNormalizer.display(normalizedPhone) : name.trim(),
                        normalizedPhone, PhoneNormalizer.display(normalizedPhone))));
    }

    @Transactional
    public ImportResult importVCard(String content) {
        VCardParser.ParseResult parsed = vCardParser.parse(content);
        Set<String> existing = new HashSet<>();
        repository.findAll().forEach(c -> existing.add(c.getPhone()));
        int imported = 0, duplicates = 0;
        for (VCardParser.ParsedContact pc : parsed.contacts()) {
            if (!existing.add(pc.phone())) { duplicates++; continue; }
            repository.save(new Contact(pc.name(), pc.phone(), PhoneNormalizer.display(pc.phone())));
            imported++;
        }
        return new ImportResult(parsed.totalCards(), imported, duplicates, parsed.invalid());
    }
}
