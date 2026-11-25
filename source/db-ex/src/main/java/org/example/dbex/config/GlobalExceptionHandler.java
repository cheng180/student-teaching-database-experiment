package org.example.dbex.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局异常处理：把数据库抛出的完整性约束异常翻译成可读提示。
 *
 * 这一层是「数据库安全性与完整性约束」在应用侧的体现：
 *   1. 主键冲突   → DuplicateKeyException
 *   2. 外键约束   → DataIntegrityViolationException（引用完整性）
 *   3. CHECK 约束 → DataIntegrityViolationException
 *   4. Bean 校验  → MethodArgumentNotValidException（应用层前置拦截）
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 主键重复 / 唯一约束冲突 */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突: {}", e.getMessage());
        String msg = "记录已存在，违反主键或唯一约束";
        String detail = e.getMostSpecificCause().getMessage();
        if (detail != null) {
            if (detail.contains("PRIMARY")) {
                msg = "主键重复：该编号已存在";
            } else if (detail.contains("uk_") || detail.contains("Sname")) {
                msg = "违反唯一约束：该姓名已存在";
            }
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(msg));
    }

    /** 外键 / CHECK 约束等完整性冲突 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse> handleIntegrity(DataIntegrityViolationException e) {
        String detail = e.getMostSpecificCause().getMessage();
        log.warn("完整性约束冲突: {}", detail);

        String msg = "违反数据库完整性约束";
        if (detail != null) {
            String lower = detail.toLowerCase();
            if (lower.contains("foreign key")) {
                msg = "违反外键约束：该记录被其他表引用，或引用的记录不存在";
            } else if (lower.contains("check")) {
                msg = "违反 CHECK 约束：字段取值超出允许范围";
            } else if (lower.contains("cannot be null")) {
                msg = "违反非空约束：必填字段不能为空";
            }
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(msg));
    }

    /** Bean Validation 校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse> handleValidation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.badRequest()
                .body(ApiResponse.fail("参数校验未通过", errors));
    }

    /** 业务规则异常（自定义） */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse> handleBusiness(BusinessException e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail(e.getMessage()));
    }

    /** 兜底 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse> handleOther(Exception e) {
        log.error("未处理异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.fail("服务器内部错误：" + e.getMessage()));
    }
}
