package de.swipesight.research.backend.web

import de.swipesight.research.backend.research.infrastructure.api.CurrentParticipantArgumentResolver
import de.swipesight.research.backend.security.AdminSecretInterceptor
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

// App-wide web setup: CORS for the study frontend (credentials on, concrete
// origin - no wildcard because the session cookie is sent), and the
// @CurrentParticipant resolver and the admin secret check on /admin/**.
@Configuration
class WebConfig(
    @param:Value("\${web.cors.allowed-origin}") private val allowedOrigin: String,
    private val adminSecretInterceptor: AdminSecretInterceptor
) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")
            .allowedOrigins(allowedOrigin)
            .allowedMethods("GET", "POST", "OPTIONS")
            .allowCredentials(true)
        registry.addMapping("/admin/**")
            .allowedOrigins(allowedOrigin)
            .allowedMethods("GET", "POST", "OPTIONS")
            .allowedHeaders(AdminSecretInterceptor.HEADER, "Content-Type")
            .allowCredentials(true)
        registry.addMapping("/invite/**")
            .allowedOrigins(allowedOrigin)
            .allowedMethods("POST", "OPTIONS")
            .allowCredentials(true)
    }

    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(adminSecretInterceptor).addPathPatterns("/admin/**")
    }

    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
        resolvers.add(CurrentParticipantArgumentResolver())
    }
}
