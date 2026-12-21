package br.gov.lagoaserena.pautas.secretaria;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SecretariaRepository {

    private final JdbcClient jdbc;

    public SecretariaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Cacheable("secretarias")
    public Map<Integer, Secretaria> todas() {
        return jdbc.sql("SELECT id, nome, sigla, cor FROM secretarias ORDER BY nome")
                .query((rs, n) -> new Secretaria(rs.getInt("id"), rs.getString("nome"), rs.getString("sigla"), rs.getString("cor")))
                .list().stream()
                .collect(Collectors.toMap(Secretaria::id, Function.identity(), (a, b) -> a, java.util.LinkedHashMap::new));
    }

    public List<Secretaria> listar() {
        return List.copyOf(todas().values());
    }

    public Secretaria buscar(int id) {
        return todas().get(id);
    }
}
