package co.edu.uts.timonweb.config;

import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Autenticación con formulario y sesión HTTP. Cada ruta queda restringida por rol
 * aquí, no solo ocultando opciones del menú.
 */
@Configuration
@EnableWebSecurity
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain filtroSeguridad(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/login", "/registro", "/recuperar", "/restablecer",
                        "/css/**", "/img/**", "/webjars/**", "/error").permitAll()
                .requestMatchers("/admin/**").hasRole(Rol.ADMIN)
                .requestMatchers("/reportes/inventario/**").hasAnyRole(Rol.BODEGUERO, Rol.ADMIN)
                .requestMatchers("/reportes", "/reportes/**").hasRole(Rol.ADMIN)
                .requestMatchers("/caja/**").hasAnyRole(Rol.CAJERO, Rol.ADMIN)
                .requestMatchers("/bodega/**").hasAnyRole(Rol.BODEGUERO, Rol.ADMIN)
                .requestMatchers("/compras/**").hasAnyRole(Rol.COMPRAS, Rol.ADMIN)
                .requestMatchers("/cliente/**").hasRole(Rol.CLIENTE)
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("correo")
                .passwordParameter("clave")
                .defaultSuccessUrl("/", true)
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/salir")
                .logoutSuccessUrl("/login?salida")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID"))
            .exceptionHandling(ex -> ex.accessDeniedPage("/acceso-denegado"));
        return http.build();
    }

    /** Carga el usuario desde PostgreSQL por su correo, con el rol como autoridad. */
    @Bean
    public UserDetailsService cargaUsuarios(UsuarioRepository usuarios) {
        return correo -> {
            Usuario u = usuarios.findByCorreoIgnoreCase(correo)
                    .orElseThrow(() -> new UsernameNotFoundException("Correo no registrado"));
            return User.withUsername(u.getCorreo())
                    .password(u.getPasswordHash())
                    .roles(u.getRol().getNombreRol())
                    .disabled(!u.isActivo())
                    .build();
        };
    }

    @Bean
    public PasswordEncoder codificadorClaves() {
        return new BCryptPasswordEncoder();
    }
}
