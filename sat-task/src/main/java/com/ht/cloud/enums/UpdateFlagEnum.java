package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum UpdateFlagEnum {
	
    UPDATE(1, "可修改"),
    UN_UPDATE(0, "不可修改");

    private Integer code;
    private String msg;
}
