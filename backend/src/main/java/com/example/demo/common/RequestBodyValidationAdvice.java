package com.example.demo.common;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.Type;

/**
 * 所有 JSON 请求体读取完成后统一判空：JSON 字面量 null 或空对象前直接返回 400，
 * 避免控制器访问 body.username() 等字段时抛空指针并被当成 500。
 */
@ControllerAdvice
public class RequestBodyValidationAdvice extends RequestBodyAdviceAdapter {

    @Override
    public boolean supports(MethodParameter methodParameter, Type targetType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
                                Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        if (body == null) {
            throw new BusinessException(ErrorCode.REQUEST_BODY_EMPTY, "请求体不能为空");
        }
        return body;
    }
}
