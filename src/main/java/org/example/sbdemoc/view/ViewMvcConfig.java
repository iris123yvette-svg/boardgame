package org.example.sbdemoc.view;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.util.Locale;

/**
 * 视图层 MVC 配置（分工三）。
 *
 * <p>做三件事：注册页面拦截器、注册国际化切换拦截器、指定 Locale 存在 Cookie 里。
 * 这些配置都只影响页面渲染，不参与接口层（/api/**）的处理链。</p>
 */
@Configuration
public class ViewMvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 页面拦截器：CSRF + 页面登录态；接口路径一律不放进来
        registry.addInterceptor(new ViewInterceptor())
                .addPathPatterns(
                        "/login",
                        "/portal/register",
                        "/portal/mine", "/portal/book", "/portal/pay", "/portal/cancel",
                        "/index", "/frontdesk",
                        "/room/**", "/booking/**", "/member/**", "/payment/**", "/reports/**"
                );

        // 语言切换：?lang=zh_CN / ?lang=en_US
        registry.addInterceptor(localeChangeInterceptor());
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        return interceptor;
    }

    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver();
        resolver.setDefaultLocale(Locale.SIMPLIFIED_CHINESE);
        resolver.setCookieMaxAge(30 * 24 * 60 * 60);
        return resolver;
    }
}