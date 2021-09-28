 package com.ht.cloud.bo;

import java.math.BigDecimal;

import com.ht.cloud.utils.DateUtil;

import cn.hutool.core.util.NumberUtil;

public abstract class BaseData {

    public String getNewFolder(Long interval, BigDecimal lastTime) {
        if (getLastTime().longValue()-lastTime.longValue() > interval) {
            return DateUtil.formatByDefault(getTime(), "yyyyMMdd_HHmmss")+"/";
        }
        return null;
    }
    public Long getTime() {
        return NumberUtil.add(Float.valueOf("1341100800.0"), getLastTime()).longValue();
    }

    public abstract BigDecimal getLastTime();
}
