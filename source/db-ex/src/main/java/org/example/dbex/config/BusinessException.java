package org.example.dbex.config;

/**
 * 业务规则异常：用于表达「数据库约束之外、由业务规则决定」的失败场景，
 * 例如「先修课不能指向自己」「课程被引用不可删除」等。
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
