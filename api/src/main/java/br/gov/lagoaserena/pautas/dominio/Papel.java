package br.gov.lagoaserena.pautas.dominio;

public enum Papel {
    /** Assessoria de uma secretaria: sugere pautas e acompanha as próprias. */
    SECRETARIA,
    /** Editor da Secom: faz a triagem, pergunta, aprova, atribui e arquiva. */
    EDITOR,
    /** Jornalista da Secom: produz as matérias atribuídas a ele. */
    JORNALISTA,
    /** Secretário de Comunicação: tudo que o editor faz, mais o painel de gestão. */
    GESTOR;

    public boolean ehSecom() {
        return this != SECRETARIA;
    }

    public boolean decide() {
        return this == EDITOR || this == GESTOR;
    }
}
