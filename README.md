# Pautas · Secom Lagoa Serena

Um canal único para as 12 secretarias sugerirem pautas à Secretaria de Comunicação: da sugestão à matéria publicada, com prazos controlados, avisos no celular e relatório mensal para o prefeito.

**Demonstração:** <https://sistema-secom-lake.vercel.app>. Se o primeiro acesso demorar até 1 minuto, é o servidor gratuito acordando. Na tela de entrada, escolha um perfil e entre com um clique, sem senha:

| Perfil | Quem é | O que vale mostrar |
|---|---|---|
| Secretaria | Marina Lopes, assessora da Saúde | Colar uma mensagem de WhatsApp e ver o formulário se preencher sozinho; a antecedência calculada na hora; acompanhar o status como um rastreio de encomenda; responder a uma pergunta da Secom; compartilhar o link publicado |
| Secretaria | Carlos Menezes, assessor de Obras | Uma pauta sigilosa (com embargo), que nenhuma outra secretaria enxerga |
| Editor | Ricardo Alves | Quadro com semáforo de prazo; arrastar para "Em produção" e escolher o jornalista pela carga de trabalho; agenda com choques de horário |
| Jornalista | Paula Ribeiro | Ficha completa (porta-voz, telefone, WhatsApp), conversa com a secretaria, marcar como publicada com o link |
| Secretário de Comunicação | Fernando Castro | Painel do mês, planilha e relatório em PDF para o prefeito; tela **Equipe**: cadastrar uma pessoa e receber a senha provisória com a mensagem pronta para o WhatsApp |

Em cada perfil, ative **"Avisos neste aparelho"** (no sino ou no convite da tela inicial) para receber as notificações no celular, mesmo com o sistema fechado.

> A primeira visita do dia pode levar cerca de 50 s: o servidor gratuito do Render adormece sem uso. A tela de entrada avisa quando isso acontece.

---

## O que resolve (falas do briefing → solução)

| O que ouvimos | Como o sistema resolve |
|---|---|
| "As sugestões chegam por três grupos de WhatsApp, por e-mail e por telefone." | Um canal único: um app instalável no celular (PWA). Quem já tem a mensagem pronta **cola o texto**, e o sistema extrai data, hora, local, porta-voz e telefone. O rascunho é salvo sozinho, e nenhuma sugestão se perde numa conversa |
| "Metade chega sem o básico… ainda com '[telefone]'." | O envio é **barrado** sem data, local, porta-voz e telefone válido, e também com sobras do modelo (`[telefone]`, `XX/XX`, `____`). A regra vale no navegador, no servidor e no banco (constraint). Uma lista de conferência mostra o que falta |
| "Pauta de evento tem que chegar com 5 dias úteis de antecedência." | A antecedência é calculada enquanto a pessoa digita, mostrando os feriados no caminho. Fora do prazo, o envio é aceito, mas fica sinalizado para a Secom e registrado no relatório |
| "A Secom responde em até 2 dias úteis… o tempo parado na secretaria não pode contar." | Um relógio de prazo **que pausa** quando a Secom faz uma pergunta e retoma quando a secretaria responde. O semáforo tem os estados no prazo, atenção (≤ 24 h), atrasada, pausada e cumprida/descumprida |
| "Não sei se vai sair, se foi recusada, nem por quê… quero o link." | Linha do tempo no estilo de rastreio, motivo do arquivamento em linguagem clara, link da matéria com botão de compartilhar no WhatsApp e **aviso no celular** a cada mudança |
| "Cada secretaria tem que ver só as próprias pautas." | Escopo por papel na API **e** Row Level Security no Postgres. Testado entrando direto no banco como a API pública do Supabase faria |
| "Fico sabendo que uma pauta é minha quando o editor me chama." | **Aviso no celular** quando a pauta é atribuída, e uma ficha única com contato clicável, dados, porta-voz e conversa |
| "Todo fim de mês o prefeito me pergunta… eu monto isso na mão." | Painel com comparação ao mês anterior, ranking das secretarias, prazos cumpridos e destaques escritos automaticamente. Também gera um relatório A4 (imprimir ou salvar em PDF) e uma planilha para o Excel |

Além do que foi pedido:
- quadro kanban com arrastar e soltar e carga de trabalho por jornalista;
- agenda editorial com alerta de dois eventos no mesmo dia;
- pauta sigilosa com embargo, que não pode ser publicada antes da data;
- trilha de auditoria imutável;
- tela **Equipe**: a Secom cadastra, edita e desativa pessoas sem mexer no banco. Quem é cadastrado recebe uma senha provisória e cria a própria no primeiro acesso;
- modo escuro.

