package via.sep3.parceltracking.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import via.sep3.parceltracking.security.RoleGuardInterceptor;

@Configuration
public class WebSecurityConfig implements WebMvcConfigurer {

    private final RoleGuardInterceptor roleGuardInterceptor;

    public WebSecurityConfig(RoleGuardInterceptor roleGuardInterceptor) {
        this.roleGuardInterceptor = roleGuardInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(roleGuardInterceptor).addPathPatterns("/api/**");
    }
}