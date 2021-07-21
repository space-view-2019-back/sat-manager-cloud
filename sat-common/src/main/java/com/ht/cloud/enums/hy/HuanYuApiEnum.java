package com.ht.cloud.enums.hy;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum HuanYuApiEnum {
    WORK_PLAN("work_plan", "设备工作计划接口"),
    FILE_PUSH_NOTIFY("file_push_notify", "文件推送到达通知接口"),
    EMERGENCY_APPLY("emergency_apply", "设备应急申请接口");

    private String funCode;
    private String funDesc;;

    public static HuanYuApiEnum getEnumByType(String code) {
        HuanYuApiEnum[] enums = HuanYuApiEnum.values();
        for (HuanYuApiEnum temp : enums) {
            if (temp.getFunCode().equals(code)) {
                return temp;
            }
        }
       	return null;
    }

}
