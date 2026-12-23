package br.com.flavioads.agendabarbearia.service;

import br.com.flavioads.agendabarbearia.repository.ContactRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ContactServiceTest {
    @Autowired ContactService contacts;
    @Autowired ContactRepository repository;

    @Test
    void importacaoDeduplicaPorTelefoneNormalizado() {
        String vcf = """
                BEGIN:VCARD
                VERSION:3.0
                FN:João Silva
                TEL;TYPE=CELL;TYPE=PREF:+55 11 98765-4321
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                FN:João Silva (duplicado)
                TEL;TYPE=CELL:(11) 98765-4321
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                FN:Maria Clara
                TEL;TYPE=CELL:11912345678
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                FN:Sem Telefone
                END:VCARD
                """;
        var result = contacts.importVCard(vcf);
        assertThat(result.totalCards()).isEqualTo(4);
        assertThat(result.imported()).isEqualTo(2);
        assertThat(result.duplicates()).isEqualTo(1);
        assertThat(result.invalid()).isEqualTo(1);

        // Reimportar o mesmo arquivo não duplica ninguém
        var again = contacts.importVCard(vcf);
        assertThat(again.imported()).isZero();
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void buscaSemAcentoECandidatosParaDesempate() {
        contacts.create("João Silva", "(11) 98765-4321");
        contacts.create("João Pedro", "(11) 97654-3210");
        contacts.create("Maria Clara", "(11) 91234-5678");

        assertThat(contacts.list("joao")).hasSize(2);
        assertThat(contacts.findCandidates("joao")).hasSize(2);
        assertThat(contacts.findCandidates("maria")).hasSize(1);
    }
}
