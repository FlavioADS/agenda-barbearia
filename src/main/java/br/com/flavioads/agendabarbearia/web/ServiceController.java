package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceController {
    private final ServiceRepository repository;
    public ServiceController(ServiceRepository repository) { this.repository = repository; }

    @GetMapping
    public List<ApiDtos.ServiceDto> list() {
        return repository.findByActiveTrueOrderByNameAsc().stream().map(ApiDtos.ServiceDto::of).toList();
    }

    @PostMapping
    public ApiDtos.ServiceDto create(@Valid @RequestBody ApiDtos.ServiceRequest req) {
        return ApiDtos.ServiceDto.of(repository.save(
                new ServiceOffering(req.name().trim(), req.durationMinutes(), req.price())));
    }

    @PutMapping("/{id}")
    public ApiDtos.ServiceDto update(@PathVariable Long id, @Valid @RequestBody ApiDtos.ServiceRequest req) {
        ServiceOffering s = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado."));
        s.setName(req.name().trim());
        s.setDurationMinutes(req.durationMinutes());
        s.setPrice(req.price());
        return ApiDtos.ServiceDto.of(repository.save(s));
    }

    /** Exclusão lógica: o serviço some das listas, agendamentos antigos são preservados. */
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        repository.findById(id).ifPresent(s -> { s.setActive(false); repository.save(s); });
    }
}
