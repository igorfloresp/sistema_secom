package br.gov.lagoaserena.pautas.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detecta modelos preenchidos pela metade ("[telefone]", "XX/XX", "____")
 * e telefones inválidos. A mesma regra roda no navegador para dar retorno
 * imediato; aqui ela é a palavra final.
 */
public final class ValidadorConteudo {

    private static final List<Pattern> MARCADORES = List.of(
            Pattern.compile("\\[[^\\]\\n]{1,40}]"),
            Pattern.compile("\\{\\{?[^}\\n]{1,40}}}?"),
            Pattern.compile("<\\s*(?:inserir|preencher|nome|telefone|data|local)[^>\\n]{0,30}>", Pattern.CASE_INSENSITIVE),
            // "XX/XX", "(XX) XXXX-XXXX", "XX:XX" — mas não o numeral romano de "XX Festival".
            Pattern.compile("(?<![A-Za-z])[Xx]{2,}(?:[/:.,)\\-\\s]+[Xx0-9]{2,})+"),
            Pattern.compile("(?<![A-Za-z])x{3,}(?![A-Za-z])"),
            Pattern.compile("_{3,}"),
            Pattern.compile("\\b(?:inserir aqui|preencher aqui|a preencher|lorem ipsum)\\b", Pattern.CASE_INSENSITIVE));

    private ValidadorConteudo() {
    }

    /** Trechos que parecem campos de modelo não preenchidos. */
    public static List<String> marcadoresPendentes(String texto) {
        List<String> encontrados = new ArrayList<>();
        if (texto == null || texto.isBlank()) {
            return encontrados;
        }
        for (Pattern p : MARCADORES) {
            Matcher m = p.matcher(texto);
            while (m.find()) {
                encontrados.add(m.group());
            }
        }
        return encontrados.stream().distinct().toList();
    }

    /** Telefone brasileiro com DDD: 10 ou 11 dígitos (com ou sem +55), sem sequências repetidas. */
    public static boolean telefoneValido(String telefone) {
        if (telefone == null) {
            return false;
        }
        String digitos = telefone.replaceAll("\\D", "");
        if (digitos.startsWith("55") && (digitos.length() == 12 || digitos.length() == 13)) {
            digitos = digitos.substring(2);
        }
        if (digitos.length() != 10 && digitos.length() != 11) {
            return false;
        }
        if (digitos.chars().distinct().count() == 1) {
            return false;
        }
        int ddd = Integer.parseInt(digitos.substring(0, 2));
        return ddd >= 11 && ddd <= 99 && digitos.charAt(0) != '0';
    }

    /** Normaliza para "(11) 98765-4321". */
    public static String formatarTelefone(String telefone) {
        String d = telefone.replaceAll("\\D", "");
        if (d.startsWith("55") && (d.length() == 12 || d.length() == 13)) {
            d = d.substring(2);
        }
        if (d.length() == 11) {
            return "(%s) %s-%s".formatted(d.substring(0, 2), d.substring(2, 7), d.substring(7));
        }
        return "(%s) %s-%s".formatted(d.substring(0, 2), d.substring(2, 6), d.substring(6));
    }
}
