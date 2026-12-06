package az.khazar.giftshop.order.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
public class UserConfig {

    private static final Logger log = LoggerFactory.getLogger(UserConfig.class);

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(PasswordEncoder encoder) {
        String annaHash = encoder.encode("anna123");
        /*
         * Subtask 7.2 - the three parts of a BCrypt hash, e.g.
         *     $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
         *     |__||_||____________________||_____________________________|
         *      1   2           3                         4
         *  1) "$2a"  : the BCrypt algorithm version
         *  2) "$10"  : the cost factor: 2^10 = 1024 rounds - makes brute force slow
         *  3) next 22 characters: the random SALT (a new one for every encode(), so the same
         *     password gives a different hash each time and rainbow tables do not work)
         *  4) last 31 characters: the HASH of (salt + password)
         * Parts 3+4 together are the 53 characters after "$2a$10$". The salt is stored inside the
         * hash, so matches(raw, hash) can recompute and compare without any extra column.
         */
        log.info("BCrypt hash of 'anna123' (logged once for the lab): {}", annaHash);

        return new InMemoryUserDetailsManager(
                User.withUsername("anna").password(annaHash).roles("USER").build(),
                User.withUsername("bob").password(encoder.encode("bob123")).roles("USER").build(),
                User.withUsername("admin").password(encoder.encode("admin123")).roles("ADMIN").build());
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
