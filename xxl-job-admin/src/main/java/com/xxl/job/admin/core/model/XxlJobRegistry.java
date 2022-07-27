package com.xxl.job.admin.core.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

/**
 * Created by xuxueli on 16/9/30.
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class XxlJobRegistry implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键-自增
     */
    private int id;

    private String registryGroup;

    private String registryKey;

    private String registryValue;

    /**
     * 更新时间
     */
    private Date updateTime;
}