## Arquitetura

```mermaid
flowchart LR
  U[Navegador / PWA] -->|HTTPS| V[Vercel<br/>React 18.2 estático]
  V -->|/api/* rewrite| R[Render<br/>Spring Boot · Java 21]
  U -->|login · JWT| SA[Supabase Auth]
  U -.->|Realtime · WebSocket| SR[Supabase Realtime]
  R -->|JDBC · pooler| DB[(Supabase Postgres<br/>RLS)]
  R -->|valida JWT via JWKS| SA
  R -->|Web Push cifrado| P[Serviços de push<br/>Google · Apple · Mozilla]
  SR --- DB
```

- **Mesma origem.** A Vercel repassa `/api/*` ao Render, então o navegador só conversa com um domínio. Não há CORS no caminho principal, e a CSP fica estrita.
- **Supabase faz o que faz bem:** autenticação, banco e tempo real. As regras de negócio ficam no Java. O navegador **não grava** direto no banco: o RLS libera só leitura e revoga escrita dos papéis `anon` e `authenticated`.
- **Backend:**
  - Spring Boot 3.4 com virtual threads e `JdbcClient` com SQL explícito, sem JPA. As consultas ficam previsíveis e a aplicação cabe nos 512 MB do plano gratuito.
  - Flyway para as migrações e Caffeine como cache.
- **Frontend:** Vite, TypeScript estrito, Tailwind e TanStack Query. As rotas carregam sob demanda, e a entrada tem cerca de 14 KB gzip (mais ~126 KB das bibliotecas React, React Query e Supabase).
- **Avisos no celular (Web Push):**
  - Implementados com a criptografia do próprio JDK, seguindo a RFC 8291 (cifragem) e a RFC 8292 (VAPID). Não há dependência nova nem conta em serviço de terceiros.
  - O par de chaves VAPID é gerado na primeira subida e guardado no banco, numa tabela sem acesso público.
  - O envio sai só depois do commit e só para serviços de push conhecidos, o que protege contra SSRF.

```
api/   Spring Boot
  dominio/       regras puras: dias úteis, relógio de prazo, máquina de estados, validação
  pauta/         API de pautas (controller → service → repository)
  notificacao/   notificações no app e no celular (push/)
  relatorio/     indicadores do mês
  demo/          perfis e ~3 meses de dados fictícios gerados pelas regras reais
web/   React 18.2 (PWA)
  lib/           extrator de mensagens, dias úteis, lista de conferência, planilha
  pages/         telas por perfil: secretaria, secom, jornalista
```

## Regras de negócio e decisões

**Dias úteis.** De segunda a sexta, menos os feriados nacionais e o aniversário da cidade (14/09). Os feriados nacionais, por lei, são:
- os fixos: 1/1, 21/4, 1/5, 7/9, 12/10, 2/11, 15/11, 25/12 e 20/11 (Consciência Negra, desde 2024 pela Lei 14.759/2023);
- um único móvel: a **Sexta-feira da Paixão**, calculada a partir da Páscoa.

*Decisão:* Carnaval e Corpus Christi são **pontos facultativos**, não feriados nacionais, e por isso contam como dia útil, como diz o briefing. Se a prefeitura decretar folga, basta incluí-los em `CalendarioUteis.calcularFeriados`. O app web usa a lista de feriados que o servidor envia, então a regra existe num lugar só.

**Antecedência do evento.** Conta os dias úteis no intervalo (envio, evento]: o dia do envio não conta e o dia do evento conta. Exemplo: enviada na terça 08/09/2026 para o dia 15/09, a pauta tem 4 dias úteis (o 14/09 não conta) e fica sinalizada; para o dia 16/09, tem 5.

**Prazo de resposta da Secom (2 dias úteis).**
- Contado em horas úteis: cada dia útil vale 24 h. Enviada na sexta às 15 h, a pauta vence na terça às 15 h.
- **Pausa** quando a Secom pergunta algo à secretaria e **retoma** com a resposta. Uma segunda pergunta durante a espera não muda nada.
- **Termina** na decisão: aprovar para produção ou arquivar com motivo.
- Exemplo testado: enviada sexta 15 h, pergunta na segunda 10 h (19 h consumidas), resposta na quinta 16 h. O prazo vai para sexta às 21 h, e a aprovação na sexta às 20 h conta como **cumprida** (47 h), apesar de terem passado 5 dias úteis no calendário.
- Se a secretaria cancela, o prazo deixa de valer e não entra no relatório.

