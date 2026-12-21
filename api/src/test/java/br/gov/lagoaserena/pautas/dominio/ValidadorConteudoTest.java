package br.gov.lagoaserena.pautas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ValidadorConteudoTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "Contato: [telefone]",
            "Fale com {{nome}}",
            "Ligue (XX) XXXX-XXXX",
            "Data: XX/XX",
            "Local: ________",
            "Porta-voz: <inserir nome>",
            "xxx"})
    void detectaModeloPreenchidoPelaMetade(String texto) {
        assertThat(ValidadorConteudo.marcadoresPendentes(texto)).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "XX Festival de Inverno de Lagoa Serena",
            "Rua XV de Novembro, 120",
            "Vacinação das 8h às 17h, levar RG e CPF",
            "Investimento de R$ 3,2 milhões"})
    void naoAcusaTextoLegitimo(String texto) {
        assertThat(ValidadorConteudo.marcadoresPendentes(texto)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"(15) 99876-5432", "15 3232-1010", "+55 15 99876-5432", "15998765432"})
    void aceitaTelefonesValidos(String tel) {
        assertThat(ValidadorConteudo.telefoneValido(tel)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"[telefone]", "(00) 0000-0000", "1234", "(11) 11111-1111", "(05) 99876-5432"})
    void recusaTelefonesInvalidos(String tel) {
        assertThat(ValidadorConteudo.telefoneValido(tel)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void formataTelefone() {
        assertThat(ValidadorConteudo.formatarTelefone("15998765432")).isEqualTo("(15) 99876-5432");
        assertThat(ValidadorConteudo.formatarTelefone("+55 15 3232-1010")).isEqualTo("(15) 3232-1010");
    }
}
