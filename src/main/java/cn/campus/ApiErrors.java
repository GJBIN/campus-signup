package cn.campus;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class ApiErrors {
    record ErrorBody(String code, String message) {}

    static class Problem extends RuntimeException {
        final int status;
        final String code;
        Problem(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    @ExceptionHandler(Problem.class)
    ResponseEntity<ErrorBody> business(Problem e) {
        return ResponseEntity.status(e.status).body(new ErrorBody(e.code, e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorBody> field(MethodArgumentNotValidException e) {
        var error = e.getBindingResult().getFieldError();
        return invalid(error == null ? "请检查提交的数据" : "请检查字段 " + error.getField());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class,
        HandlerMethodValidationException.class, ConstraintViolationException.class})
    ResponseEntity<ErrorBody> badInput() {
        return invalid("请检查参数、分页范围和 JSON 格式");
    }

    private ResponseEntity<ErrorBody> invalid(String message) {
        return ResponseEntity.badRequest().body(new ErrorBody("INVALID_INPUT", message));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<ErrorBody> duplicate() {
        return ResponseEntity.status(409).body(new ErrorBody("DUPLICATE_KEY", "记录已存在"));
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    ResponseEntity<ErrorBody> dataFailure(Exception e) {
        LoggerFactory.getLogger(ApiErrors.class).error("数据库操作异常", e);
        return ResponseEntity.internalServerError().body(new ErrorBody("DATABASE_ERROR", "数据库操作失败"));
    }
}
