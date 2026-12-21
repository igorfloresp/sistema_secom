package br.gov.lagoaserena.pautas.demo;

import java.util.List;

import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;

/** Pessoas e pautas fictícias de Lagoa Serena para o modo demonstração. */
final class CatalogoDemo {

    private CatalogoDemo() {
    }

    /** Usuário de demonstração. {@code persona} != null aparece como botão "Entrar como" no login. */
    record Usuario(String chave, String nome, Papel papel, Integer secretariaId, String cargo, String persona,
                   String descricaoPersona) {
    }

    static final List<Usuario> USUARIOS = List.of(
            new Usuario("marina.saude", "Marina Lopes", Papel.SECRETARIA, 1, "Assessora de Comunicação da Saúde",
                    "Assessora da Saúde", "Sugere pautas pelo celular e acompanha cada uma até o link publicado."),
            new Usuario("carlos.obras", "Carlos Menezes", Papel.SECRETARIA, 3, "Assessor de Comunicação de Obras",
                    "Assessor de Obras", "Vê só as pautas de Obras, inclusive as sigilosas até o anúncio."),
            new Usuario("ricardo.secom", "Ricardo Alves", Papel.EDITOR, null, "Editor",
                    "Editor da Secom", "Faz a triagem no quadro, pergunta, aprova e atribui aos jornalistas."),
            new Usuario("helena.secom", "Helena Duarte", Papel.EDITOR, null, "Editora", null, null),
            new Usuario("paula.secom", "Paula Ribeiro", Papel.JORNALISTA, null, "Jornalista",
                    "Jornalista", "Recebe a ficha completa da pauta e marca a matéria como publicada."),
            new Usuario("fernando.secom", "Fernando Castro", Papel.GESTOR, null, "Secretário de Comunicação",
                    "Secretário de Comunicação", "Acompanha prazos e gera o relatório mensal para o prefeito."),
            new Usuario("bruno.secom", "Bruno Tavares", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("camila.secom", "Camila Nunes", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("diego.secom", "Diego Fonseca", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("julia.secom", "Júlia Prado", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("lucas.secom", "Lucas Martins", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("renata.secom", "Renata Sá", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("thiago.secom", "Thiago Reis", Papel.JORNALISTA, null, "Jornalista", null, null),
            new Usuario("ana.educacao", "Ana Beatriz Rocha", Papel.SECRETARIA, 2, "Assessora de Comunicação", null, null),
            new Usuario("joao.ambiente", "João Pedro Lima", Papel.SECRETARIA, 4, "Assessor de Comunicação", null, null),
            new Usuario("sonia.social", "Sônia Carvalho", Papel.SECRETARIA, 5, "Assessora de Comunicação", null, null),
            new Usuario("rafael.cultura", "Rafael Queiroz", Papel.SECRETARIA, 6, "Assessor de Comunicação", null, null),
            new Usuario("patricia.esporte", "Patrícia Gomes", Papel.SECRETARIA, 7, "Assessora de Comunicação", null, null),
            new Usuario("marcos.fazenda", "Marcos Vieira", Papel.SECRETARIA, 8, "Assessor de Comunicação", null, null),
            new Usuario("luciana.adm", "Luciana Freitas", Papel.SECRETARIA, 9, "Assessora de Comunicação", null, null),
            new Usuario("eduardo.economia", "Eduardo Ramos", Papel.SECRETARIA, 10, "Assessor de Comunicação", null, null),
            new Usuario("vanessa.mobilidade", "Vanessa Moura", Papel.SECRETARIA, 11, "Assessora de Comunicação", null, null),
            new Usuario("gabriel.secom", "Gabriel Antunes", Papel.SECRETARIA, 12, "Analista de Comunicação Institucional", null, null));

    /** Quem fala por cada secretaria (índice = id da secretaria). */
    record PortaVoz(String nome, String cargo) {
    }

    static final List<PortaVoz> PORTA_VOZES = List.of(
            new PortaVoz("", ""),
            new PortaVoz("Dra. Lúcia Ferraz", "Secretária de Saúde"),
            new PortaVoz("Prof. Antônio Bezerra", "Secretário de Educação"),
            new PortaVoz("Eng. Roberto Salles", "Secretário de Obras e Infraestrutura"),
            new PortaVoz("Clara Mendonça", "Secretária de Meio Ambiente"),
            new PortaVoz("Irene Batista", "Secretária de Assistência Social"),
            new PortaVoz("Davi Andrade", "Secretário de Cultura e Turismo"),
            new PortaVoz("Paulo Henrique Soares", "Secretário de Esporte e Lazer"),
            new PortaVoz("Márcia Teles", "Secretária da Fazenda"),
            new PortaVoz("Sérgio Nogueira", "Secretário de Administração"),
            new PortaVoz("Beatriz Campos", "Secretária de Desenvolvimento Econômico"),
            new PortaVoz("Otávio Lacerda", "Secretário de Mobilidade Urbana"),
            new PortaVoz("Fernando Castro", "Secretário de Comunicação"));

    static final List<String> BAIRROS = List.of(
            "Jardim das Garças", "Vila Esperança", "Parque da Lagoa", "Morada do Sol", "Recanto Verde",
            "Santa Luzia", "Alto da Serra", "Porto Novo", "Bela Vista", "Vila Nova", "Jardim Primavera", "Centro");

    /** Modelo de pauta. "%B" é trocado por um bairro. */
    record Modelo(int secretariaId, TipoPauta tipo, String titulo, String descricao, String local, String publico) {
    }

    static final List<Modelo> MODELOS = List.of(
            // Saúde
            new Modelo(1, TipoPauta.EVENTO, "Inauguração da UBS %B",
                    "A nova Unidade Básica de Saúde do %B vai atender cerca de 12 mil moradores, com clínico geral, pediatria, saúde bucal e farmácia. O investimento foi de R$ 3,2 milhões, com recursos próprios e do Ministério da Saúde.",
                    "UBS %B — Rua das Acácias, 410", "Moradores do %B e região"),
            new Modelo(1, TipoPauta.CAMPANHA, "Vacinação contra a gripe começa na segunda-feira",
                    "Idosos, gestantes, crianças de 6 meses a 5 anos e profissionais de saúde podem se vacinar nas 18 UBSs da cidade, das 8h às 17h. É preciso levar documento com foto e a caderneta de vacinação. A meta é imunizar 90% do público prioritário.",
                    "Todas as 18 UBSs da cidade", "Grupos prioritários"),
            new Modelo(1, TipoPauta.EVENTO, "Mutirão de mamografias no %B",
                    "A carreta da saúde da mulher fica três dias no %B e oferece 300 mamografias para mulheres de 50 a 69 anos, sem pedido médico. O atendimento é por ordem de chegada, com senha distribuída a partir das 7h.",
                    "Praça central do %B", "Mulheres de 50 a 69 anos"),
            new Modelo(1, TipoPauta.SERVICO, "UBS %B passa a abrir aos sábados",
                    "A partir deste mês, a UBS do %B atende também aos sábados, das 8h às 12h, com consultas de clínico geral, vacinação e curativos. A mudança atende a um pedido antigo de quem trabalha durante a semana.",
                    "UBS %B", "Moradores do %B"),
            new Modelo(1, TipoPauta.COMUNICADO, "Casos de dengue caem 40% no trimestre",
                    "O boletim epidemiológico mostra queda de 40% nos casos confirmados de dengue em relação ao mesmo período do ano passado. A secretaria atribui o resultado aos mutirões de limpeza e às visitas dos agentes de endemias.",
                    "Toda a cidade", "População em geral"),
            // Educação
            new Modelo(2, TipoPauta.EVENTO, "Entrega de kits escolares na EMEF %B",
                    "Os 680 alunos da EMEF %B recebem kits com mochila, cadernos, estojo e uniforme. A entrega marca o início da distribuição para toda a rede municipal, que atende 21 mil estudantes.",
                    "EMEF %B — Rua Sete de Setembro, 120", "Alunos e famílias da rede municipal"),
            new Modelo(2, TipoPauta.SERVICO, "Matrículas da rede municipal abrem no dia 5",
                    "As matrículas para creches e ensino fundamental podem ser feitas pelo site da prefeitura ou presencialmente na secretaria. É preciso apresentar certidão de nascimento, comprovante de residência e carteira de vacinação.",
                    "Site da prefeitura e Secretaria de Educação — Rua XV de Novembro, 300", "Famílias com crianças de 0 a 14 anos"),
            new Modelo(2, TipoPauta.EVENTO, "Feira de Ciências reúne 30 escolas no Ginásio Municipal",
                    "Estudantes de 30 escolas municipais apresentam 140 projetos, de robótica a hortas sustentáveis. A feira é aberta ao público e os três melhores trabalhos vão representar a cidade na etapa estadual.",
                    "Ginásio Municipal — Av. da Lagoa, 1500", "Comunidade escolar e público em geral"),
            new Modelo(2, TipoPauta.COMUNICADO, "Rede municipal alcança 98% de frequência escolar",
                    "O índice de frequência escolar chegou a 98% no semestre, o maior da série histórica. O programa de busca ativa visitou 420 famílias de alunos com faltas recorrentes.",
                    "Toda a rede municipal", "População em geral"),
            // Obras
            new Modelo(3, TipoPauta.EVENTO, "Entrega do recapeamento da Avenida da Lagoa",
                    "Foram recapeados 4,8 km da Avenida da Lagoa, com nova sinalização e ciclofaixa. A obra beneficia cerca de 25 mil motoristas por dia e faz parte do programa Rodar Bem.",
                    "Avenida da Lagoa, em frente ao nº 900", "Motoristas e moradores"),
            new Modelo(3, TipoPauta.SERVICO, "Rua das Palmeiras terá interdição parcial para drenagem",
                    "Entre os números 200 e 450, a Rua das Palmeiras terá meia pista interditada por 15 dias para obras de drenagem. O desvio será sinalizado e agentes de trânsito vão orientar os motoristas nos horários de pico.",
                    "Rua das Palmeiras, %B", "Motoristas e moradores do %B"),
            new Modelo(3, TipoPauta.EVENTO, "Início das obras da ponte do %B",
                    "A nova ponte sobre o córrego do %B terá 42 metros e duas faixas, substituindo a passagem de madeira. O prazo de execução é de oito meses e o investimento, de R$ 5,6 milhões.",
                    "Córrego do %B, acesso pela Rua Projetada 3", "Moradores do %B"),
            new Modelo(3, TipoPauta.COMUNICADO, "Programa Bairro Novo chega ao %B",
                    "O %B receberá pavimentação de 18 ruas, iluminação em LED e uma nova praça. As obras começam no próximo mês e devem durar um ano.",
                    "%B", "Moradores do %B"),
            // Meio Ambiente
            new Modelo(4, TipoPauta.SERVICO, "Coleta de lixo do %B muda de horário",
                    "A coleta domiciliar no %B passa a ser feita às segundas, quartas e sextas, no período noturno, a partir das 19h. A mudança reduz o trânsito de caminhões no horário escolar.",
                    "%B", "Moradores do %B"),
            new Modelo(4, TipoPauta.EVENTO, "Plantio de 500 mudas nativas no Parque da Lagoa",
                    "Voluntários, alunos e servidores plantam 500 mudas de espécies nativas na margem do Parque da Lagoa. A ação faz parte da meta de plantar 10 mil árvores até o fim do ano.",
                    "Parque da Lagoa — entrada principal", "Voluntários e famílias"),
            new Modelo(4, TipoPauta.CAMPANHA, "Castração gratuita de cães e gatos",
                    "São 400 vagas para castração gratuita de cães e gatos de famílias inscritas no CadÚnico. O agendamento é feito pelo telefone 156 ou no Centro de Bem-Estar Animal.",
                    "Centro de Bem-Estar Animal — Estrada da Serra, km 2", "Tutores de baixa renda"),
            new Modelo(4, TipoPauta.SERVICO, "Ecoponto do %B passa a receber eletrônicos",
                    "O Ecoponto do %B agora recebe celulares, computadores, pilhas e baterias, além de entulho e móveis. O funcionamento é de segunda a sábado, das 8h às 17h.",
                    "Ecoponto %B", "Moradores do %B"),
            // Assistência Social
            new Modelo(5, TipoPauta.EVENTO, "Mutirão do CadÚnico no CRAS %B",
                    "O CRAS %B faz um mutirão de cadastro e atualização do CadÚnico, com 500 atendimentos previstos. É preciso levar CPF de todos da família e comprovante de residência.",
                    "CRAS %B — Rua Esperança, 77", "Famílias de baixa renda"),
            new Modelo(5, TipoPauta.CAMPANHA, "Campanha do Agasalho começa nesta semana",
                    "Os pontos de coleta estão em escolas, UBSs e na prefeitura. Roupas, cobertores e calçados em bom estado são distribuídos às famílias acompanhadas pelos CRAS.",
                    "Escolas, UBSs e Paço Municipal", "População em geral"),
            new Modelo(5, TipoPauta.EVENTO, "Formatura de 120 alunos de qualificação profissional",
                    "Os alunos concluíram cursos de cuidador de idosos, eletricista e confeitaria oferecidos gratuitamente pelo programa Nova Chance. Metade já recebeu proposta de emprego.",
                    "Teatro Municipal", "Formandos e familiares"),
            // Cultura
            new Modelo(6, TipoPauta.EVENTO, "Festival de Inverno no Parque da Lagoa",
                    "Três dias de shows, feira gastronômica e oficinas para crianças, com 20 atrações locais e regionais. A entrada é gratuita e a expectativa é de 30 mil pessoas.",
                    "Parque da Lagoa — palco principal", "Famílias e turistas"),
            new Modelo(6, TipoPauta.EVENTO, "Exposição \"Memórias da Lagoa\" abre no Museu Municipal",
                    "A mostra reúne 120 fotografias e objetos que contam a história da cidade desde a fundação. A visitação é gratuita, de terça a domingo.",
                    "Museu Municipal — Praça da Matriz, s/n", "Público em geral e escolas"),
            new Modelo(6, TipoPauta.CAMPANHA, "Edital de fomento cultural recebe inscrições",
                    "O edital destina R$ 800 mil a 40 projetos de música, teatro, dança, artes visuais e cultura popular. As inscrições são on-line e vão até o fim do mês.",
                    "Inscrições on-line no site da prefeitura", "Artistas e produtores culturais"),
            new Modelo(6, TipoPauta.EVENTO, "Cine Praça exibe filmes gratuitos no %B",
                    "O projeto leva uma tela de cinema ao ar livre ao %B, com pipoca gratuita e sessões às 19h. A programação inclui animações e filmes nacionais.",
                    "Praça do %B", "Famílias do %B"),
            // Esporte
            new Modelo(7, TipoPauta.EVENTO, "Corrida Rústica de Lagoa Serena",
                    "A prova tem percursos de 5 km e 10 km ao redor da lagoa e categoria infantil. As inscrições custam 1 kg de alimento, doado ao Fundo Social.",
                    "Largada na Orla da Lagoa", "Corredores e famílias"),
            new Modelo(7, TipoPauta.SERVICO, "Escolinhas esportivas abrem 800 vagas",
                    "São vagas gratuitas em futebol, vôlei, judô, natação e ginástica para crianças e adolescentes de 6 a 17 anos, em 12 núcleos espalhados pela cidade.",
                    "12 núcleos esportivos da cidade", "Crianças e adolescentes"),
            new Modelo(7, TipoPauta.EVENTO, "Reinauguração do campo de futebol do %B",
                    "O campo recebeu grama sintética, iluminação em LED, vestiários e alambrado novos. A partida inaugural reúne times de várzea do bairro.",
                    "Campo do %B", "Moradores e times de várzea"),
            // Fazenda
            new Modelo(8, TipoPauta.COMUNICADO, "IPTU: desconto de 10% à vista vai até o dia 10",
                    "Contribuintes que pagarem o IPTU em cota única até o dia 10 têm 10% de desconto. O carnê digital pode ser emitido no site da prefeitura.",
                    "Site da prefeitura e Praça de Atendimento do Paço", "Contribuintes"),
            new Modelo(8, TipoPauta.SERVICO, "Programa de renegociação de dívidas com a prefeitura",
                    "O programa permite parcelar débitos de IPTU, ISS e taxas em até 60 vezes, com desconto de até 100% em juros e multas para pagamento à vista.",
                    "Praça de Atendimento do Paço Municipal", "Contribuintes com débitos"),
            // Administração
            new Modelo(9, TipoPauta.COMUNICADO, "Prefeitura abre concurso com 120 vagas",
                    "O concurso tem vagas para professor, enfermeiro, engenheiro e agente administrativo, com salários de R$ 2.400 a R$ 7.800. As inscrições abrem no dia 15.",
                    "Inscrições on-line no site da prefeitura", "Candidatos"),
            new Modelo(9, TipoPauta.SERVICO, "Central do Cidadão passa a emitir RG aos sábados",
                    "A Central do Cidadão amplia o atendimento e passa a emitir carteira de identidade aos sábados, das 8h às 12h, com agendamento pelo site.",
                    "Central do Cidadão — Centro", "População em geral"),
            // Desenvolvimento Econômico
            new Modelo(10, TipoPauta.EVENTO, "Feira do Empreendedor reúne 60 expositores",
                    "A feira tem palestras sobre crédito, vendas pela internet e formalização, além de rodada de negócios com grandes compradores da região.",
                    "Centro de Convenções — Av. Brasil, 2000", "Pequenos empreendedores"),
            new Modelo(10, TipoPauta.EVENTO, "Mutirão de emprego oferece 400 vagas",
                    "Empresas da cidade fazem entrevistas no local para vagas no comércio, indústria e serviços. É preciso levar currículo impresso e carteira de trabalho.",
                    "Centro de Convenções", "Pessoas em busca de emprego"),
            new Modelo(10, TipoPauta.SERVICO, "Sala do Empreendedor abre MEI de graça",
                    "A Sala do Empreendedor faz gratuitamente a abertura de MEI, emissão de guias e orientação sobre crédito. O atendimento é de segunda a sexta, das 8h às 17h.",
                    "Sala do Empreendedor — Paço Municipal", "Empreendedores"),
            // Mobilidade
            new Modelo(11, TipoPauta.SERVICO, "Nova linha de ônibus liga o %B ao Centro",
                    "A linha 214 faz o trajeto %B–Terminal Central a cada 20 minutos nos horários de pico. A tarifa é a mesma das demais linhas, com integração gratuita.",
                    "Trajeto %B–Terminal Central", "Usuários do transporte coletivo"),
            new Modelo(11, TipoPauta.COMUNICADO, "Semáforos inteligentes começam a operar na Avenida Brasil",
                    "Os 14 semáforos da Avenida Brasil passam a ajustar o tempo de verde conforme o fluxo. A expectativa é reduzir em 25% o tempo de travessia no horário de pico.",
                    "Avenida Brasil", "Motoristas"),
            new Modelo(11, TipoPauta.CAMPANHA, "Maio Amarelo leva blitz educativa às escolas",
                    "Agentes de trânsito visitam 25 escolas com atividades sobre travessia segura, uso do cinto e cadeirinha. A campanha também terá ações em semáforos do Centro.",
                    "25 escolas municipais e semáforos do Centro", "Estudantes e motoristas"),
            // Comunicação
            new Modelo(12, TipoPauta.COMUNICADO, "Prefeitura lança novo portal de serviços",
                    "O novo portal reúne 180 serviços on-line, com login único e acompanhamento de solicitações. O site foi testado com moradores e funciona bem no celular.",
                    "Site da prefeitura", "População em geral"));

    static final List<String> PERGUNTAS = List.of(
            "Quem vai falar pela secretaria? Precisamos do nome e do cargo para a matéria.",
            "Vocês têm o número de atendimentos previstos? E fotos da unidade para usarmos na matéria?",
            "O prefeito confirmou presença? Isso muda a cobertura que vamos montar.",
            "Qual o valor investido e de onde vem o recurso (próprio, estadual ou federal)?",
            "O horário informado é de início da cerimônia ou de abertura ao público?",
            "Existe algum morador ou beneficiário que topa dar entrevista?");

    static final List<String> RESPOSTAS = List.of(
            "Quem fala é a própria secretária; deixei o contato direto dela no campo de porta-voz.",
            "Previsão de 350 atendimentos por dia. Mandei as fotos no link de materiais.",
            "Sim, o prefeito confirmou presença às 9h30.",
            "R$ 1,8 milhão, sendo 60% de recurso federal e 40% próprio.",
            "A cerimônia começa às 9h e o atendimento ao público às 10h.",
            "Temos a Dona Cida, moradora há 30 anos, que topou falar. Telefone no campo de contato.");

    static final List<String> ORIENTACOES = List.of(
            "Abrir com o serviço: horários e documentos logo no primeiro parágrafo.",
            "Fazer foto da equipe no local e ouvir um morador.",
            "Release para imprensa regional + versão curta para as redes.",
            "Matéria curta para o site; destacar o investimento.",
            "Cobertura no local com foto e vídeo vertical para as redes.");

    record MotivoDemo(MotivoArquivamento categoria, String texto) {
    }

    static final List<MotivoDemo> MOTIVOS = List.of(
            new MotivoDemo(MotivoArquivamento.FORA_DO_ESCOPO, "Assunto interno da secretaria; sugerimos divulgar no comunicado aos servidores."),
            new MotivoDemo(MotivoArquivamento.DUPLICADA, "Já existe uma pauta sobre o mesmo assunto em produção; as informações foram incorporadas a ela."),
            new MotivoDemo(MotivoArquivamento.INFORMACAO_INSUFICIENTE, "Sem a data confirmada não conseguimos programar a cobertura. Reenviem quando a agenda estiver fechada."),
            new MotivoDemo(MotivoArquivamento.OUTRO, "A ação será anunciada pelo prefeito na coletiva da próxima semana, junto com outras entregas."));
}
