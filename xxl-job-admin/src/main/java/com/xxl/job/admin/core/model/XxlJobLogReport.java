package com.xxl.job.admin.core.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
public class XxlJobLogReport implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键-自增
     */
    private int id;

    /**
     * 调度-时间
     */
    private Date triggerDay;

    /**
     * 运行中-日志数量
     */
    private int runningCount;

    /**
     * 执行成功-日志数量
     */
    private int sucCount;

    /**
     * 执行失败-日志数量
     */
    private int failCount;

    /**
     * 更新时间
     */
    private Date updateTime;
}
