package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ApprovalStatusEnum {
	
	CONFIRM(0, "确认中"),
	APPROVAL(1, "批准"),
	REJECT(2, "拒绝");

    private Integer code;
    private String msg;
}
