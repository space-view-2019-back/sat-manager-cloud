package com.xxl.job.admin.core.model;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

/**
 * xxl-job log for glue, used to track job code process
 *
 * @author xuxueli 2016-5-19 17:57:46
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class XxlJobLogGlue implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键-自增
     */
    private int id;

    /**
     * 任务，主键ID，对应xxl_job_info表
     */
    private int jobId;

    /**
     * GLUE类型，详见com.xxl.job.core.glue.GlueTypeEnum
     */
    private String glueType;

    /**
     * GLUE源代码
     */
    private String glueSource;

    /**
     * GLUE备注
     */
    private String glueRemark;

    /**
     * 添加时间
     */
    private Date addTime;

    /**
     * 更新时间
     */
    private Date updateTime;

}
