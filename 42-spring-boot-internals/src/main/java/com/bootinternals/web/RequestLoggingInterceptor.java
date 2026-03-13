package com.bootinternals.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.util.UUID;

/**
 * RequestLoggingInterceptor — implements HandlerInterceptor to demonstrate
 * the DispatcherServlet processing pipeline.
 *
 * INTERVIEW: DispatcherServlet pipeline for every request:
 *  1. Filter chain   (Servlet spec, outside Spring MVC)
 *  2. DispatcherServlet.doDispatch()
 *  3. HandlerMapping → finds the @RequestMapping method
 *  4. HandlerInterceptor.preHandle()     ← HERE (return false = abort)
 *  5. HandlerAdapter → invokes controller method
 *  6. HandlerInterceptor.postHandle()    ← HERE (after controller, before view)
 *  7. View rendering (or @ResponseBody serialisation)
 *  8. HandlerInterceptor.afterCompletion() ← HERE (always, even on exception)
 *
 * Key difference: Filter runs for ALL servlets; HandlerInterceptor runs only
 * inside DispatcherServlet and has access to the handler object.
 */
@Slf4j
@Component
public class RequestLoggingInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTR = "X-Request-StartTime";
    private static final String REQUEST_ID_ATTR = "X-Request-Id";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        request.setAttribute(REQUEST_ID_ATTR, requestId);
        request.setAttribute(START_TIME_ATTR, System.currentTimeMillis());
        response.setHeader("X-Request-Id", requestId);

        log.info("[INTERCEPTOR:PRE ] {} {} | id={} | handler={}",
                request.getMethod(), request.getRequestURI(), requestId, handler.getClass().getSimpleName());
        return true; // true = continue processing; false = abort
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
                           Object handler, ModelAndView modelAndView) {
        log.debug("[INTERCEPTOR:POST] {} {} | id={} — controller returned, before view render",
                request.getMethod(), request.getRequestURI(), request.getAttribute(REQUEST_ID_ATTR));
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        long start  = (Long) request.getAttribute(START_TIME_ATTR);
        long elapsed = System.currentTimeMillis() - start;
        String status = ex == null ? "OK" : "ERROR:" + ex.getClass().getSimpleName();

        log.info("[INTERCEPTOR:DONE] {} {} | id={} | status={} | {}ms",
                request.getMethod(), request.getRequestURI(),
                request.getAttribute(REQUEST_ID_ATTR), status, elapsed);
    }
}
