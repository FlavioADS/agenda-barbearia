package br.com.flavioads.agendabarbearia.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VCardParserTest {
    private final VCardParser parser = new VCardParser();

    @Test
    void importaFormatoAppleComItemTelEFoto() {
        String vcf = """
                BEGIN:VCARD
                VERSION:3.0
                PRODID:-//Apple Inc.//iPhone OS 17.0//EN
                N:Silva;João;;;
                FN:João Silva
                TEL;TYPE=CELL;TYPE=VOICE;TYPE=PREF:+55 11 98765-4321
                PHOTO;ENCODING=b;TYPE=JPEG:/9j/4AAQSkZJRgABAQAAAQABAAD
                 2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0a
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                N:Pedro;João;;;
                FN:João Pedro
                item1.TEL;TYPE=PREF:(11) 97654-3210
                item1.X-ABLabel:WhatsApp
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                N:Sem;Telefone;;;
                FN:Sem Telefone
                END:VCARD
                """;
        var result = parser.parse(vcf);
        assertThat(result.totalCards()).isEqualTo(3);
        assertThat(result.invalid()).isEqualTo(1);
        assertThat(result.contacts()).hasSize(2);
        assertThat(result.contacts().get(0).name()).isEqualTo("João Silva");
        assertThat(result.contacts().get(0).phone()).isEqualTo("11987654321");
        assertThat(result.contacts().get(1).name()).isEqualTo("João Pedro");
        assertThat(result.contacts().get(1).phone()).isEqualTo("11976543210");
    }

    @Test
    void decodificaQuotedPrintableEAcentos() {
        String vcf = "BEGIN:VCARD\r\nVERSION:3.0\r\n"
                + "FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Jos=C3=A9 =C3=81vila\r\n"
                + "TEL;TYPE=CELL:+55 61 99876-5432\r\nEND:VCARD\r\n";
        var result = parser.parse(vcf);
        assertThat(result.contacts()).hasSize(1);
        assertThat(result.contacts().get(0).name()).isEqualTo("José Ávila");
        assertThat(result.contacts().get(0).phone()).isEqualTo("61998765432");
    }

    @Test
    void prefereTelefonePrefECelular() {
        String vcf = """
                BEGIN:VCARD
                VERSION:3.0
                FN:Maria Clara
                TEL;TYPE=HOME:(11) 3456-7890
                TEL;TYPE=CELL;TYPE=PREF:(11) 91234-5678
                END:VCARD
                """;
        var result = parser.parse(vcf);
        assertThat(result.contacts().get(0).phone()).isEqualTo("11912345678");
    }

    @Test
    void arquivoVazioNaoQuebra() {
        var result = parser.parse("");
        assertThat(result.totalCards()).isZero();
        assertThat(result.contacts()).isEmpty();
    }
}
