package com.finlogix.common.security;

import com.finlogix.common.exceptions.UnauthorizedException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves {@link ActorContext} controller method parameters from the request
 * attribute populated by {@link JwtAuthInterceptor}.
 */
public class ActorContextArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return ActorContext.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Object attribute = webRequest.getAttribute(ActorContext.REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (attribute instanceof ActorContext actorContext) {
            return actorContext;
        }
        throw new UnauthorizedException("Authenticated ActorContext is unavailable for this request.");
    }
}
