package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.service.ContactService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {
    private final ContactService service;
    public ContactController(ContactService service) { this.service = service; }

    @GetMapping
    public List<ApiDtos.ContactDto> list(@RequestParam(required = false) String q) {
        return service.list(q).stream().map(ApiDtos.ContactDto::of).toList();
    }

    @PostMapping
    public ApiDtos.ContactDto create(@Valid @RequestBody ApiDtos.ContactRequest req) {
        return ApiDtos.ContactDto.of(service.create(req.name(), req.phone()));
    }

    @PutMapping("/{id}")
    public ApiDtos.ContactDto update(@PathVariable Long id, @Valid @RequestBody ApiDtos.ContactRequest req) {
        return ApiDtos.ContactDto.of(service.update(id, req.name(), req.phone()));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    /** Importação de contatos exportados do iPhone/iCloud (arquivo .vcf). */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiDtos.ImportResponse importVcf(@RequestParam("file") MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        ContactService.ImportResult r = service.importVCard(content);
        return new ApiDtos.ImportResponse(r.totalCards(), r.imported(), r.duplicates(), r.invalid());
    }
}
