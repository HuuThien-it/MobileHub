package vn.edu.qnu.mobilehub.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.session.SessionRegistry;

import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class FoundationSecurity {


    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            UserDetailsService users,
            SessionRegistry registry) throws Exception {

        return http.userDetailsService(users)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/css/**", "/error", "/login").permitAll()
                .requestMatchers("/manage/**").hasRole("MANAGER")
                .requestMatchers("/cart/**").hasRole("STAFF")
                .requestMatchers("/products/**", "/inventory/**", "/orders/**")
                    .hasAnyRole("MANAGER", "STAFF")
                .anyRequest().denyAll())
            .sessionManagement(session -> session
                .maximumSessions(-1)
                .sessionRegistry(registry)
                .expiredUrl("/login?expired"))
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/products", true))
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }
}