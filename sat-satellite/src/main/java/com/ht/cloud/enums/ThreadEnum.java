package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ThreadEnum {
    THREAD_STOP(1, "停止当前线程"),
    THREAD_PAULSE(2, "暂停当前线程"),
    THREAD_CONTINUE(3, "继续当前线程");

    private Integer status;
    private String description;
}