**Básico obrigatório.** Data, local, porta-voz e telefone valem para **todo** tipo de pauta, com a pergunta adaptada ao tipo: numa campanha, "Início da campanha" e "Onde acontece"; num serviço, "A partir de quando vale" e "Onde vale". O horário só é obrigatório em evento.

**Fluxo.**
```
Nova → Em análise ⇄ Aguardando secretaria
          ├→ Em produção → Publicada (link https)
          └→ Arquivada (motivo obrigatório)      · a secretaria pode cancelar antes da decisão
```
A máquina de estados (`AcaoPauta`) define quem pode fazer o quê e de qual status para qual. Cada ação vira um evento na trilha de auditoria, que nem o dono do banco consegue alterar: um trigger bloqueia `UPDATE` e `DELETE`.

## Segurança

- **JWT do Supabase:** validado no backend com JWKS, emissor e audiência. Papel e secretaria vêm da tabela `perfis`, nunca do token nem do navegador.
- **Isolamento em duas camadas:**
  - Na API, o escopo por secretaria é aplicado em toda consulta. Pauta alheia responde 404, sem nem confirmar que ela existe.
  - No banco, o RLS cobre pautas, mensagens, histórico, notificações e perfis. Notas internas da Secom e eventos internos não chegam às secretarias.
- **Escrita direta no banco** é negada a todos (`anon` e `authenticated`), assim como a leitura das chaves do servidor, das inscrições de push e do histórico do Flyway.
- **Equipe:**
  - o gestor cadastra qualquer papel; o editor, só assessorias e jornalistas;
  - ninguém se desativa nem muda o próprio papel;
  - desativar corta o acesso na hora, sem apagar o histórico das pautas: o perfil fica inativo e a senha vira uma aleatória que ninguém conhece. Não usamos o bloqueio do Supabase, que é conferido antes da senha e revelaria a qualquer um, só pelo e-mail, que a conta existe. Para quem tenta entrar, conta desativada e senha errada recebem a mesma resposta;
  - reativar gera uma senha provisória nova;
  - com o modo demonstração ligado, as personas não podem ser alteradas.
- **Concorrência:** `SELECT … FOR UPDATE` nas ações e versão otimista na edição.
- **Proteções gerais:**
  - limite de requisições por IP;
  - CSP estrita, HSTS e `frame-ancestors 'none'`;
  - erros no formato RFC 9457, sem stack trace;
  - senha das personas só no servidor.

## Como testar

```bash
cd api && mvn test        # 116 testes (Java 21; o Postgres de teste já vem embutido, sem Docker)
cd web && npm test        # 41 testes
```

| O que | Onde | Como |
|---|---|---|
| Dias úteis | `CalendarioUteisTest`, `diasUteis.test.ts` | Lista completa de feriados de 2026; Paixão de Cristo de 2024 a 2028; Carnaval e Corpus Christi contando como dia útil; 14/09 em dia de semana e em domingo; virada de ano; 251 dias úteis em 2026 |
| Prazo com pausa | `PrazoRespostaIntegracaoTest` | Serviço e banco reais com relógio controlado: pausa e retomada, várias idas e vindas, arquivar durante a espera, feriado e 14/09 no meio do prazo, envio no fim de semana, relatório do mês |
| Isolamento no banco | `IsolamentoBancoRlsTest` | Entra no Postgres **como o PostgREST do Supabase** (`SET ROLE authenticated` + JWT da sessão), sem passar pelo Java. Confere que uma secretaria não lê pautas, mensagens, histórico ou notificações de outra; que ninguém escreve direto; e que o anônimo não lê nada. O banco de teste parte dos privilégios padrão do Supabase, que liberam tudo, para provar que as migrações fecham o acesso |
| Isolamento na API | `IsolamentoApiTest` | Listagem, detalhe, ações, agenda e relatório para cada perfil |
| Básico obrigatório | `PrazoRespostaIntegracaoTest`, `checklistPauta.test.ts` | Envio sem data, local, porta-voz ou telefone, ou com "[telefone]"; recusa também direto no banco |
| Avisos no celular | `CriptografiaWebPushTest`, `PushIntegracaoTest` | Reproduz byte a byte o exemplo da RFC 8291. Um serviço de push falso recebe a notificação, o teste a decifra como o celular faria, confere que inscrições expiradas somem e que endereços internos são recusados |
| Equipe | `EquipeIntegracaoTest`, `EquipeDemonstracaoTest`, `equipe.test.ts` | Quem pode cadastrar quem; senha provisória e troca obrigatória; e-mail único sem diferenciar maiúsculas; acesso cortado na hora ao desativar, mesmo com o perfil em cache; personas da demonstração intocadas |
| Demonstração | `SemeadorDemoTest` | Gera ~3 meses de uso real (centenas de ações pelo mesmo serviço das telas) em três datas diferentes |

