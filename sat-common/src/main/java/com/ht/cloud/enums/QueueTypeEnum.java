package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum QueueTypeEnum {

    TELEMETRY(1001, "测控队列","主队列"),
    BLIND(1002, "盲发队列","主队列"),
    UPLOAD(1003, "指令上注队列","主队列"),
    RECORD(1004, "指令日志队列","主队列"),//目前主要记录寰宇的
    ERROR(1005, "故障队列_","故障队列"),
    RE_UPLOAD(1006, "智能重传队列","智能重传队列");

    /**
     * 避免多次查询，主队列和默认队列，使用Type默认分组值
     */
    @EnumValue
    @JsonValue
    private Integer type;

    private String name;

    private String labelName;

    @JsonCreator
    public static QueueTypeEnum getEnum(Integer type) {
        QueueTypeEnum[] enums = QueueTypeEnum.values();
        for (QueueTypeEnum temp : enums) {
            if (temp.getType().equals(type)) {
                return temp;
            }
        }
        return null;
    }

    public static QueueTypeEnum getEnum(String name) {
        QueueTypeEnum[] enums = QueueTypeEnum.values();
        for (QueueTypeEnum temp : enums) {
            if (temp.getName().equals(name)) {
                return temp;
            }
        }
        return ERROR;
    }

}