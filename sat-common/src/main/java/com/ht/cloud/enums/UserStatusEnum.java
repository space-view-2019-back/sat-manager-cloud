package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户状态Enum
 */
@Getter
@AllArgsConstructor
public enum UserStatusEnum {
    /**
     * 启用
     */
    ENABLED(1),
    /**
     * 禁用
     */
    DISABLED(2);

    private Integer status;
}
