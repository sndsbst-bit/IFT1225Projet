package ca.umontreal.boussole.web;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import ca.umontreal.boussole.commun.Appelant;

/** Tout contrôleur qui déclare un paramètre Appelant exige une requête identifiée. */
@Configuration
public class ConfigurationWeb implements WebMvcConfigurer {

    private final Comptes comptes;

    public ConfigurationWeb(Comptes comptes) {
        this.comptes = comptes;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolveurs) {
        resolveurs.add(new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parametre) {
                return parametre.getParameterType().equals(Appelant.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parametre, ModelAndViewContainer conteneur,
                                          NativeWebRequest requete, WebDataBinderFactory fabrique) {
                return comptes.identifier(requete.getHeader(Comptes.ENTETE));
            }
        });
    }
}
