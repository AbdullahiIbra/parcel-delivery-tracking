package via.sep3.parceltracking.security;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.service.AuthService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class SessionAuthFilter extends OncePerRequestFilter {

    public static final String CURRENT_USER_ATTR = "parceltracking.currentUser";
    public static final String SESSION_TOKEN_ATTR = "parceltracking.sessionToken";
    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final JsonMapper jsonMapper = new JsonMapper();

    public SessionAuthFilter(AuthService authService) {
        this.authService = authService;
    }

    public static void requireRole(CurrentUser user, Role... allowedRoles) {
        if (user == null) {
            throw new UnauthorizedException("Authentication required");
        }
        boolean allowed = Arrays.asList(allowedRoles).contains(user.role());
        if (!allowed) {
            throw new ForbiddenException("Insufficient permissions for this action");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        if (!path.startsWith("/api/")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && "/api/accounts".equals(path)) {
            return true;
        }
        return "POST".equalsIgnoreCase(method) && "/api/auth/login".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            writeProblem(response, HttpStatus.UNAUTHORIZED, "Authentication required", request.getRequestURI());
            return;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            writeProblem(response, HttpStatus.UNAUTHORIZED, "Authentication required", request.getRequestURI());
            return;
        }

        try {
            CurrentUser currentUser = authService.validateSession(token);
            request.setAttribute(CURRENT_USER_ATTR, currentUser);
            request.setAttribute(SESSION_TOKEN_ATTR, token);
            filterChain.doFilter(request, response);
        } catch (UnauthorizedException ex) {
            writeProblem(response, HttpStatus.UNAUTHORIZED, "Invalid or expired session", request.getRequestURI());
        } catch (StatusRuntimeException ex) {
            Status.Code code = ex.getStatus().getCode();
            if (code == Status.Code.UNAUTHENTICATED || code == Status.Code.INVALID_ARGUMENT) {
                writeProblem(response, HttpStatus.UNAUTHORIZED, "Invalid or expired session", request.getRequestURI());
            } else {
                // Fail closed when data server is unavailable (D2)
                writeProblem(
                    response,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Authentication service unavailable",
                    request.getRequestURI());
            }
        }
    }

    private void writeProblem(
            HttpServletResponse response,
            HttpStatus status,
            String detail,
            String instance) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", instance);

        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}