Estes testes de integração pegaram dois bugs que os testes de unidade não viam, antes de qualquer deploy: uma migração que travaria a primeira subida no Render e uma falha aleatória na geração da demonstração. Uma terceira falha, funções auxiliares executáveis pelo anônimo, apareceu na revisão e agora tem teste.

## Rodando localmente

Pré-requisitos: Java 21, Maven 3.9+, Node 20+ e um projeto Supabase.

```bash
# API
cd api
export DATABASE_URL=jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres
export DATABASE_USER=postgres.<project-ref> DATABASE_PASSWORD=<senha>
export SUPABASE_URL=https://<project-ref>.supabase.co SUPABASE_ANON_KEY=<anon> SUPABASE_SERVICE_ROLE_KEY=<service-role>
export DEMO_MODE=true DEMO_PASSWORD=<uma-senha-forte>
mvn spring-boot:run

# Web (outro terminal); o Vite repassa /api para localhost:8080
cd web
cp .env.example .env.local   # preencha a URL e a anon key
npm install && npm run dev
```

## Publicação (tudo no plano gratuito)

1. **Supabase.**
   - Crie o projeto na região **East US (N. Virginia)**, a mesma do Render.
   - Em *Authentication → Sign In / Providers*, desligue **Allow new users to sign up**: só o servidor cria usuários.
   - Anote:
     - em *Project Settings → API*: a URL, a `anon` key e a `service_role` key;
     - em *Connect → Session pooler*: o host, o usuário `postgres.<ref>` e a senha. A conexão direta é só IPv6, e o Render não tem IPv6.
2. **GitHub.** Crie um repositório e envie este projeto (`git init`, `git add .`, `git commit`, `git push`).
3. **Render.**
   - *New → Blueprint* e escolha o repositório. O `render.yaml` já configura Docker, health check e região.
   - Preencha as variáveis pedidas:
     - `DATABASE_URL` = `jdbc:postgresql://<host-do-pooler>:5432/postgres`;
     - `CORS_ALLOWED_ORIGINS` = URL da Vercel.
   - Na primeira subida, o Flyway cria o esquema e o semeador gera os dados de demonstração.
4. **Vercel.**
   - *Add New → Project*, escolha o repositório e defina **Root Directory = `web`**.
   - Variáveis: `VITE_SUPABASE_URL` e `VITE_SUPABASE_ANON_KEY`.
   - Se o serviço no Render tiver outro nome, ajuste o rewrite em `web/vercel.json`.
5. **Servidor acordado.**
   - Crie um monitor HTTP no [UptimeRobot](https://uptimerobot.com) para `https://<api>.onrender.com/actuator/health`, a cada 5 min.
   - Como reserva, o workflow `manter-acordado.yml` faz o mesmo em dias úteis; basta definir a variável de repositório `API_URL`.

Cada `git push` na `main` roda o CI (testes da API e da web) e publica sozinho na Vercel e no Render.

Antes de apresentar, entre como Fernando e use *Restaurar dados de demonstração* no Painel. Os dados também voltam ao estado inicial todas as noites, às 4 h.

**Para usar de verdade:**
1. Ainda com a demonstração ligada, entre como Fernando e cadastre na tela Equipe o gestor real.
2. No Render, mude `DEMO_MODE` para `false`. As personas somem da tela de entrada, e os dados param de ser restaurados.
3. Entre como o gestor real, cadastre a equipe e desative as pessoas da demonstração. Com o modo desligado, elas deixam de ser protegidas.

## Próxima versão (poucas, de propósito)

- **Anexos (fotos, releases).** Hoje o material vai como link. O próximo passo seria o Supabase Storage com URLs assinadas e as mesmas regras de RLS. Ficou de fora para não abrir uma superfície de upload sem antivírus e sem cota.
- **Entrada por e-mail.** Um endereço como pautas@…, que transforma o e-mail recebido em rascunho usando o mesmo extrator do "colar mensagem". Depende de um provedor de e-mail com webhook (custo e configuração fora do plano gratuito).
- **Feriados municipais configuráveis pela Secom.** Hoje são regra em código (nacionais e 14/09). Uma tela simples cobriria pontos facultativos decretados, sem deploy.
