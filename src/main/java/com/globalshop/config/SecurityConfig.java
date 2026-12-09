package com.globalshop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;

import com.globalshop.user.LoginAttempts;
import com.globalshop.user.UserRepository;

@Configuration
public class SecurityConfig {

    /**
     * No inline scripts, inline event handlers or style attributes anywhere: behaviour lives in /js/app.js.
     * Product images may come from any https CDN. Checkout forms redirect to Stripe, which form-action covers.
     */
    static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self' https: data:",
            "font-src 'self'",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self' https://checkout.stripe.com",
            "frame-ancestors 'none'");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository users, LoginAttempts loginAttempts)
            throws Exception {
        http
                .addFilterAfter(new AccountRevalidationFilter(users), SecurityContextHolderFilter.class)
                .addFilterBefore(new LoginThrottleFilter(loginAttempts), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/account/**").authenticated()
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginPage("/login")
                        .successHandler(loginSuccess(loginAttempts))
                        .failureHandler(loginFailure(loginAttempts))
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/"))
                // Payment providers call webhooks without a CSRF token; they are authenticated by signature instead.
                .csrf(csrf -> csrf.ignoringRequestMatchers("/payment/webhook/**"))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(ref -> ref.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));
        return http.build();
    }

    /** Same behaviour as defaultSuccessUrl("/", false), plus clearing the account's failure counter. */
    private static AuthenticationSuccessHandler loginSuccess(LoginAttempts attempts) {
        var delegate = new SavedRequestAwareAuthenticationSuccessHandler();
        delegate.setDefaultTargetUrl("/");
        return (request, response, authentication) -> {
            attempts.recordSuccess(authentication.getName());
            SessionLifetime.keep(request);
            delegate.onAuthenticationSuccess(request, response, authentication);
        };
    }

    /** Same behaviour as failureUrl("/login?error"), plus counting wrong passwords (unknown emails included). */
    private static AuthenticationFailureHandler loginFailure(LoginAttempts attempts) {
        var delegate = new SimpleUrlAuthenticationFailureHandler("/login?error");
        return (request, response, exception) -> {
            if (exception instanceof BadCredentialsException) {
                attempts.recordFailure(request.getParameter("username"), request.getRemoteAddr());
            }
            delegate.onAuthenticationFailure(request, response, exception);
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
