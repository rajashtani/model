package com.bank.issuerservices.authz.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Local-profile servlet filter resolving the active persona from {@code X-Mock-User}.
 */
public class LocalMockUserFilter extends OncePerRequestFilter {

    public static final String MOCK_USER_HEADER = "X-Mock-User";

    private final String defaultMockUser;

    public LocalMockUserFilter(String defaultMockUser) {
        this.defaultMockUser = defaultMockUser;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String headerUser = request.getHeader(MOCK_USER_HEADER);
            String userId = StringUtils.hasText(headerUser) ? headerUser.trim() : defaultMockUser;
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userId,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER"))
            );
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        filterChain.doFilter(request, response);
    }
}
