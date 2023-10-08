package com.ht.cloud.model.bo;

import cn.hutool.core.util.IdUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RedisMessage implements Serializable {

    private String messageId;

    private String className;

    private String method;

    private String paramData;

    private String paramClass;

    public RedisMessage(String className, String method, String paramData, String paramClass) {
        this.messageId = IdUtil.getSnowflakeNextIdStr();
        this.className = className;
        this.method = method;
        this.paramData = paramData;
        this.paramClass = paramClass;
    }
}
