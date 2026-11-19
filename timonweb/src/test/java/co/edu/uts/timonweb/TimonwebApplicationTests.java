package co.edu.uts.timonweb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Arranca la aplicación completa contra el PostgreSQL real (Supabase). Se conecta a la base,
 * así que no corre con un {@code mvnw test} normal; para incluirla:
 * {@code mvnw test -Dintegracion=true}.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "integracion", matches = "true")
class TimonwebApplicationTests {

	@Test
	void contextLoads() {
	}

}
