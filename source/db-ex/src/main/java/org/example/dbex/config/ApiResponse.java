package org.example.dbex.config;

import java.util.Map;

/**
 * 统一 API 响应结构。
 * code: 0 表示成功，非 0 表示失败（便于前端统一处理）。
 */
public class ApiResponse {

    private int code;
    private String message;
    private Object data;
    private Map<String, String> errors;

    public ApiResponse() {
    }

    public ApiResponse(int code, String message, Object data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static ApiResponse ok(Object data) {
        return new ApiResponse(0, "success", data);
    }

    public static ApiResponse ok(String message, Object data) {
        return new ApiResponse(0, message, data);
    }

    public static ApiResponse fail(String message) {
        return new ApiResponse(1, message, null);
    }

    public static ApiResponse fail(String message, Map<String, String> errors) {
        ApiResponse r = new ApiResponse(1, message, null);
        r.setErrors(errors);
        return r;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }

    public Map<String, String> getErrors() {
        return errors;
    }

    public void setErrors(Map<String, String> errors) {
        this.errors = errors;
    }
}
