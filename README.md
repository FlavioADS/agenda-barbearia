# Agenda da Barbearia

Sistema para o barbeiro administrar os horários que os clientes pedem pelo
WhatsApp — sem obrigar o cliente a usar aplicativo de agendamento.

## O problema

O barbeiro atende pelo WhatsApp pessoal (iPhone): o cliente pede um horário,
ele confirma na conversa, e depois precisa lembrar quem marcou o quê. Agenda
de papel e memória falham; aplicativos de agendamento online mudam o hábito
do cliente, que ele não quer mudar.

## Como funciona

1. O cliente pede horário no WhatsApp pessoal do barbeiro, como sempre.
2. O barbeiro confirma com o cliente.
3. O barbeiro manda uma mensagem curta para o sistema — `João sexta 15h` —
   ou lança direto no painel web.
4. O sistema identifica o contato entre os contatos importados do iPhone,
   pede confirmação (com desempate quando há homônimos) e salva na agenda.
5. No painel, ele vê o dia e a semana, o próximo cliente, cancela horários
   e aprova solicitações.

Evolução preparada: com um **número comercial na WhatsApp Cloud API oficial**
da Meta, mensagens de clientes viram solicitações pendentes no painel e
comandos do barbeiro (`João sexta 15h` → "responda SIM") viram agendamentos.

> **Limitação honesta:** não existe API oficial para ler o WhatsApp pessoal
> de alguém. Este projeto não usa automações não oficiais (que violam os
> termos do WhatsApp e podem banir o número do barbeiro). Por isso o fluxo
> é: ele confirma com o cliente e manda a mensagem curta ao sistema — dois
> toques, sem risco para o número de trabalho dele.

## Funcionalidades

- **Contatos**: CRUD, busca sem acento, importação de arquivo `.vcf`
  exportado do iPhone/iCloud (parser próprio para o formato da Apple:
  `itemN.TEL`, parâmetros `TYPE=` maiúsculos, linhas dobradas, acentos,
  foto ignorada), deduplicação por telefone normalizado e relatório de
  importados/duplicados/ignorados.
- **Serviços**: nome, duração e preço opcional. Seed inicial: corte (30 min),
  barba (20 min) e combo (50 min).
- **Agendamentos**: visão de dia e semana, próximo cliente, cancelamento,
  detecção de conflito por sobreposição considerando a duração do serviço,
  com sugestão do próximo horário livre.
- **Mensagem rápida**: parser em pt-BR (`João sexta 15h`,
  `Maria amanhã 10h30 barba`, `Pedro sábado 9h combo`, `Ana 26/12 14:00`),
  interpretação sem salvar, desempate de homônimos e cadastro rápido de
  contato novo.
- **Solicitações pendentes**: pedidos vindos do WhatsApp comercial aguardam
  aprovação do barbeiro no painel.
- **WhatsApp Cloud API**: webhook de verificação e recebimento, validação
  de assinatura `X-Hub-Signature-256`, comando do barbeiro com confirmação
  por "SIM", solicitação de cliente como pendência e resposta automática
  quando o envio está configurado.
- **Segurança**: painel e API administrativa com autenticação (usuário e
  senha por variáveis de ambiente); apenas o webhook é público. Segredos
  só por ambiente — veja `.env.example`.

## Tecnologias e escolhas de arquitetura

Java 17 · Spring Boot 3 · Spring Web · Spring Data JPA · Spring Security ·
Flyway · H2 em arquivo (padrão local) · PostgreSQL (perfil opcional) ·
HTML/CSS/JS sem framework (mobile-first) · Docker (opcional) · GitHub Actions.

É **um único monolito** Spring Boot servindo a API e o painel web — sem
microsserviços, filas, cache externo ou peças extras. A escolha é de
propósito: é a agenda de **uma** barbearia, com um usuário e poucos milhares
de contatos; infraestrutura além disso seria custo e complexidade sem
benefício. Java/Spring Boot porque é a stack do autor (o projeto também é
peça de portfólio para vagas de desenvolvedor back-end Java júnior) e porque
resolve bem esse tamanho de problema com testes, segurança e integração HTTP
maduros.

O banco padrão é **H2 em arquivo** (`./data/`): roda local e hospeda barato
sem instalar banco nenhum. PostgreSQL entra só como **perfil opcional**
(`prod`) para quando houver um banco gerenciado disponível — não é
requisito para rodar. Docker/docker-compose são opção de empacotamento,
não o único caminho: o jeito principal de rodar é só com Java e Maven,
como mostrado abaixo.

## Como rodar

### Local, sem instalar banco (perfil dev, H2)

Pré-requisito: JDK 17.

```bash
./mvnw spring-boot:run
```

Abra <http://localhost:8080> — usuário `admin`, senha `admin`
(altere com `ADMIN_USERNAME`/`ADMIN_PASSWORD`).

### Com Docker (app + PostgreSQL)

