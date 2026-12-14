package ca.cairn.carhms.infrastructure

import org.springframework.context.annotation.*
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.userdetails.*
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.csrf.*

@Configuration
class Security {
    @Bean fun users(accounts: JdbcAccounts,records: JdbcRecords)=UserDetailsService { username->
        val account=accounts.byEmail(username.trim().lowercase()) ?: throw UsernameNotFoundException("Invalid credentials")
        val role=records.get("role",account.memberId.toString(),AccountRole::class.java)
        User.withUsername(account.email).password(account.passwordHash).roles(if(role?.admin==true)"ADMIN" else "HIKER").build()
    }
    @Bean fun filter(http: HttpSecurity): SecurityFilterChain {
        http.authorizeHttpRequests { it.requestMatchers("/api/session/csrf","/api/hikes","/api/members/register","/actuator/health").permitAll().anyRequest().authenticated() }
        http.csrf { it.csrfTokenRepository(HttpSessionCsrfTokenRepository()).csrfTokenRequestHandler(CsrfTokenRequestAttributeHandler()) }
        http.formLogin { it.loginProcessingUrl("/api/auth/login").successHandler {_,response,_->response.contentType="application/json";response.writer.write("{\"ok\":true}") }
            .failureHandler {_,response,_->response.status=401;response.contentType="application/json";response.writer.write("{\"code\":\"INVALID_CREDENTIALS\"}") }.permitAll() }
        http.logout { it.logoutUrl("/api/auth/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID").logoutSuccessHandler {_,response,_->response.contentType="application/json";response.writer.write("{\"ok\":true}") } }
        http.exceptionHandling { it.authenticationEntryPoint {_,response,_->response.status=401;response.contentType="application/json";response.writer.write("{\"code\":\"UNAUTHENTICATED\"}") }
            .accessDeniedHandler {_,response,_->response.status=403;response.contentType="application/json";response.writer.write("{\"code\":\"FORBIDDEN\"}") } }
        http.headers { it.frameOptions { options->options.deny() } }
        return http.build()
    }
}
