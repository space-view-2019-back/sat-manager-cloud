package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LoadPlanStatusEnum {
	
	UN_START(0, "未开始"),
	HANDLE(1, "处理中"),
	COMPLETE(2, "已完成");

    private Integer code;
    private String msg;
}
