package elec5619_lab07_group02.bookStore.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.tool.AiTool;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final SessionInterceptor sessionInterceptor;

	public WebConfig(SessionInterceptor sessionInterceptor) {
		this.sessionInterceptor = sessionInterceptor;
	}

	@Bean
	public ObjectMapper objectMapper() {
		return AiTool.createDefaultObjectMapper();
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		// Every API call renews the session, which is what makes its expiry
		// measure idle time rather than time since sign-in. Logout is the one
		// exception: renewing a session on the way to ending it is pointless,
		// and its Set-Cookie would fight the one clearing the cookie.
		registry.addInterceptor(sessionInterceptor)
				.addPathPatterns("/api/**")
				.excludePathPatterns("/api/auth/logout", "/api/webhooks/stripe/**");
	}
}
