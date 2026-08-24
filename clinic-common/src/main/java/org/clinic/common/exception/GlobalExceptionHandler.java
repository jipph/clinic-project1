package org.clinic.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.clinic.common.dto.Result;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    public Result<?> handleBiz(BizException e){
        log.warn("业务异常: {}", e.getMessage());
        return Result.fail(e.getCode(),e.getMessage());
    }
    @ExceptionHandler(Exception.class)
    public Result<?> handleOther(Exception e){
        log.error("系统异常", e);  // 打印完整堆栈
        return Result.fail(500,"服务器内部错误");
    }
}