```bash
cp .env.example .env   # ajuste senhas e tokens
docker compose up --build
```

Abra <http://localhost:8080>.

### Testes

```bash
./mvnw test
```

Cobrem o parser de mensagens, o parser/importação de vCard no formato
Apple, conflito de agendamento e próximo horário livre, deduplicação de
contatos, interpretação do payload da Meta e a verificação do webhook.

## Variáveis de ambiente

Veja [`.env.example`](.env.example). As principais:

| Variável | Para quê |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` (H2) ou `prod` (PostgreSQL) |
| `DATABASE_URL` / `DATABASE_USERNAME` / `DATABASE_PASSWORD` | Banco em produção |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | Acesso ao painel |
| `BUSINESS_OPEN_TIME` / `BUSINESS_CLOSE_TIME` | Horário comercial (sugestão de horário livre) |
| `WHATSAPP_VERIFY_TOKEN` | Token de verificação do webhook (você inventa) |
| `WHATSAPP_ACCESS_TOKEN` | Token de acesso do app na Meta (envio de respostas) |
| `WHATSAPP_PHONE_NUMBER_ID` | ID do número comercial na Meta |
| `WHATSAPP_APP_SECRET` | Validação de assinatura do webhook |
| `WHATSAPP_BARBER_PHONE` | Telefone do barbeiro com DDD, só dígitos (comandos) |

## Importar os contatos do iPhone

É uma vez só, na implantação. Depois, clientes novos entram pelo próprio
fluxo de agendamento.

**Pelo iPhone:** app **Contatos** → botão de listas → toque e segure em
**Todos os Contatos** → **Exportar** → deixe nome e **todos os tipos de
telefone** selecionados → **Salvar em Arquivos**. No painel, aba Contatos,
escolha o arquivo `.vcf` e importe.

**Pelo computador:** [icloud.com/contacts](https://www.icloud.com/contacts) →
menu da lista → **Selecionar Todos os Contatos** → **Exportar vCard**.
Envie o arquivo para o celular (ou importe pelo computador mesmo).

O sistema guarda apenas nome e telefone, deduplica pelo telefone
normalizado e informa quantos entraram, quantos já existiam e quantos
foram ignorados (sem telefone, por exemplo).

## Configurar o WhatsApp Cloud API (opcional)

Sem isso, o sistema funciona normalmente pelo painel e pela mensagem
rápida simulada. Para o número comercial atender de verdade:

1. Crie um app em [developers.facebook.com](https://developers.facebook.com)
   e adicione o produto **WhatsApp**.
2. Registre um número comercial (não pode ser o WhatsApp pessoal em uso)
   e anote o **Phone Number ID**.
3. Gere um token de acesso permanente (usuário do sistema) e anote o
   **App Secret** do app.
4. Hospede esta aplicação com HTTPS público e configure o webhook na Meta:
   - URL: `https://seu-dominio/webhooks/whatsapp`
   - Token de verificação: o mesmo valor de `WHATSAPP_VERIFY_TOKEN`
   - Assine o campo **messages**.
5. Preencha as variáveis `WHATSAPP_*` no `.env` (incluindo
   `WHATSAPP_BARBER_PHONE` com o telefone pessoal do barbeiro — mensagens
   vindas dele são tratadas como comandos; as dos clientes viram
   solicitações pendentes).
6. Teste: mande `João sexta 15h` do telefone do barbeiro para o número
   comercial; o sistema responde pedindo confirmação. Responda `SIM`.

Observações: a Meta cobra por conversa iniciada pela empresa fora da janela
de 24h; respostas dentro da janela de atendimento são o uso típico aqui.
Confira as regras atuais de preços e templates na documentação da Meta.

## Estrutura do projeto

```
src/main/java/br/com/flavioads/agendabarbearia/
├── config/        segurança, propriedades, seed de serviços
├── domain/        Contact, ServiceOffering, Appointment, PendingConfirmation
├── repository/    Spring Data JPA
├── service/       parsers (mensagem e vCard), contatos, agendamentos
├── util/          normalização de texto e telefone brasileiro
├── web/           controllers REST, DTOs e webhook
└── whatsapp/      payload da Meta, regras do canal e envio Graph API
src/main/resources/
├── static/        painel web (HTML/CSS/JS)
├── db/migration/  Flyway
└── application*.yml
src/test/          testes automatizados
```

## Roadmap

- [ ] Lembrete automático para o cliente no dia anterior (template da Meta)
- [ ] Histórico do cliente (últimos cortes, quem sumiu há mais de um mês)
- [ ] Bloqueio de horários (folga, almoço, feriado)
- [ ] Relatório simples do dia/semana (atendimentos e faturamento estimado)
- [ ] Usuários no banco (mais de um barbeiro por agenda)
- [ ] App nativo iOS com sincronização automática de contatos (se virar produto)

## Licença

[MIT](LICENSE)
