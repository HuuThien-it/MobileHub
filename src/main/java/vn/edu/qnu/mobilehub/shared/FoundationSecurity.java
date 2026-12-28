package vn.edu.qnu.mobilehub.shared;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
class FoundationSecurity {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserDetailsService users) throws Exception {
        return http.userDetailsService(users)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/css/**", "/error", "/login").permitAll()
                .requestMatchers("/manage/**").hasRole("MANAGER")
                .requestMatchers("/cart/**").hasRole("STAFF")
                .requestMatchers("/products/**","/inventory/**","/orders/**").hasAnyRole("MANAGER","STAFF")
                .anyRequest().denyAll())
            .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/products",true))
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }
}
