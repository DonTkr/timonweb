package co.edu.uts.timonweb.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SDD-30: ninguna consulta arma SQL con texto del usuario. Se revisan por reflexión todas las
 * consultas @Query de los repositorios y, por texto, todo el código fuente de la aplicación.
 */
class ConsultasParametrizadasTest {

    private static final Pattern PARAMETRO = Pattern.compile(":(\\w+)");

    private static List<Class<?>> repositorios() throws Exception {
        // Carpeta de clases de la aplicación (no la de pruebas, que también tiene este paquete)
        URL raiz = ProductoRepository.class.getProtectionDomain().getCodeSource().getLocation();
        File carpeta = Path.of(raiz.toURI()).resolve("co/edu/uts/timonweb/repository").toFile();
        List<Class<?>> res = new ArrayList<>();
        for (File f : carpeta.listFiles((d, n) -> n.endsWith(".class") && !n.contains("$"))) {
            Class<?> c = Class.forName("co.edu.uts.timonweb.repository." + f.getName().replace(".class", ""));
            if (c.isInterface() && Repository.class.isAssignableFrom(c)) res.add(c);
        }
        return res;
    }

    @Test
    @DisplayName("SDD-30: toda @Query es JPQL con parámetros nombrados y cada :parámetro tiene su @Param")
    void consultasConParametrosNombrados() throws Exception {
        List<Class<?>> repos = repositorios();
        assertThat(repos).hasSizeGreaterThanOrEqualTo(10);

        int revisadas = 0;
        for (Class<?> repo : repos) {
            for (Method m : repo.getDeclaredMethods()) {
                Query q = m.getAnnotation(Query.class);
                if (q == null) continue;
                revisadas++;
                String donde = repo.getSimpleName() + "." + m.getName();
                assertThat(q.nativeQuery()).as("%s no debe ser SQL nativo", donde).isFalse();
                assertThat(q.value()).as("%s no debe usar parámetros posicionales (?1)", donde).doesNotContainPattern("\\?\\d*");

                Set<String> usados = new HashSet<>();
                Matcher mt = PARAMETRO.matcher(q.value());
                while (mt.find()) usados.add(mt.group(1));
                Set<String> declarados = new HashSet<>();
                for (Parameter p : m.getParameters()) {
                    Param ann = p.getAnnotation(Param.class);
                    if (ann != null) declarados.add(ann.value());
                }
                assertThat(declarados).as("parámetros de %s", donde).containsAll(usados);
            }
        }
        assertThat(revisadas).as("consultas @Query revisadas").isGreaterThanOrEqualTo(15);
    }

    @Test
    @DisplayName("SDD-30: el código no usa JDBC directo, SQL nativo ni consultas armadas con texto")
    void sinSqlArmadoAMano() throws Exception {
        Path fuentes = Path.of("src/main/java");
        assertThat(fuentes).isDirectory();
        List<String> hallazgos = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(fuentes)) {
            for (Path f : archivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                String codigo = Files.readString(f);
                for (String prohibido : List.of("java.sql.", "JdbcTemplate", "nativeQuery = true", "createNativeQuery",
                        "createQuery(\"", "Statement")) {
                    if (codigo.contains(prohibido)) hallazgos.add(f.getFileName() + " usa " + prohibido);
                }
            }
        }
        assertThat(hallazgos).isEmpty();
    }
}
